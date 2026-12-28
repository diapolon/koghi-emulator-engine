package it.koghisoft.engine

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.system.Os
import java.io.File
import java.text.Normalizer
import java.util.Locale
import java.util.zip.ZipInputStream

/** Un emulatore. [alias] è la voce con cui compare fra le app, vedi AndroidManifest. */
enum class Sys(val alias: String, val title: String, val core: String, val folder: String, val color: Int, val names: List<String>, val exts: List<String>,
    /** Nome della raccolta fra le miniature libretro. */
    val thumbs: String,
    /** BIOS indispensabili, da mettere in Bios: servono tutti i gruppi, di ognuno basta un file. */
    val bios: List<List<String>> = emptyList(),
    /** Presente nell'app ma non fra le icone finche' non lo si accende. */
    val extra: Boolean = false) {
    NES("Nes", "Nintendo NES", "fceumm", "NES", 0xC23B32, listOf("nes", "famicom", "fc", "nintendo nes"), listOf("nes", "fds", "unf", "unif", "zip"),
        "Nintendo - Nintendo Entertainment System"),
    SNES("Snes", "Super Nintendo", "snes9x", "SNES", 0x6B5CA5, listOf("snes", "sfc", "superfamicom", "super nintendo"), listOf("sfc", "smc", "fig", "swc", "bs", "zip"),
        "Nintendo - Super Nintendo Entertainment System"),
    GB("Gb", "Game Boy", "gambatte", "GB", 0x6E7F3A, listOf("gb", "gameboy", "game boy"), listOf("gb", "dmg", "zip"),
        "Nintendo - Game Boy"),
    GBC("Gbc", "Game Boy Color", "gambatte", "GBC", 0x2F8F6B, listOf("gbc", "gameboycolor", "game boy color"), listOf("gbc", "gb", "zip"),
        "Nintendo - Game Boy Color"),
    GBA("Gba", "Game Boy Advance", "mgba", "GBA", 0x4450B0, listOf("gba", "gameboyadvance", "game boy advance"), listOf("gba", "zip"),
        "Nintendo - Game Boy Advance"),
    VB("Vb", "Virtual Boy", "mednafen_vb", "VB", 0x8C2230, listOf("vb", "virtualboy", "virtual boy"), listOf("vb", "vboy", "zip"),
        "Nintendo - Virtual Boy", emptyList(), true),
    POKEMINI("Pokemini", "Pokémon mini", "pokemini", "POKEMINI", 0x5F8A3C, listOf("pokemini", "pokemonmini", "pokemon mini", "pokémon mini"), listOf("min", "zip"),
        "Nintendo - Pokemon Mini", emptyList(), true),
    SG1000("Sg1000", "SG-1000", "genesis_plus_gx", "SG1000", 0x4A6A8A, listOf("sg1000", "sg-1000", "sg 1000"), listOf("sg", "zip"),
        "Sega - SG-1000", emptyList(), true),
    MD("Md", "Mega Drive", "genesis_plus_gx", "MD", 0x2B5C9E, listOf("md", "megadrive", "genesis", "mega drive", "sega mega drive"), listOf("md", "gen", "smd", "bin", "zip"),
        "Sega - Mega Drive - Genesis"),
    SMS("Sms", "Master System", "genesis_plus_gx", "SMS", 0xA8324A, listOf("sms", "mastersystem", "master system", "ms"), listOf("sms", "sg", "zip"),
        "Sega - Master System - Mark III"),
    GG("Gg", "Game Gear", "genesis_plus_gx", "GG", 0x3A7C94, listOf("gg", "gamegear", "game gear"), listOf("gg", "zip"),
        "Sega - Game Gear"),
    SEGACD("Segacd", "Sega CD", "genesis_plus_gx", "SEGACD", 0x264A80, listOf("segacd", "megacd", "sega cd", "mega cd", "mega-cd", "sega-cd"), listOf("chd", "cue", "iso", "m3u"),
        "Sega - Mega-CD - Sega CD", listOf(listOf("bios_CD_U.bin", "bios_CD_E.bin", "bios_CD_J.bin")), true),
    PCE("Pce", "PC Engine", "mednafen_pce_fast", "PCE", 0xC9702B, listOf("pce", "pcengine", "tg16", "tgfx16", "turbografx16", "pc engine"), listOf("pce", "zip"),
        "NEC - PC Engine - TurboGrafx 16"),
    PCECD("Pcecd", "PC Engine CD", "mednafen_pce_fast", "PCECD", 0xA85A20, listOf("pcecd", "pcenginecd", "pc engine cd", "tgcd", "tg-cd", "turbografxcd"), listOf("chd", "cue", "ccd", "m3u"),
        "NEC - PC Engine CD - TurboGrafx-CD", listOf(listOf("syscard3.pce")), true),
    PS("Ps", "PlayStation", "pcsx_rearmed", "PS", 0x5A6472, listOf("ps", "psx", "ps1", "playstation"), listOf("chd", "cue", "pbp", "m3u"),
        "Sony - PlayStation"),
    NGP("Ngp", "Neo Geo Pocket", "mednafen_ngp", "NGP", 0x3D6FA8, listOf("ngp", "ngpc", "neogeopocket", "neogeopocketcolor", "neo geo pocket", "neo geo pocket color"), listOf("ngp", "ngc", "ngpc", "npc", "zip"),
        "SNK - Neo Geo Pocket", emptyList(), true),
    WS("Ws", "WonderSwan", "mednafen_wswan", "WS", 0x6A7078, listOf("ws", "wonderswan"), listOf("ws", "zip"),
        "Bandai - WonderSwan", emptyList(), true),
    WSC("Wsc", "WonderSwan Color", "mednafen_wswan", "WSC", 0x2F8A9C, listOf("wsc", "wonderswancolor", "wonderswan color"), listOf("wsc", "ws", "zip"),
        "Bandai - WonderSwan Color", emptyList(), true),
    A2600("A2600", "Atari 2600", "stella2014", "A2600", 0x8A5A34, listOf("a2600", "atari2600", "atari 2600", "2600"), listOf("a26", "bin", "zip"),
        "Atari - 2600", emptyList(), true),
    A7800("A7800", "Atari 7800", "prosystem", "A7800", 0x9C4A3A, listOf("a7800", "atari7800", "atari 7800", "7800"), listOf("a78", "bin", "zip"),
        "Atari - 7800", emptyList(), true),
    LYNX("Lynx", "Atari Lynx", "handy", "LYNX", 0xB07A2A, listOf("lynx", "atarilynx", "atari lynx"), listOf("lnx", "lyx", "o", "zip"),
        "Atari - Lynx", emptyList(), true),
    COLECO("Coleco", "ColecoVision", "gearcoleco", "COLECO", 0x3F4A5C, listOf("coleco", "colecovision"), listOf("col", "cv", "rom", "zip"),
        "Coleco - ColecoVision", listOf(listOf("colecovision.rom", "coleco.rom", "os7.u2")), true),
    INTV("Intv", "Intellivision", "freeintv", "INTV", 0x7A5A2C, listOf("intv", "intellivision"), listOf("int", "bin", "rom", "zip"),
        "Mattel - Intellivision", listOf(listOf("exec.bin"), listOf("grom.bin")), true),
    C64("C64", "Commodore 64", "vice_x64", "C64", 0x6A5AA8, listOf("c64", "commodore64", "commodore 64", "commodore"), listOf("d64", "t64", "tap", "prg", "crt", "g64", "d81", "zip"),
        "Commodore - 64", emptyList(), true),
    ZX("Zx", "ZX Spectrum", "fuse", "ZX", 0x3A3F48, listOf("zx", "zxspectrum", "zx spectrum", "spectrum"), listOf("tzx", "tap", "z80", "sna", "szx", "rzx", "scl", "trd", "dsk", "zip"),
        "Sinclair - ZX Spectrum", emptyList(), true),
    MSX("Msx", "MSX", "bluemsx", "MSX", 0x2A6E8C, listOf("msx", "msx1", "msx2", "msx2+", "msx2plus"), listOf("rom", "mx1", "mx2", "dsk", "cas", "zip"),
        "Microsoft - MSX", emptyList(), true),
    AMIGA("Amiga", "Amiga", "puae", "AMIGA", 0x9A4B3C, listOf("amiga", "commodoreamiga", "commodore amiga"), listOf("adf", "adz", "dms", "hdf", "hdz", "m3u", "zip"),
        "Commodore - Amiga", emptyList(), true),
    DOS("Dos", "DOS", "dosbox_pure", "DOS", 0x35507A, listOf("dos", "msdos", "ms-dos", "pc"), listOf("zip", "dosz", "exe", "com", "bat", "iso", "chd", "cue", "img", "ima", "vhd", "m3u", "conf"),
        "DOS", emptyList(), true),
    SCUMMVM("Scummvm", "ScummVM", "scummvm", "SCUMMVM", 0x4E7A3A, listOf("scummvm"), listOf("scummvm"),
        "ScummVM", emptyList(), true),
    FBNEO("Fbneo", "FinalBurn Neo", "fbneo", "FBNEO", 0xD0932B, listOf("fbneo", "fbn", "fba", "arcade", "neogeo", "neo geo", "cps1", "cps2", "cps3"), listOf("zip", "7z"),
        "FBNeo - Arcade Games"),
    MAME("Mame", "MAME 2003+", "mame2003_plus", "MAME", 0x7A4A9C, listOf("mame", "mame2003", "mame2003p", "mame2003-plus", "mame2003plus", "mame 2003", "mame 2003 plus"), listOf("zip"),
        "MAME");

    val id get() = name.lowercase()
    /** I file hanno una sigla per nome ("mslug.zip"): il titolo sta in un elenco. */
    val arcade get() = this == FBNEO || this == MAME

    companion object {
        fun of(component: ComponentName?): Sys? = component?.className?.substringAfterLast('.')?.let { a -> entries.firstOrNull { it.alias == a } }
    }
}

