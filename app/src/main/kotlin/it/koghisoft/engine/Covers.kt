package it.koghisoft.engine

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.CRC32
import java.util.zip.ZipInputStream
import kotlin.concurrent.thread

/**
 * Immagini dei giochi dalle miniature libretro, come lo scraper di Mosaik: il CRC della ROM dà il nome esatto
 * nel database No-Intro; senza, si prova con il nome del file. Una richiesta al secondo: è un servizio gratuito.
 */
object Covers {
    class Game(val sys: String, val key: String, val title: String, val file: Item, val open: (Item) -> java.io.InputStream, val thumbs: String, val exts: List<String>,
        /** Giochi arcade: il titolo è già quello giusto e questa è la seconda raccolta dove cercare. */
        val other: String? = null)
    enum class End { DONE, STOPPED, NO_NETWORK, NO_SPACE }

    @Volatile var running = false; private set
    @Volatile var sys: String? = null; private set   // null = tutti gli emulatori
    @Volatile var done = 0; private set
    @Volatile var total = 0; private set
    @Volatile var saved = 0; private set
    @Volatile var end = End.DONE; private set
    @Volatile private var stop = false
    /** Chiamato dal thread di lavoro a ogni passo e alla fine. */
    @Volatile var onChange: (() -> Unit)? = null

    // Sostituiti nelle prove con un server locale.
    var imageHost = "https://thumbnails.libretro.com"
    var dataHost = "https://raw.githubusercontent.com"
    var pause = 1000L
    /** Fissato a un commit: gli stessi file danno gli stessi nomi su ogni console. */
    private const val REF = "78ced51f760c7602628e5cc23a13d6acc9662eab"
    private const val MONTH = 30L * 86400_000
    private val KINDS = listOf("Named_Boxarts", "Named_Snaps", "Named_Titles")

    fun cover(images: File, sys: String, key: String): File? =
        listOf("png", "jpg", "jpeg", "webp").map { File(images, "$sys/$key.$it") }.firstOrNull { it.length() > 0 }

    /** [games] si calcola nel thread di lavoro: cercare le ROM può richiedere tempo. */
    fun start(images: File, only: String?, games: () -> List<Game>) {
        if (running) return
        running = true; stop = false; sys = only; done = 0; total = 0; saved = 0
        thread(name = "immagini") {
            end = try { work(images, games()) } catch (_: IOException) { End.NO_SPACE }
            running = false
            onChange?.invoke()
        }
    }

    fun stop() { stop = true }

    // ------------------------------------------------------------ lavoro

    private var errors = 0
    private var last = 0L

    private fun work(images: File, games: List<Game>): End {
        errors = 0
        val todo = games.groupBy { it.sys }.map { (s, list) ->
            val none = File(images, "$s/.non-trovate")
            if (none.exists() && System.currentTimeMillis() - none.lastModified() > MONTH) none.delete()
            val skip = if (none.exists()) none.readLines().toSet() else emptySet()
            list.filter { it.key !in skip && cover(images, s, it.key) == null }
        }.filter { it.isNotEmpty() }
        total = todo.sumOf { it.size }
        onChange?.invoke()
        for (list in todo) {
            val dir = File(images, list[0].sys)
            if (!dir.isDirectory && !dir.mkdirs()) return End.NO_SPACE
            val bases = HashMap<String, Map<Int, String>>()
            for (g in list) {
                if (stop) return End.STOPPED
                val base = if (g.other != null) emptyMap() else bases.getOrPut(g.thumbs) { names(File(images, ".nomi"), g.thumbs) }
                val exact = if (g.other != null) g.title else if (base.isEmpty()) null else crcs(g).firstNotNullOfOrNull { base[it] }
                val outcome = fetch(g, exact, File(dir, "${g.key}.png"))
                if (stop) return End.STOPPED
                if (errors >= 3) return End.NO_NETWORK
                if (outcome == true) saved++
                // Solo se il server ha risposto che non c'è: dopo un errore di rete si riprova al prossimo giro.
                else if (outcome == false) File(dir, ".non-trovate").appendText(g.key + "\n")
                done++
                onChange?.invoke()
            }
        }
        return End.DONE
    }

    /** true salvata, false non esiste, null non si sa. */
    private fun fetch(g: Game, exact: String?, dest: File): Boolean? {
        var sure = true
        // Col nome esatto la scatola, poi la schermata, poi il titolo; con quelli a tentativi solo la scatola.
        val tries = if (exact != null) listOfNotNull(g.thumbs, g.other).flatMap { t -> KINDS.map { Triple(t, it, exact) } } else guesses(g.title).map { Triple(g.thumbs, KINDS[0], it) }
        for ((from, kind, n) in tries) {
            if (stop) return null
            val safe = n.map { if (it in "&*/:`<>?\\|\"") '_' else it }.joinToString("")
            val (code, data) = get("$imageHost/${enc(from)}/$kind/${enc(safe)}.png")
            if (code == 200 && data != null && isPng(data)) { errors = 0; write(dest, data); return true }
            // Un 200 che non è un'immagine è la pagina d'accesso di un Wi-Fi: vale come rete assente.
            if (code == 404) errors = 0 else { sure = false; errors++ }
            if (errors >= 3) return null
        }
        return if (sure) false else null
    }

