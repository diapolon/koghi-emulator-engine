package it.koghisoft.engine

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor

/** Gli ultimi giochi e le loro copertine, per la schermata iniziale. Risponde solo a Koghi Game Launcher:
 *  a che cosa si gioca non riguarda le altre app. */
class RecentProvider : ContentProvider() {
    override fun onCreate() = true

    private fun allowed() = callingPackage == LAUNCHER

    /** [args]: giochi da aggiungere anche se non sono fra gli ultimi, come "snes/Nome". */
    override fun query(uri: Uri, cols: Array<out String>?, where: String?, args: Array<out String>?, order: String?): Cursor {
        val c = MatrixCursor(arrayOf("id", "title", "system", "alias", "time", "paused", "art"))
        if (!allowed() || uri.path != "/games") return c
        val e = Engine(context!!)
        for (g in e.recent(MAX, args.orEmpty().toSet()))
            c.addRow(arrayOf<Any>("${g.sys.id}/${g.key}", g.title, g.sys.title, g.sys.alias, g.time, if (g.paused) 1 else 0, e.cover(g.sys, g.key)?.lastModified() ?: 0L))
        return c
    }

    /** content://.../art/snes/Nome */
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val p = uri.pathSegments
        if (!allowed() || mode != "r" || p.size != 3 || p[0] != "art" || '/' in p[2]) return null
        val s = Sys.entries.firstOrNull { it.id == p[1] } ?: return null
        return Engine(context!!).cover(s, p[2])?.let { ParcelFileDescriptor.open(it, ParcelFileDescriptor.MODE_READ_ONLY) }
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, v: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0

    private companion object { const val LAUNCHER = "it.koghisoft.launcher"; const val MAX = 12 }
}