/** [key]: nome usato per salvataggi e stati. [test]: ROM di prova contenuta nell'app. [base]: la cartella che va presa tutta. */
class Rom(val sys: Sys, val item: Item, val key: String, val title: String = item.file.nameWithoutExtension, val test: Boolean = false, val base: Item? = null) {
    val file get() = item.file
    val initial: Char = Normalizer.normalize(title, Normalizer.Form.NFD).firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#'
}

/** [peak]: volume massimo sentito, -1 = audio spento. [colors]: colori diversi sullo schermo, fino a 16. */
/** [mhz]: frequenza del processore durante la prova, 0 = non si legge. [fast]: percentuale di tempo sui core veloci. */
class Check(val fps: Double, val target: Double, val load: Double, val gaps: Int, val peak: Int, val colors: Int, val mhz: Int, val fast: Int, val why: String) {
    val slow get() = fps < target * 0.985
    val quick get() = fps > target * 1.05
    val ok get() = !slow && !quick && gaps == 0 && peak > 300 && colors >= 2
}

class Engine(val ctx: Context) {
    private val sp = ctx.getSharedPreferences("engine", Context.MODE_PRIVATE)

    val shelf = Shelf(ctx)
    /** Negli elenchi si conferma con il tasto in basso (Xbox) o a destra (Nintendo). */
    var nintendo: Boolean
        get() = sp.getBoolean("nintendo", false)
        set(v) = sp.edit().putBoolean("nintendo", v).apply()
    /** A/B e X/Y scambiati durante il gioco. */
    var swap: Boolean
        get() = sp.getBoolean("swap", false)
        set(v) = sp.edit().putBoolean("swap", v).apply()

