package it.koghisoft.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.system.Os
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.Executors

/** Un file o una cartella. [doc] = null: è dell'app e si apre per percorso; altrimenti sta in una cartella scelta dall'utente,
 *  si legge solo attraverso Android e [file] serve per il nome e per riconoscerlo. */
class Item(val file: File, val dir: Boolean, val size: Long, val time: Long, val doc: Uri? = null, val parent: Item? = null) {
    val name: String get() = file.name
    val ext get() = file.extension.lowercase()
    constructor(f: File, parent: Item? = null) : this(f, f.isDirectory, f.length(), f.lastModified(), null, parent)
}

/**
 * Le cartelle a cui l'app arriva senza chiedere l'accesso a tutti i file: la sua (Android/media, visibile dai gestori di file)
 * e quelle che l'utente sceglie una per una. I salvataggi si scrivono sempre nella prima e, se si vuole, si copiano in una scelta.
 */
class Shelf(private val ctx: Context) {
    private val sp = ctx.getSharedPreferences("engine", Context.MODE_PRIVATE)
    private val synced = ctx.getSharedPreferences("copie", Context.MODE_PRIVATE)
    private val cr get() = ctx.contentResolver

    /** La cartella dell'app nella memoria interna e sulle schede. */
    @Suppress("DEPRECATION")
    val own: List<File> by lazy { ctx.externalMediaDirs.filterNotNull().filter { it.isDirectory || it.mkdirs() }.ifEmpty { listOf(File(ctx.filesDir, "esterna").apply { mkdirs() }) } }
    val home get() = own[0]

    // ------------------------------------------------------------ cartelle scelte

    var games: List<Uri>
        get() = sp.getString("trees", "")!!.lines().filter { it.isNotEmpty() }.map(Uri::parse)
        private set(v) = sp.edit().putString("trees", v.joinToString("\n")).apply()
    var vault: Uri?
        get() = sp.getString("vault", null)?.let(Uri::parse)
        private set(v) = sp.edit().putString("vault", v?.toString()).apply()

    fun addGames(tree: Uri) { keep(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION); games = (games + tree).distinct(); forget() }
    fun removeGames(tree: Uri) { games = games - tree; drop(tree); forget() }
    fun chooseVault(tree: Uri?) {
        val old = vault
        if (tree != null) keep(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        vault = tree; synced.edit().clear().commit(); forget()
        if (old != null) drop(old)
    }
    private fun keep(tree: Uri, flags: Int) = cr.takePersistableUriPermission(tree, flags)
    private fun drop(tree: Uri) {
        if (tree in games || tree == vault) return
        for (f in listOf(Intent.FLAG_GRANT_READ_URI_PERMISSION, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)) runCatching { cr.releasePersistableUriPermission(tree, f) }
    }

    fun root(tree: Uri): Item {
        val id = DocumentsContract.getTreeDocumentId(tree)
        val volume = id.substringBefore(':'); val rest = id.substringAfter(':', "")
        // Il percorso vero, quando si capisce: così un gioco resta lo stesso anche per i salvataggi di prima.
        val path = if (tree.authority != FILES) File("/${tree.authority}", id) else File(when (volume) {
            "primary" -> Environment.getExternalStorageDirectory()
            "home" -> File(Environment.getExternalStorageDirectory(), "Documents")
            else -> File("/storage", volume)
        }, rest)
        return Item(path, true, 0, 0, DocumentsContract.buildDocumentUriUsingTree(tree, id))
    }

    /** Come si legge una cartella scelta. */
    fun label(tree: Uri): String = root(tree).file.path.removePrefix(Environment.getExternalStorageDirectory().path + "/").removePrefix("/storage/")

    // ------------------------------------------------------------ lettura

    /** Una cartella che non si apre (scheda tolta, permesso ritirato) è come vuota. */
    fun list(d: Item): List<Item> {
        val doc = d.doc ?: return d.file.listFiles().orEmpty().filter { !it.name.startsWith(".") }.map { Item(it, d) }
        // Android può non essere pronto (console appena accesa): si riprova una volta.
        return ask(d, doc) ?: run { Thread.sleep(500); ask(d, doc) }.orEmpty()
    }

    private fun ask(d: Item, doc: Uri): List<Item>? {
        return try {
            val at = DocumentsContract.buildChildDocumentsUriUsingTree(doc, DocumentsContract.getDocumentId(doc))
            cr.query(at, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED), null, null, null)?.use { c ->
                generateSequence { if (c.moveToNext()) c else null }.mapNotNull {
                    val name = it.getString(1) ?: return@mapNotNull null
                    if (name.startsWith(".") || '/' in name) null
                    else Item(File(d.file, name), it.getString(2) == Document.MIME_TYPE_DIR, it.getLong(3), it.getLong(4), DocumentsContract.buildDocumentUriUsingTree(doc, it.getString(0)), d)
                }.toList()
            }
        } catch (e: Exception) { android.util.Log.w("Koghi", "cartella non letta: ${d.file}", e); null }
    }

