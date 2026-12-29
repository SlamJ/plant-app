package com.slamj.spira

import android.app.Application
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.util.AtomicFile
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.time.LocalDate

fun today() = LocalDate.now().toEpochDay()

/** Everything the app knows about your plants, in one file on the phone. Used on the main thread only. */
class Store(private val app: SpiraApp) {
    private val file = AtomicFile(File(app.filesDir, "spira.json"))
    /** The file was there but could not be read. It is kept beside the new one. */
    var unreadable by mutableStateOf(false); private set
    var data by mutableStateOf(load()); private set

    private fun load(): Data {
        if (!file.baseFile.exists()) return Data()
        return try { read(String(file.readFully())) } catch (e: Exception) {
            file.baseFile.copyTo(File(app.filesDir, "spira-unreadable-${System.currentTimeMillis()}.json"), true); unreadable = true; app.hold(true); Data()
        }
    }

    /** Puts a backup in the place of what is here. */
    fun restore(from: Data) { unreadable = false; app.hold(false); app.deleted = null; change { from } }

    fun change(tellKlar: Boolean = true, f: Data.() -> Data) {
        val new = data.f()
        if (new == data) return
        val out = file.startWrite()
        try { out.write(new.write().toByteArray()); file.finishWrite(out) } catch (e: Exception) { file.failWrite(out); throw e }
        data = new
        app.backup.soon()
        if (tellKlar) app.tellKlar()
    }
}

class SpiraApp : Application() {
    lateinit var store: Store
    lateinit var updates: Updates
    lateinit var backup: Backup
    val photos get() = File(filesDir, "photos")
    /** The plant you deleted last, while the app runs. */
    var deleted by mutableStateOf<Plant?>(null)

    override fun onCreate() {
        super.onCreate()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        held = state.getBoolean("hold", false)
        store = Store(this); backup = Backup(this, scope); updates = Updates(this, scope)
        sweep()
    }

    /** Photos no plant uses any more. Not when the plants could not be read. */
    private fun sweep() {
        if (held || photos.list().isNullOrEmpty()) return
        val used = store.data.plants.map { it.photo }.toSet()
        photos.listFiles()?.filter { it.name !in used && System.currentTimeMillis() - it.lastModified() > 86_400_000 }?.forEach { it.delete() }
    }

    private val state by lazy { getSharedPreferences("state", MODE_PRIVATE) }
    /** After an unreadable file: no backups and no tidying of photos until you restore or choose a file. */
    var held by mutableStateOf(false); private set
    fun hold(on: Boolean) { held = on; state.edit().putBoolean("hold", on).apply() }

    fun tellKlar() = sendBroadcast(Intent("com.slamj.klar.PLANTS_CHANGED").setPackage("com.slamj.klar"))
    fun hasKlar() = packageManager.getLaunchIntentForPackage("com.slamj.klar") != null
}

class MainActivity : ComponentActivity() {
    private val app get() = application as SpiraApp
    /** Read again whenever you come back, so a new day shows at once. */
    private var day by mutableLongStateOf(today())

    private fun bars() { enableEdgeToEdge(); window.isNavigationBarContrastEnforced = false }
    override fun onConfigurationChanged(newConfig: Configuration) { super.onConfigurationChanged(newConfig); bars() }
    override fun onStart() { super.onStart(); day = today(); app.store.change { tidy(today()) }; app.updates.shown(); app.backup.opened() }
    override fun onStop() { super.onStop(); app.updates.hidden() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bars()
        setContent {
            LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); day = today() } }
            Theme { Surface(color = MaterialTheme.colorScheme.background) { App(app, day) } }
        }
    }
}

@Composable
fun Theme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Color(0xFFA5D3AE), onPrimary = Color(0xFF103920), primaryContainer = Color(0xFF2A5139), onPrimaryContainer = Color(0xFFD5EEDA),
        secondaryContainer = Color(0xFF37493C), onSecondaryContainer = Color(0xFFDCE8DC), tertiary = Color(0xFFF2C46D),
        tertiaryContainer = Color(0xFF4A3C1D), onTertiaryContainer = Color(0xFFFBE7BF),
        background = Color(0xFF151916), onBackground = Color(0xFFE6E8E2), surface = Color(0xFF151916), onSurface = Color(0xFFE6E8E2),
        surfaceVariant = Color(0xFF3F4941), onSurfaceVariant = Color(0xFFBDC6BC), surfaceContainerLow = Color(0xFF1B201C), surfaceContainer = Color(0xFF1E231F), surfaceContainerHigh = Color(0xFF252B26), surfaceContainerHighest = Color(0xFF252B26),
    ) else lightColorScheme(
        primary = Color(0xFF2F5D43), onPrimary = Color.White, primaryContainer = Color(0xFFD3E8D7), onPrimaryContainer = Color(0xFF173B27),
        secondaryContainer = Color(0xFFDCE6D8), onSecondaryContainer = Color(0xFF29402F), tertiary = Color(0xFF8A5F0A),
        tertiaryContainer = Color(0xFFFBE9C4), onTertiaryContainer = Color(0xFF4B3507),
        background = Color(0xFFF5F3EA), onBackground = Color(0xFF222A23), surface = Color(0xFFF5F3EA), onSurface = Color(0xFF222A23),
        surfaceVariant = Color(0xFFE0E1D6), onSurfaceVariant = Color(0xFF556057), surfaceContainerLow = Color(0xFFFBFAF4), surfaceContainer = Color(0xFFECEADF), surfaceContainerHigh = Color(0xFFFBFAF4), surfaceContainerHighest = Color(0xFFFFFEF9),
    )
    MaterialTheme(colors, content = content)
}