    /** L'ultima cosa usata negli elenchi è un gamepad: alcune console non lo dichiarano ad Android. */
    var padUsed: Boolean
        get() = sp.getBoolean("pad", false)
        set(v) { if (v != padUsed) sp.edit().putBoolean("pad", v).apply() }
    val touch get() = !padUsed && !TouchPad.hasGamepad()
    /** Fotogrammi, carico e audio scritti sullo schermo in tutti i giochi; nelle ROM di prova ci sono sempre. */
    var measure: Boolean
        get() = sp.getBoolean("measure", false)
        set(v) = sp.edit().putBoolean("measure", v).apply()
    /** ROM di prova in fondo agli elenchi. */
    var tests: Boolean
        get() = sp.getBoolean("tests", true)
        set(v) = sp.edit().putBoolean("tests", v).apply()

    fun lastPlayed(r: Rom) = sp.getLong("last:${r.sys.id}/${r.key}", 0)
    private fun played(r: Rom) = "last:${r.sys.id}/${r.key}".let { sp.edit().putLong(it, System.currentTimeMillis()).putString("trying", it).putString("file:${r.sys.id}/${r.key}", r.file.path).putString("title:${r.sys.id}/${r.key}", r.title).apply() }

    class Recent(val sys: Sys, val key: String, val title: String, val time: Long, val paused: Boolean)

    /** Gli ultimi giochi aperti, piu' quelli in [also] ("snes/Nome"), dal piu' recente. */
    fun recent(max: Int, also: Set<String>): List<Recent> {
        val last = sp.all.mapNotNull { (k, v) -> if (k.startsWith("last:") && v is Long && v > 0 && !k.endsWith("/koghi-test")) k.substring(5) to v else null }.sortedByDescending { it.second }
        return last.filterIndexed { i, (id, _) -> i < max || id in also }.mapNotNull { (id, t) ->
            val s = Sys.entries.firstOrNull { it.id == id.substringBefore('/') } ?: return@mapNotNull null
            val k = id.substringAfter('/')
            Recent(s, k, sp.getString("title:$id", null) ?: (if (s.arcade) titles(s)[k.lowercase()] else null)?.ifEmpty { null } ?: k, t, File(home, "Saves/${s.id}/$k.auto.state").exists())
        }
    }

    /** Un gioco che non c'e' piu' non va riproposto. */
    fun forget(s: Sys, key: String) = sp.edit().remove("last:${s.id}/$key").apply()

    // ------------------------------------------------------------ cartelle

    /** Salvataggi, BIOS e immagini: la cartella dell'app, che i gestori di file vedono in Android/media. */
    val home get() = shelf.home

    fun createFolders(): File {
        for (b in shelf.own) for (s in Sys.entries) File(b, "Roms/${s.folder}").mkdirs()
        File(home, "Bios").mkdirs(); File(home, "Saves").mkdirs()
        // Le ROM non sono foto: la galleria non deve cercarci dentro.
        for (b in shelf.own) runCatching { File(b, ".nomedia").createNewFile() }
        return home
    }