    fun dirs(d: Item) = list(d).filter { it.dir }

    fun walk(d: Item, depth: Int): List<Item> = list(d).flatMap { if (!it.dir) listOf(it) else if (depth > 1) walk(it, depth - 1) else emptyList() }

    fun open(i: Item): InputStream = if (i.doc == null) i.file.inputStream() else cr.openInputStream(i.doc) ?: throw IOException(i.file.path)

    // Gli elenchi delle cartelle principali servono a ogni sistema: si rileggono solo ogni tanto.
    private fun top(d: Item): List<Item> = synchronized(memo) {
        val now = System.nanoTime()
        memo[d.file.path]?.takeIf { now - it.first < 5_000_000_000 }?.let { return it.second }
        dirs(d).also { memo[d.file.path] = now to it }
    }
    private fun forget() = synchronized(memo) { memo.clear() }

    /** Dove cercare i giochi. */
    private fun bases(): List<Item> = own.map { Item(File(it, "Roms")) }.filter { it.dir } + games.map(::root) + listOfNotNull(vaultRoot()?.let { v -> top(v).firstOrNull { it.name.lowercase() in ROMS } })

    /** Le cartelle di un sistema: dentro quella scelta, dentro una sua "Roms", o proprio quella scelta. */
    fun systems(names: List<String>): List<Item> = bases().flatMap { b ->
        if (b.doc != null && b.name.lowercase() in names) listOf(b)
        else top(b).let { d -> d.filter { it.name.lowercase() in names } + d.filter { it.name.lowercase() in ROMS }.flatMap(::top).filter { it.name.lowercase() in names } }
    }.distinctBy { it.file.path }

    // ------------------------------------------------------------ giochi copiati

    /* I core aprono i file per percorso, e un file scelto dall'utente un percorso non ce l'ha: si copia qui la prima volta. */
    private val copies = File(ctx.noBackupFilesDir, "giochi")

    fun copied(): Long = copies.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
    fun clearCopies() = copies.listFiles().orEmpty().flatMap { it.listFiles().orEmpty().toList() }.forEach { settle(it); it.deleteRecursively() }

    class NoSpace : IOException()