    private fun isPng(d: ByteArray) = d.size > 200 && d[0] == 0x89.toByte() && d[1] == 'P'.code.toByte() && d[2] == 'N'.code.toByte() && d[3] == 'G'.code.toByte()

    private fun write(dest: File, data: ByteArray) {
        val tmp = File(dest.path + ".tmp")
        try { tmp.writeBytes(data) } catch (e: IOException) { tmp.delete(); throw e }
        if (!tmp.renameTo(dest)) { tmp.delete(); throw IOException(dest.path) }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    /** Codice della risposta (0 = nessuna) e contenuto. */
    private fun get(url: String): Pair<Int, ByteArray?> {
        val wait = last + pause - System.currentTimeMillis()
        if (wait in 1..pause) Thread.sleep(wait)
        last = System.currentTimeMillis()
        var c: HttpURLConnection? = null
        return try {
            c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", "KoghiEmulatorEngine")
            val code = c.responseCode
            val data = if (code == 200) c.inputStream.use { it.readBytes() } else null
            code to data
        } catch (_: IOException) { 0 to null } finally { c?.disconnect() }
    }

    // ------------------------------------------------------------ nomi

    /** CRC -> nome No-Intro. Il file resta sulla scheda e si rinnova dopo 30 giorni. */
    private fun names(dir: File, thumbs: String): Map<Int, String> {
        val f = File(dir, "$thumbs.dat")
        if (f.length() < 100 || System.currentTimeMillis() - f.lastModified() > MONTH) {
            val (_, data) = get("$dataHost/libretro/libretro-database/$REF/metadat/no-intro/${enc(thumbs)}.dat")
            // Solo un vero elenco sostituisce la copia: non la pagina d'accesso di un Wi-Fi.
            if (data != null && String(data, 0, minOf(data.size, 200)).trimStart().startsWith("clrmamepro")) { dir.mkdirs(); write(f, data) }
        }
        val out = HashMap<Int, String>()
        if (!f.exists()) return out
        var name = ""
        f.forEachLine { l ->
            val t = l.trim()
            if (t.startsWith("name \"")) name = t.substring(6).removeSuffix("\"")
            else if (t.startsWith("rom (")) t.substringAfterLast(" crc ", "").take(8).toLongOrNull(16)?.let { out[it.toInt()] = name }
        }
        return out
    }

    /** CRC del file intero e senza l'intestazione dei copiatori: nel database c'è l'uno o l'altro. */
    private fun crcs(g: Game): List<Int> = runCatching {
        val name: String; val d: ByteArray
        if (g.file.dir || g.exts.isEmpty() || g.file.size !in 1..MAX) return emptyList()
        if (g.file.ext == "zip") ZipInputStream(g.open(g.file).buffered()).use { z ->
            var found: Pair<String, ByteArray>? = null
            while (true) {
                val e = z.nextEntry ?: break
                if (e.isDirectory || e.name.substringAfterLast('.').lowercase() !in g.exts) continue
                // Con più ROM nello zip non si sa di quale cercare il nome.
                if (found != null || e.size > MAX) return emptyList()
                found = e.name to z.readBytes()
            }
            val f = found ?: return emptyList()
            name = f.first; d = f.second
        } else { name = g.file.name; d = g.open(g.file).use { it.readBytes() } }
        val skip = when (name.substringAfterLast('.').lowercase()) {
            "nes" -> 16
            "a78" -> 128
            "lnx" -> 64
            "sfc", "smc", "fig", "swc" -> if (d.size % 1024 == 512) 512 else 0
            "pce" -> if (d.size % 8192 == 512) 512 else 0
            else -> 0
        }
        listOf(0, skip).distinct().filter { it < d.size }.map { s -> CRC32().apply { update(d, s, d.size - s) }.value.toInt() }
    }.getOrDefault(emptyList())

    private const val MAX = 64L shl 20

    private val REGIONS = mapOf("(U)" to "(USA)", "(E)" to "(Europe)", "(J)" to "(Japan)", "(W)" to "(World)", "(UE)" to "(USA, Europe)",
        "(EU)" to "(USA, Europe)", "(JU)" to "(Japan, USA)", "(UJ)" to "(Japan, USA)", "(JUE)" to "(World)", "(UEJ)" to "(World)",
        "(F)" to "(France)", "(G)" to "(Germany)", "(K)" to "(Korea)", "(B)" to "(Brazil)", "(A)" to "(Australia)")

    /** Nomi da provare quando il CRC non basta: com'è, senza note e numero di disco, con la regione scritta per esteso o aggiunta. */
    fun guesses(title: String): List<String> {
        val clean = title.replace(Regex("\\[[^]]*]"), "").replace(Regex("\\((Disc|Disk|CD) ?[^)]*\\)", RegexOption.IGNORE_CASE), "").replace(Regex(" +"), " ").trim()
        val region = REGIONS.entries.firstOrNull { it.key in clean }
        return buildList {
            add(title); add(clean)
            if (region != null) add(clean.replace(region.key, region.value))
            if ('(' !in clean && clean.isNotEmpty()) for (r in listOf("USA", "Europe", "USA, Europe", "World")) add("$clean ($r)")
        }.distinct()
    }
}