    /** La ROM di prova di un sistema: sta nell'app, quindi si apre anche senza accesso ai file. */
    fun test(s: Sys, always: Boolean = false): Rom? {
        if (!tests && !always) return null
        val f = File(unpack(), "Test/${s.folder}").listFiles().orEmpty().firstOrNull { it.extension.lowercase() in s.exts || s == Sys.SCUMMVM } ?: return null
        return Rom(s, Item(f), "koghi-test", ctx.getString(R.string.test_rom), true)
    }

    fun roms(s: Sys): List<Rom> {
        if (s == Sys.SCUMMVM || s == Sys.DOS) return folders(s)
        val files = shelf.systems(s.names).flatMap { shelf.walk(it, 3) }.filter { it.ext in s.exts }.distinctBy { it.file.path }
        // I dischi elencati in un .m3u si aprono da lì.
        val inPlaylist = files.filter { it.ext == "m3u" }.flatMap { m -> playlist(m).map { File(m.file.parentFile, it).normalize().path } }.toSet()
        val titles = if (s.arcade) titles(s) else emptyMap()
        // Titolo vuoto: è un BIOS, serve agli altri giochi ma non si avvia.
        val list = files.filter { it.file.path !in inPlaylist && titles[it.file.nameWithoutExtension.lowercase()] != "" }
        return keys(s, list.map { it.file to it.file.nameWithoutExtension }).zip(list).map { (k, i) -> Rom(s, i, k.second, titles[i.file.nameWithoutExtension.lowercase()] ?: i.file.nameWithoutExtension) }.sortedBy { it.title.lowercase() }
    }

    private fun text(i: Item) = runCatching { if (i.size > 1 shl 20) "" else shelf.open(i).use { it.readBytes() }.toString(Charsets.UTF_8) }.getOrDefault("")
    private fun playlist(m: Item) = text(m).lines().map { it.trim().removePrefix("\uFEFF").substringBefore('|') }.filter { it.isNotEmpty() && !it.startsWith("#") }

    /** Il nome di ogni gioco per salvataggi e stati. Fra due file con lo stesso nome lo tiene quello con cui si e' gia' giocato,
     *  o il primo della cartella principale: aggiungere un doppione non deve far sparire i salvataggi dell'altro. */
    private fun keys(s: Sys, files: List<Pair<File, String>>): List<Pair<File, String>> {
        val used = HashSet<String>()
        val saved by lazy { File(home, "Saves/${s.id}").list().orEmpty().toList() }
        fun has(k: String) = saved.any { it.startsWith("$k.") }
        val out = HashMap<File, String>()
        for ((name, group) in files.groupBy { it.second }) {
            val n = short(name)
            if (group.size == 1) { out[group[0].first] = n; used += n; continue }
            val owner = sp.getString("file:${s.id}/$n", null)
            for ((i, f) in group.map { it.first }.sortedWith(compareBy({ it.path != owner }, { it.path.count { c -> c == '/' } }, { it.path })).withIndex()) {
                val long = short("$name [${f.parentFile?.name}, ${f.extension.ifEmpty { "dir" }}]")
                // Le versioni prima della 0.9 davano a tutti il nome lungo: se i salvataggi sono li', restano li'.
                var k = if (i == 0 && (has(n) || !has(long))) n else long
                var c = 2
                while (!used.add(k)) k = short("$long ${c++}")
                out[f] = k
            }
        }
        return files.map { it.first to out[it.first]!! }
    }

    /** I nomi dei file hanno un limite di 255 byte, estensioni comprese. */
    private fun short(k: String): String {
        if (k.toByteArray().size <= 190) return k
        var t = k
        while (t.toByteArray().size > 175) t = t.dropLast(if (t.length > 1 && Character.isLowSurrogate(t.last())) 2 else 1)
        return t + " ~" + "%08x".format(k.hashCode())
    }

    /** ScummVM: una cartella per gioco. DOS: archivi e dischi, piu' le cartelle gia' scompattate, ognuna con il suo programma. */
    private fun folders(s: Sys): List<Rom> {
        val out = ArrayList<Rom>()
        for (d in shelf.systems(s.names)) {
            val all = shelf.list(d)
            all.filter { !it.dir && it.ext in s.exts }.forEach { out += Rom(s, it, it.file.nameWithoutExtension) }
            for (g in all.filter { it.dir }) {
                val first = shelf.list(g)
                var inside = first.filter { !it.dir }
                // DOOM/DOOM/DOOM.EXE: se fuori non c'e' niente da avviare si guarda un livello piu' sotto.
                if (s == Sys.DOS && program(g.name, inside) == null) inside = first.filter { it.dir }.flatMap { x -> shelf.list(x).filter { !it.dir } }
                val f = if (s == Sys.SCUMMVM) inside.firstOrNull { it.ext == "scummvm" } ?: g else program(g.name, inside) ?: continue
                out += Rom(s, f, g.name, g.name, false, g)
            }
        }
        val list = out.distinctBy { it.file }
        return keys(s, list.map { it.file to it.key }).zip(list).map { (k, r) -> Rom(s, r.item, k.second, r.title, false, r.base) }.sortedBy { it.title.lowercase() }
    }