    /** Il gioco pronto da aprire. [files]: quello che gli serve, con il posto che deve avere; [main]: quello da aprire. */
    fun bring(sys: String, key: String, id: String, files: List<Pair<Item, String>>, main: String, progress: (Float) -> Unit, go: () -> Boolean): File? {
        val unit = File(copies, "$sys/" + "%08x%08x".format(id.hashCode(), id.reversed().hashCode()))
        settle(unit)
        val list = File(unit, LIST)
        // nome, misura e data dell'originale, misura e data della copia
        val old = if (list.exists()) list.readLines().map { it.split('\t') }.filter { it.size == 5 }.associateBy { it[0] } else emptyMap()
        val saved = File(home, "Saves/$sys/$key.dischi")
        fun good(i: Item, rel: String) = old[rel]?.let { it[1] == i.size.toString() && it[2] == i.time.toString() && File(unit, rel).length().toString() == it[3] } == true
        val todo = files.filter { !good(it.first, it.second) }
        val total = todo.sumOf { it.first.size }.coerceAtLeast(1)
        makeRoom(unit, total)
        unit.mkdirs()
        val lines = LinkedHashMap<String, String>()
        for ((i, rel) in files) if (good(i, rel)) lines[rel] = old[rel]!!.joinToString("\t")
        var done = 0L
        val buf = ByteArray(1 shl 18)
        for ((i, rel) in todo) {
            val to = File(unit, rel); val tmp = File(to.path + ".tmp")
            to.parentFile!!.mkdirs()
            try {
                open(i).use { a -> tmp.outputStream().use { b ->
                    while (true) { if (!go()) { tmp.delete(); return null }; val n = a.read(buf); if (n < 0) break; b.write(buf, 0, n); done += n; progress((done.toFloat() / total).coerceAtMost(1f)) }
                } }
                if (!tmp.renameTo(to)) throw IOException(to.path)
            } catch (e: IOException) { tmp.delete(); if (unit.usableSpace < 32L shl 20) throw NoSpace() else throw e }
            // Il dischetto su cui il gioco aveva scritto: vince sull'originale.
            File(saved, to.name).takeIf { it.isFile }?.copyTo(to, true)
            lines[rel] = listOf(rel, i.size, i.time, to.length(), to.lastModified()).joinToString("\t")
        }
        list.writeText(lines.values.joinToString("\n") + "\n#\t$key")
        unit.setLastModified(System.currentTimeMillis())
        return File(unit, main).takeIf { it.exists() }
    }

    /** I dischi modificati giocando vanno fra i salvataggi: l'originale dell'utente non si tocca. */
    private fun settle(unit: File) {
        val list = File(unit, LIST)
        if (!list.exists()) return
        val all = list.readLines().map { it.split('\t') }
        val key = all.firstOrNull { it[0] == "#" }?.getOrNull(1) ?: return
        var changed = false
        val out = all.map { l ->
            if (l.size != 5) return@map l
            val f = File(unit, l[0])
            if (f.extension.lowercase() !in DISKS || !f.isFile || f.length().toString() == l[3] && f.lastModified().toString() == l[4]) return@map l
            val to = File(home, "Saves/${unit.parentFile!!.name}/$key.dischi/${f.name}")
            to.parentFile!!.mkdirs(); f.copyTo(to, true); changed = true
            l.take(3) + f.length().toString() + f.lastModified().toString()
        }
        if (changed) list.writeText(out.joinToString("\n") { it.joinToString("\t") })
    }
    private fun settleAll() = copies.listFiles().orEmpty().flatMap { it.listFiles().orEmpty().toList() }.forEach(::settle)

    /** Si tolgono le copie dei giochi che non si aprono da più tempo: oltre 4 GB, o se manca il posto. */
    private fun makeRoom(now: File, need: Long) {
        copies.mkdirs()
        val units = copies.listFiles().orEmpty().flatMap { it.listFiles().orEmpty().toList() }.filter { it != now }.sortedBy { it.lastModified() }.map { u -> u to u.walkBottomUp().filter { it.isFile }.sumOf { it.length() } }
        var used = units.sumOf { it.second }
        for ((u, n) in units) {
            if (used + need <= LIMIT && copies.usableSpace > need + SPARE) break
            settle(u); u.deleteRecursively(); used -= n
        }
        if (copies.usableSpace < need + SPARE) throw NoSpace()
    }

    // ------------------------------------------------------------ copia dei salvataggi

    /** La cartella con Saves e Bios: quella scelta, o la "Koghi" che contiene. */
    private fun vaultRoot(): Item? = vault?.let(::root)?.let { r ->
        val d = top(r); if (d.any { it.name in listOf("Saves", "Bios") }) r else d.firstOrNull { it.name == "Koghi" } ?: r
    }

    /** L'ultima copia non è riuscita. */
    @Volatile var broken = false; private set

