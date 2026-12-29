package com.slamj.spira

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val JSON = "spira.json"
private val PHOTO = Regex("photos/([A-Za-z0-9_-]+\\.jpg)")
private const val BIGGEST_FILE = 8_000_000

/** One zip file: the plants and their photos. */
fun pack(to: OutputStream, data: Data, photos: File) = ZipOutputStream(to).use { zip ->
    zip.putNextEntry(ZipEntry(JSON)); zip.write(data.write().toByteArray()); zip.closeEntry()
    data.plants.map { it.photo }.filter { it.isNotEmpty() }.distinct().forEach { name ->
        val f = File(photos, name)
        if (f.isFile) { zip.putNextEntry(ZipEntry("photos/$name")); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry() }
    }
}

/** Reads a backup and puts its photos in [photos]. Null when it isn't a backup of this app; then nothing is written. */
fun unpack(from: InputStream, photos: File): Data? = runCatching {
    var data: Data? = null
    val found = mutableMapOf<String, ByteArray>()
    ZipInputStream(from).use { zip ->
        while (true) {
            val e = zip.nextEntry ?: break
            val bytes = zip.readNBytes(BIGGEST_FILE)
            if (e.name == JSON) data = read(String(bytes))
            else PHOTO.matchEntire(e.name)?.let { found[it.groupValues[1]] = bytes }
        }
    }
    data?.also { photos.mkdirs(); found.forEach { (name, bytes) -> File(photos, name).writeBytes(bytes) } }
}.getOrNull()

/** Keeps one file up to date, where you chose it, for example in Google Drive. */
class Backup(private val app: SpiraApp, private val scope: CoroutineScope) {
    private val kept = app.getSharedPreferences("backup", Context.MODE_PRIVATE)
    var file by mutableStateOf(kept.getString("file", null)?.let(Uri::parse)); private set
    var at by mutableStateOf(kept.getString("at", null)); private set
    var problem by mutableStateOf<String?>(null); private set
    private var waiting: kotlinx.coroutines.Job? = null
    private val gate = Mutex()

    /** After a change, once things are quiet. */
    fun soon(delayMs: Long = 2500) {
        kept.edit().putBoolean("due", true).apply()
        if (file == null) return
        waiting?.cancel()
        // The writing itself is never cancelled half way: a later change writes again.
        waiting = scope.launch { delay(delayMs); withContext(NonCancellable) { gate.withLock { write() } } }
    }
    /** If the last try failed, or the app was closed too soon. */
    fun opened() { if (file != null && kept.getBoolean("due", false)) soon(0) }

    private suspend fun write() {
        val to = file ?: return
        if (app.held) return
        val data = app.store.data
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                app.contentResolver.openOutputStream(to, "wt")!!.use { pack(it, data, app.photos) }
                val back = app.contentResolver.openInputStream(to)!!.use { stream -> ZipInputStream(stream).use { zip -> check(zip.nextEntry?.name == JSON); read(String(zip.readNBytes(BIGGEST_FILE))) } }
                check(back == data) { "The file is not what was written." }
            }.isSuccess
        }
        if (!ok) { problem = "The last backup didn't work. The app tries again when you open it. If it keeps failing, choose the file again."; return }
        val now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH))
        problem = null; at = now; kept.edit().putString("at", now).putBoolean("due", false).apply()
    }

    /** A backup with plants, chosen while the app had none. It is only used once you restore it, so it is never written over. */
    var offer by mutableStateOf<Pair<Uri, Data>?>(null)

    fun choose(to: Uri) = scope.launch {
        val there = if (app.held || app.store.data.plants.isEmpty()) restore(to) else null
        if (there != null && there.plants.isNotEmpty()) offer = to to there else use(to)
    }

    fun use(to: Uri) {
        val both = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val old = file
        runCatching { app.contentResolver.takePersistableUriPermission(to, both) }
        if (old != null && old != to) runCatching { app.contentResolver.releasePersistableUriPermission(old, both) }
        file = to; kept.edit().putString("file", to.toString()).apply()
        app.hold(false); soon(0)
    }

    /** What is in the file, or null if it isn't a backup of this app. */
    suspend fun restore(from: Uri): Data? = withContext(Dispatchers.IO) { runCatching { app.contentResolver.openInputStream(from)!!.use { unpack(it, app.photos) } }.getOrNull() }
}