    /** Il programma da avviare in una cartella DOS: un disco se c'e', o l'eseguibile che somiglia al nome, o il piu' grande. */
    private fun program(name: String, files: List<Item>): Item? {
        fun with(vararg e: String) = files.filter { it.ext in e }
        with("conf", "m3u", "cue", "dosz", "iso", "chd").firstOrNull { it.name.lowercase() != "dosbox.conf" }?.let { return it }
        val short = name.lowercase().filter { it.isLetterOrDigit() }
        val run = with("exe", "com", "bat").filter { f -> SETUP.none { f.name.lowercase().startsWith(it) } }.ifEmpty { with("exe", "com", "bat") }
        return run.firstOrNull { val n = it.file.nameWithoutExtension.lowercase(); n.length > 2 && (short.startsWith(n) || n.startsWith(short)) }
            ?: run.maxByOrNull { it.size } ?: with("img", "ima", "vhd", "zip").firstOrNull()
    }

    // ------------------------------------------------------------ copia di un gioco scelto fuori dall'app

    /** Se per aprirlo bisogna prima copiarlo. */
    fun outside(r: Rom) = r.item.doc != null

    /** Il file da aprire: il suo, o la copia se sta in una cartella scelta. null = fermato, o l'originale non c'è più. */
    fun bring(r: Rom, progress: (Float) -> Unit, go: () -> Boolean): File? {
        if (!outside(r)) return r.file
        val files = needed(r)
        val top = (r.base ?: r.item.parent)!!.file
        val main = if (r.base != null) r.base.name + r.file.path.removePrefix(r.base.file.path) else r.file.relativeTo(top).path
        return shelf.bring(r.sys.id, r.key, r.file.path, files, main, progress, go)
    }

    /** Tutto quello che serve a un gioco, con il percorso rispetto alla sua cartella. */
    private fun needed(r: Rom): List<Pair<Item, String>> {
        if (r.base != null) return shelf.walk(r.base, 8).map { it to r.base.name + it.file.path.removePrefix(r.base.file.path) }
        val dir = r.item.parent ?: return listOf(r.item to r.item.name)
        val lists = HashMap<String, List<Item>>()
        fun inside(d: Item) = lists.getOrPut(d.file.path) { shelf.list(d) }
        val out = LinkedHashMap<String, Item>()
        fun add(i: Item) = out.put(i.file.path.removePrefix(dir.file.path + "/"), i) == null
        if (r.sys.arcade) {
            // L'originale di un clone, i BIOS della scheda e i dischi (una cartella con lo stesso nome).
            val need = parents(r.sys); val seen = HashSet<String>(); val next = ArrayDeque(listOf(r.file.nameWithoutExtension.lowercase()))
            while (next.isNotEmpty()) {
                val n = next.removeFirst()
                if (!seen.add(n)) continue
                for (i in inside(dir)) if (i.file.nameWithoutExtension.lowercase() == n) { if (i.dir) shelf.walk(i, 2).forEach(::add) else if (i.ext in r.sys.exts) add(i) }
                next += need[n].orEmpty()
            }
            return out.map { it.value to it.key }
        }
        /** Un file nominato in un elenco: maiuscole e barre possono non combaciare. */
        fun find(from: Item, path: String): Item? = path.replace('\\', '/').removePrefix("./").split('/').fold(from as Item?) { d, p -> d?.let { x -> inside(x).firstOrNull { it.name == p } ?: inside(x).firstOrNull { it.name.equals(p, true) } } }
        fun take(i: Item) {
            if (!add(i)) return
            val d = i.parent!!
            if (i.ext in DISCS) inside(d).filter { !it.dir && it.ext in listOf("sbi", "img", "sub") && it.file.nameWithoutExtension.equals(i.file.nameWithoutExtension, true) }.forEach { add(it) }
            when (i.ext) {
                "m3u" -> playlist(i).mapNotNull { find(d, it) }.filter { !it.dir }.forEach(::take)
                "cue" -> CUE.findAll(text(i)).mapNotNull { find(d, it.groupValues[1].ifEmpty { it.groupValues[2] }) }.filter { !it.dir }.forEach { add(it) }
            }
        }
        take(r.item)
        return out.map { it.value to it.key }
    }

    private fun parents(s: Sys): Map<String, List<String>> = synchronized(needs) {
        needs.getOrPut(s) { File(unpack(), "Dats/${s.id}.parents.tsv").readLines().associate { it.substringBefore('\t') to it.substringAfter('\t').split(' ') } }
    }

    private fun titles(s: Sys): Map<String, String> = synchronized(known) {
        known.getOrPut(s) { File(unpack(), "Dats/${s.id}.tsv").readLines().associate { it.substringBefore('\t') to it.substringAfter('\t') } }
    }

    /** I giochi lasciati in sospeso, con una sola lettura della cartella. */
    fun paused(s: Sys): Set<String> = File(home, "Saves/${s.id}").list().orEmpty().filter { it.endsWith(".auto.state") }.map { it.removeSuffix(".auto.state") }.toSet()