    /** Quanti file l'ultima ripresa non è riuscita a leggere. */
    @Volatile var missed = 0; private set

    /** I BIOS nuovi si prendono sempre; [all] = anche salvataggi e immagini, quando la cartella è appena stata scelta. Rende quanti file. */
    fun pull(all: Boolean, sys: String? = null): Int = synchronized(LOCK) {
        val v = vaultRoot() ?: return 0
        val inside = top(v)
        fun part(name: String) = inside.firstOrNull { it.name == name }
        var n = 0; missed = 0
        fun copy(d: Item, to: File, wanted: (Item, File) -> Boolean) {
            for (i in list(d)) {
                val f = File(to, i.name)
                if (i.dir) copy(i, f, wanted)
                else if (wanted(i, f)) for (again in listOf(true, false)) if (runCatching {
                    to.mkdirs()
                    val tmp = File(f.path + ".tmp")
                    open(i).use { a -> tmp.outputStream().use(a::copyTo) }
                    if (f.exists()) { val aside = File(home, "Saves/.sostituiti/${f.name}"); if (f.path.contains("/Saves/")) { aside.parentFile!!.mkdirs(); f.copyTo(aside, true) } }
                    if (tmp.renameTo(f)) { if (i.time > 0) f.setLastModified(i.time); n++ } else tmp.delete()
                }.onFailure { android.util.Log.w("Koghi", "non copiato: ${i.file}", it) }.isSuccess) break
                // Subito dopo l'accensione Android può non essere ancora pronto: si riprova una volta.
                else if (again) Thread.sleep(800) else missed++
            }
        }
        part("Bios")?.let { copy(it, File(home, "Bios")) { i, f -> f.length() != i.size } }
        if (all) {
            part("Saves")?.let { copy(it, File(home, "Saves")) { i, f -> !i.name.endsWith(".tmp") && (!f.exists() || i.time > f.lastModified() + 2000 && f.length() > 0) } }
            part("Images")?.let { copy(it, File(home, "Images")) { _, f -> !f.exists() } }
        } else if (sys != null) part("Images")?.let { d -> dirs(d).firstOrNull { it.name == sys } }?.let { copy(it, File(home, "Images/$sys")) { _, f -> !f.exists() } }   // quelle messe a mano
        n
    }

    /** Scrive nella cartella scelta: gli elenchi letti si tengono, chiederli ad Android costa. */
    private inner class Writer {
        private val seen = HashMap<String, MutableMap<String, Item>>()
        fun inside(d: Item) = seen.getOrPut(d.file.path) { list(d).associateByTo(HashMap()) { it.name } }
        fun make(d: Item, name: String, dir: Boolean): Item = inside(d)[name] ?: run {
            val u = DocumentsContract.createDocument(cr, d.doc!!, if (dir) Document.MIME_TYPE_DIR else "application/octet-stream", name) ?: throw IOException(name)
            Item(File(d.file, name), dir, 0, 0, u, d).also { inside(d)[name] = it }
        }
        fun folder(d: Item, vararg names: String) = inside(d).values.firstOrNull { it.dir && it.name.lowercase() in names.map(String::lowercase) } ?: make(d, names[0], true)
    }

