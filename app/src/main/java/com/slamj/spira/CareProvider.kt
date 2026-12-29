package com.slamj.spira

import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import java.util.concurrent.FutureTask

private const val KLAR = "com.slamj.klar"
/** SHA-256 of the key Klar is signed with. A certificate fingerprint is public. */
private val KLAR_KEY = "4ea02a7ae746f7150afef1808395c617630b04dd1cbf7eb0282365a1bfd76261".chunked(2).map { it.toInt(16).toByte() }.toByteArray()

/** The to-do app reads here what needs doing, and says what you ticked off there. */
class CareProvider : ContentProvider() {
    private fun klarOnly() {
        val who = callingPackage
        if (who != KLAR || !context!!.packageManager.hasSigningCertificate(who, KLAR_KEY, PackageManager.CERT_INPUT_SHA256)) throw SecurityException("Only Klar may ask.")
    }

    /** The plants are only touched on the main thread. */
    private fun <T> onMain(f: (Store) -> T): T {
        val task = FutureTask { f((context!!.applicationContext as SpiraApp).store) }
        Handler(Looper.getMainLooper()).post(task)
        return task.get()
    }

    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        klarOnly()
        // Saying nothing is safer than saying there are no plants.
        val all = onMain { if (it.unreadable) null else it.data.shared(today()) } ?: throw IllegalStateException("The plants could not be read.")
        return MatrixCursor(arrayOf("key", "title", "due", "done")).apply { all.forEach { addRow(arrayOf<Any?>(it.key, it.title, it.due, it.done)) } }
    }

    /** [method] is "done", "undo" or "skip", [arg] the key of the job. */
    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        klarOnly()
        // Klar is the one telling, so it isn't told back.
        if (arg != null) onMain { store -> store.change(tellKlar = false) { report(method, arg, today()) } }
        return Bundle()
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