    fun autoState(r: Rom) = File(home, "Saves/${r.sys.id}/${r.key}.auto.state")

    // ------------------------------------------------------------ immagini

    val images get() = File(home, "Images")
    fun cover(r: Rom): File? = if (r.test) null else cover(r.sys, r.key)
    fun cover(s: Sys, key: String): File? = Covers.cover(images, s.id, key)

    /** Scarica le immagini che mancano, per un emulatore o ([s] = null) per tutti. */
    fun covers(s: Sys?) = Covers.start(images, s?.id) {
        // Le immagini sono solo dell'elenco: non devono comparire nella galleria.
        runCatching { images.mkdirs(); File(images, ".nomedia").createNewFile() }
        (if (s != null) listOf(s) else Sys.entries).flatMap { roms(it) }.map { r ->
            // Nella cartella Game Boy Color ci sono spesso anche giochi Game Boy.
            val thumbs = when (r.file.extension.lowercase()) {
                "gb" -> Sys.GB.thumbs
                "ws" -> Sys.WS.thumbs
                "ngc", "ngpc", "npc" -> "SNK - Neo Geo Pocket Color"
                else -> r.sys.thumbs
            }
            Covers.Game(r.sys.id, r.key, r.title, r.item, shelf::open, thumbs, r.sys.exts - "zip", if (r.sys == Sys.FBNEO) Sys.MAME.thumbs else if (r.sys == Sys.MAME) Sys.FBNEO.thumbs else if (r.sys == Sys.MSX) "Microsoft - MSX2" else null)
        }
    }

    /** Come sta andando, o com'è finita. */
    fun coversText(): String = when {
        Covers.running -> if (Covers.total == 0) ctx.getString(R.string.searching) else ctx.getString(R.string.covers_at, Covers.done, Covers.total)
        Covers.end == Covers.End.NO_NETWORK -> ctx.getString(R.string.covers_net)
        Covers.end == Covers.End.NO_SPACE -> ctx.getString(R.string.covers_space)
        Covers.total == 0 -> ctx.getString(R.string.covers_none)
        else -> ctx.getString(R.string.covers_done, Covers.saved, Covers.total)
    }

    // ------------------------------------------------------------ avvio

    /** Dati del motore dentro l'app, aggiornati a ogni nuova versione. */
    private fun unpack(): File = synchronized(lock) {
        val root = File(ctx.filesDir, "m")
        val stamp = File(root, "versione")
        val version = ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime.toString()
        if (!stamp.exists() || stamp.readText() != version) {
            // Mai una cancellazione ricorsiva qui: Saves e Bios sono collegamenti alle cartelle vere.
            root.mkdirs()
            ZipInputStream(ctx.assets.open("mosaik.zip")).use { z ->
                generateSequence { z.nextEntry }.forEach { e ->
                    val f = File(root, e.name)
                    if (e.isDirectory) f.mkdirs() else { f.parentFile!!.mkdirs(); f.outputStream().use(z::copyTo) }
                }
            }
            for (d in listOf("System", "Logs", "Cores")) File(root, d).mkdirs()
            for (s in Sys.entries) link(File(ctx.applicationInfo.nativeLibraryDir, "lib${s.core}_libretro.so"), File(root, "Cores/${s.core}_libretro.so"))
            stamp.writeText(version)
        }
        root
    }

    /** Prepara i dati in anticipo, fuori dal thread dello schermo: dopo un aggiornamento ci vuole qualche secondo. */
    fun warm() { runCatching { unpack() } }

    fun licence(file: String) = File(unpack(), "Licences/$file")

    /** Cartella di lavoro del motore: i dati suoi dentro l'app, salvataggi e BIOS fuori. */
    private fun prepare(): File {
        val root = unpack()
        runCatching { File(home, "Saves").mkdirs(); File(home, "Saves/.nomedia").createNewFile() }   // le anteprime degli stati non vanno nella galleria
        for (d in listOf("Saves", "Bios")) { File(home, d).mkdirs(); link(File(home, d), File(root, d)) }
        val settings = File(root, "System/settings.json")
        val lang = Locale.getDefault().language.takeIf { it in setOf("it", "en", "es", "fr", "de", "pt") } ?: "en"
        // Le scelte fatte nel menu del gioco restano: si scrive solo la prima volta.
        if (!settings.exists()) settings.writeText(
            """{"theme":"tessera","variant":"dark","device":"smartpro","language":"$lang","autosave_exit":true,"volume":20,"brightness":10,"key_home":2}""")
        return root
    }

    /** Perché l'ultimo gioco non è partito, detto una volta sola. */
    fun takeFailure(): String? {
        val f = File(ctx.filesDir, "m/System/last-failure.txt")
        if (!f.exists()) return null
        val why = runCatching { f.readText().split('\t').getOrNull(2)?.trim() }.getOrNull().orEmpty()
        f.delete()
        // Non è stato giocato: non deve salire in cima ai recenti.
        sp.getString("trying", null)?.let { sp.edit().remove(it).apply() }
        return why
    }