    /** Senza un .nomedia la galleria si riempirebbe delle anteprime dei salvataggi e delle copertine. */
    private fun quiet(d: Item) {
        if (d.doc?.authority != FILES || synced.contains(".nomedia")) return
        runCatching {
            val id = DocumentsContract.getDocumentId(d.doc); val at = DocumentsContract.buildDocumentUriUsingTree(d.doc, (if (id.endsWith(":")) id else "$id/") + ".nomedia")
            val there = runCatching { cr.query(at, arrayOf(Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { it.moveToFirst() } }.getOrNull() == true
            if (!there) DocumentsContract.createDocument(cr, d.doc, "application/octet-stream", ".nomedia")
            synced.edit().putString(".nomedia", "1").apply()
        }
    }

    enum class Kind { READY, GAMES, EMPTY }

    /** Com'è fatta una cartella appena scelta: con Roms, Bios o Saves; con le sole cartelle dei sistemi; o da preparare. */
    fun look(tree: Uri): Kind {
        val r = root(tree); val names = dirs(r).map { it.name }; val systems = Sys.entries.flatMap { it.names }
        return when {
            names.any { it in listOf("Saves", "Bios", "Koghi") || it.lowercase() in ROMS } -> Kind.READY
            r.name.lowercase() in systems || names.any { it.lowercase() in systems } -> Kind.GAMES
            else -> Kind.EMPTY
        }
    }

    /** Crea nella cartella scelta quello che manca. false = non ci si può scrivere. */
    fun prepare(): Boolean = synchronized(LOCK) {
        val v = vaultRoot() ?: return false
        try {
            val w = Writer()
            val roms = w.folder(v, *ROMS.toTypedArray().also { it[0] = "Roms" })
            for (s in Sys.entries) w.folder(roms, s.folder, *s.names.toTypedArray())
            w.make(v, "Bios", true); w.make(v, "Saves", true); w.make(v, "Images", true); quiet(v)
            true
        } catch (e: Exception) { android.util.Log.w("Koghi", "cartelle non create", e); false } finally { forget(); vaultHasRoms() }
    }

    /** Se la cartella scelta contiene anche i giochi; si tiene da parte perché le schermate non possono aspettare la risposta. */
    val hasRoms get() = vault != null && sp.getBoolean("vaultRoms", false)
    fun vaultHasRoms() { sp.edit().putBoolean("vaultRoms", vaultRoot()?.let { v -> top(v).any { it.name.lowercase() in ROMS } } == true).apply() }

    /** Copia nella cartella scelta i salvataggi e le immagini cambiati dall'ultima volta. */
    fun push(): Unit = synchronized(LOCK) {
        settleAll()
        val v = vaultRoot() ?: return
        broken = try {
            val w = Writer()
            quiet(v)
            for (part in listOf("Saves", "Images")) {
                val from = File(home, part); var base: Item? = null
                for (f in from.walkTopDown().onEnter { !it.name.startsWith(".") }.filter { it.isFile && !it.name.startsWith(".") && !it.name.endsWith(".tmp") }) {
                    val rel = f.relativeTo(from).path; val id = if (part == "Saves") rel else "$part/$rel"; val sig = "${f.length()}:${f.lastModified()}"
                    if (synced.getString(id, null) == sig) continue
                    var d = base ?: w.make(v, part, true).also { base = it }
                    for (p in rel.split('/').dropLast(1)) d = w.make(d, p, true)
                    val there = w.inside(d)[f.name]
                    // Appena ripreso da lì: è lo stesso file.
                    if (there == null || there.size != f.length() || kotlin.math.abs(there.time - f.lastModified()) > 2000)
                        (cr.openOutputStream(w.make(d, f.name, false).doc!!, "wt") ?: throw IOException(rel)).use { o -> f.inputStream().use { it.copyTo(o) } }
                    synced.edit().putString(id, sig).apply()
                }
            }
            false
        } catch (e: Exception) { android.util.Log.w("Koghi", "salvataggi non copiati", e); true }
    }

    fun pushLater() { if (vault != null) WORK.execute { runCatching { Thread.sleep(2500); push() } } }

    companion object {
        const val FILES = "com.android.externalstorage.documents"
        private val ROMS = linkedSetOf("roms", "rom", "games", "giochi")
        private const val LIST = ".elenco"
        private const val LIMIT = 4L shl 30
        private const val SPARE = 300L shl 20
        /** Formati su cui i programmi scrivono. */
        private val DISKS = setOf("d64", "g64", "d81", "dsk", "adf", "hdf", "img", "ima", "vhd", "trd", "scl", "tap", "cas", "fds")
        private val LOCK = Any()
        private val WORK = Executors.newSingleThreadExecutor()
        private val memo = HashMap<String, Pair<Long, List<Item>>>()
    }
}