    private fun link(to: File, at: File) {
        if (runCatching { Os.readlink(at.path) }.getOrNull() == to.path) return
        at.delete()
        Os.symlink(to.path, at.path)
    }

    private fun mark(s: Sys, key: String) = android.net.Uri.Builder().scheme("koghi").authority(s.id).appendPath(key).build()
    private fun mark(r: Rom) = mark(r.sys, r.key)

    private fun games() = ctx.getSystemService(ActivityManager::class.java).appTasks
        .filter { t -> runCatching { t.taskInfo.baseIntent.component?.className == PlayActivity::class.java.name }.getOrDefault(false) }

    /** Il gioco ancora aperto in secondo piano: lo si riporta davanti invece di farlo ripartire. [key] null = qualunque di [s]. */
    fun back(s: Sys, key: String?): Boolean {
        val alive = ctx.getSystemService(ActivityManager::class.java).runningAppProcesses.orEmpty().any { it.processName.endsWith(":play") }
        if (!alive) return false
        val t = games().firstOrNull { val d = it.taskInfo.baseIntent.data; d?.authority == s.id && (key == null || d == mark(s, key)) } ?: return false
        return runCatching { t.moveToFront() }.isSuccess
    }

    /** [file]: quello che ha reso [bring]. */
    fun play(r: Rom, file: File, resume: Boolean, report: File? = null) {
        // Una partita lasciata in sospeso ha già salvato quando è andata in secondo piano.
        ctx.getSystemService(ActivityManager::class.java).runningAppProcesses.orEmpty()
            .filter { it.processName.endsWith(":play") }.forEach { android.os.Process.killProcess(it.pid) }
        for (t in games()) runCatching { t.finishAndRemoveTask() }
        val root = prepare()
        if (r.sys == Sys.MSX) msxBios(root)
        takeFailure()
        played(r)
        writeSwitch(root)
        val args = mutableListOf("--root", root.path, "--core", "$root/Cores/${r.sys.core}_libretro.so", "--rom", file.path,
            "--title", r.title, "--system", r.sys.id, "--key", r.key)
        // Le prove di ColecoVision e Intellivision hanno un avvio loro al posto del BIOS vero.
        if (r.test && r.sys.bios.isNotEmpty()) args += listOf("--bios", "$root/Test/Bios")
        if (resume) args += "--resume"
        if (measure || r.test) args += "--measure"
        if (report != null) args += listOf("--auto-test", report.path)
        ctx.startActivity(PlayActivity.intent(ctx, args.toTypedArray(), swap, touch && report == null, if (report == null) mark(r) else null))
    }

    // ------------------------------------------------------------ cambia gioco

    /** Le ultime partite per "Cambia gioco" nel menu, quella che parte in testa. */
    private fun writeSwitch(root: File) = runCatching {
        fun clean(t: String) = t.replace(Regex("[\\t\\r\\n]"), " ")
        File(root, "System/cambio.txt").delete()
        File(root, "System/cambio.tsv").writeText(recent(8, emptySet()).joinToString("") { g ->
            val state = File(home, "Saves/${g.sys.id}/${g.key}.auto.state")
            val image = cover(g.sys, g.key) ?: File(state.path + ".png").takeIf { g.paused && it.exists() }
            listOf(g.sys.id, g.key, clean(g.title), g.sys.title, if (g.paused) "1" else "0", image?.path ?: "-", (if (g.paused) state.lastModified() else g.time) / 1000, 0).joinToString("\t") + "\n"
        })
    }

    /** Il gioco scelto con "Cambia gioco" nella partita appena chiusa, detto una volta sola. */
    fun switched(): Pair<Sys, String>? = runCatching {
        val f = File(ctx.filesDir, "m/System/cambio.txt")
        if (!f.exists()) return null
        // Una scelta vecchia non deve far partire niente quando si apre un elenco.
        val fresh = System.currentTimeMillis() - f.lastModified() in -5_000L..60_000L
        val (s, k) = f.readText().trimEnd('\n').split('\t', limit = 2)
        f.delete()
        Sys.entries.firstOrNull { it.id == s }?.takeIf { fresh }?.let { it to k }
    }.getOrNull()

    // ------------------------------------------------------------ prova automatica

    private fun report(s: Sys) = File(ctx.cacheDir, "prova-${s.id}.txt")

    /** Quelli con una ROM di prova: per i lettori CD servirebbe il BIOS vero. */
    val checks by lazy { Sys.entries.filter { test(it, true) != null } }

    /** Avvia la ROM di prova, che si sfoglia da sola, misura e si chiude. */
    fun check(s: Sys): Boolean {
        report(s).delete(); File(report(s).path + ".stop").delete()
        val r = test(s, true) ?: return false
        play(r, r.file, false, report(s))
        return true
    }

    /** Fermata a mano con Indietro. */
    fun stopped(s: Sys) = File(report(s).path + ".stop").exists()

    /** L'esito; null = la prova non e' arrivata in fondo. */
    fun checked(s: Sys): Check? = runCatching {
        val l = report(s).readLines()
        val v = l[0].trim().split(' ').map { it.toDouble() }
        Check(v[0], v[1], (v[2] * v[1] / 10).coerceAtMost(100.0), v[4].toInt(), v[5].toInt(), v[6].toInt(), v[7].toInt(), v[8].toInt(), l.getOrElse(1) { "" })
    }.getOrNull()

    // ------------------------------------------------------------ voci fra le app

    fun component(s: Sys) = ComponentName(ctx.packageName, "it.koghisoft.engine.${s.alias}")

    fun shown(s: Sys) = when (ctx.packageManager.getComponentEnabledSetting(component(s))) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> !s.extra
        else -> false
    }

    fun show(s: Sys, on: Boolean) { if (on != shown(s)) ctx.packageManager.setComponentEnabledSetting(component(s),
        if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP) }

    /** I BIOS che mancano, scritti come si leggono; null = c'e' tutto. */
    fun missingBios(s: Sys): String? = 
        s.bios.filter { g -> g.none { File(home, "Bios/$it").length() > 0 } }.takeIf { it.isNotEmpty() }?.joinToString(", ") { it.first() }

    // ------------------------------------------------------------ MSX

    /** I BIOS veri di un MSX2+, facoltativi: le cartucce vanno anche con quello libero, dischi e cassette no. */
    private fun msxFiles(): Map<String, File> = listOf("Bios/MSX", "Bios", "Bios/Machines/Shared Roms").flatMap { File(home, it).listFiles().orEmpty().toList() }
        .filter { it.isFile && it.length() > 0 }.reversed().associateBy { it.name.lowercase() }

    /** Collega i BIOS trovati, comunque siano scritti i nomi, e toglie dalla configurazione le schede facoltative che mancano. */
    private fun msxBios(root: File) {
        val have = msxFiles()
        val machines = File(root, "Cores/bluemsx/Machines")
        val shared = File(machines, "Shared Roms").apply { mkdirs() }
        shared.listFiles().orEmpty().forEach { it.delete() }
        for (m in listOf("MSX", "MSX2", "MSX2+")) {
            val model = File(machines, "$m/modello.ini").readLines()
            File(machines, "$m/config.ini").writeText(model.filter { line ->
                val name = line.substringAfter("Shared Roms/", "").substringBefore('"')
                val f = have[name.lowercase()]
                if (name.isNotEmpty() && f != null) link(f, File(shared, name))
                name.isEmpty() || f != null || name in MSX_NEEDED
            }.joinToString("\r\n", postfix = "\r\n"))
        }
    }

    /** Amiga senza Kickstart: si parte lo stesso, con il sostituto libero, ma molti giochi non vanno. */
    fun noKickstart(s: Sys) = s == Sys.AMIGA && File(home, "Bios").list().orEmpty().none { it.startsWith("kick", true) || it.startsWith("amiga-os-", true) }

    /** Dischi del C64: il programma del lettore 1541 non e' libero e lo mette l'utente; il resto parte con le ROM libere. */
    private fun missing1541(r: Rom): String? {
        val need = when (r.file.extension.lowercase()) { "d64", "g64" -> "1541"; "d81" -> "1581"; else -> return null }
        val there = listOf("Bios/C64", "Bios/c64", "Bios").flatMap { File(home, it).list().orEmpty().toList() }.map { it.lowercase() }
        val codes = if (need == "1541") listOf("1541", "325302", "251968") else listOf("1581", "318045")
        return if (there.any { n -> codes.any { it in n } }) null else "C64/dos$need"
    }

    /** Quello che manca per aprire proprio questo gioco; null = parte. */
    fun missingFor(r: Rom): String? = if (r.sys == Sys.C64) missing1541(r) else if (r.sys != Sys.MSX || r.file.extension.lowercase() !in setOf("dsk", "cas")) missingBios(r.sys)
        else (MSX2P + if (r.file.extension.equals("dsk", true)) listOf("PANASONICDISK.rom") else emptyList()).filter { it.lowercase() !in msxFiles() }
            .takeIf { it.isNotEmpty() }?.joinToString(", ")

    private companion object {
        val needs = HashMap<Sys, Map<String, List<String>>>()
        val DISCS = setOf("cue", "ccd", "iso", "chd", "img", "bin", "pbp")
        val CUE = Regex("""^\s*FILE\s+(?:"([^"]+)"|(\S+))""", setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE))
        val SETUP = listOf("setup", "install", "uninst", "config", "readme", "help", "dos4gw", "sound", "cwsdpmi", "unz", "pkunzip")
        val lock = Any(); val known = HashMap<Sys, Map<String, String>>()
        val MSX2P = listOf("MSX2P.rom", "MSX2PEXT.rom")
        val MSX_NEEDED = MSX2P + listOf("PANASONICDISK.rom", "MSX.rom", "MSX2.rom", "MSX2EXT.rom")
    }
}
