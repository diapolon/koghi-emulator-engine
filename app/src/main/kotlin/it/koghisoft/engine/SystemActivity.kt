package it.koghisoft.engine

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.KeyEvent
import android.widget.Toast
import java.io.File
import kotlin.concurrent.thread

/** I giochi di un emulatore. Ogni voce fra le app apre questa schermata sul suo sistema. */
class SystemActivity : ListActivity() {
    private var sys: Sys? = null
    private var roms: List<Rom> = emptyList()
    private var busy = false
    private var note = ""
    private var paused: Set<String> = emptySet()
    private var fromIcon = true   // appena aperta dalla sua icona
    private var wanted = false    // la schermata iniziale ha chiesto un gioco preciso
    private var direct = false    // il gioco in corso è partito da lì: quando finisce si torna lì, non all'elenco

    // Se Android ha chiuso l'app durante la partita, al ritorno non si ricomincia dal gioco chiesto allora.
    override fun onCreate(state: android.os.Bundle?) { super.onCreate(state); if (state != null) { fromIcon = false; direct = state.getBoolean("direct") } }
    override fun onSaveInstanceState(out: android.os.Bundle) { super.onSaveInstanceState(out); out.putBoolean("direct", direct) }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); fromIcon = true; direct = false; wanted = false }

    override fun onResume() {
        super.onResume()
        busy = false; front = true
        engine.takeFailure()?.let { Toast.makeText(this, getString(R.string.not_started, it).trim(), Toast.LENGTH_LONG).show() }
        // "Cambia gioco": si passa all'altro gioco, e alla fine si torna da dove si era partiti.
        engine.switched()?.let { (s, k) -> val list = !direct; onNewIntent(Intent().setComponent(engine.component(s)).putExtra("game", k).putExtra("list", list)) }
        val s = Sys.of(intent.component) ?: return finish()
        // Uscendo con Home il gioco resta aperto: l'icona riporta li', non all'elenco.
        val icon = fromIcon; fromIcon = false
        val want = if (icon) intent.getStringExtra("game") else null
        if (direct && !icon) { direct = false; engine.shelf.pushLater(); return finish() }
        if (want != null) { if (engine.back(s, want)) { direct = !intent.getBooleanExtra("list", false); return } }
        else if (icon && engine.back(s, null)) return
        wanted = want != null
        val keep = if (s == sys) roms.getOrNull(screen.sel)?.key else null
        sys = s
        engine.shelf.pushLater()
        screen.title = s.title; screen.tint = s.color; screen.wide = true; screen.art = null
        screen.empty = getString(R.string.searching)
        thread {
            // Prima quelli giocati di recente, poi gli altri in ordine alfabetico.
            // I BIOS aggiunti da poco nella cartella scelta, prima di dire che mancano.
            engine.shelf.pull(false, s.id)
            val all = engine.roms(s)
            val recent = all.filter { engine.lastPlayed(it) > 0 }.sortedByDescending { engine.lastPlayed(it) }.take(5)
            val list = recent + (all - recent.toSet()) + listOfNotNull(engine.test(s))
            val inPause = engine.paused(s)
            runOnUiThread {
                if (s != sys) return@runOnUiThread
                paused = inPause; fill(s, list, want ?: keep)
                if (want == null || !front) return@runOnUiThread
                val r = all.firstOrNull { it.key == want }
                if (r != null) { play(r, true); if (!busy) wanted = false } else {
                    wanted = false
                    // Con la scheda tolta l'elenco è vuoto: il gioco potrebbe tornare.
                    if (all.isNotEmpty()) engine.forget(s, want)
                    Toast.makeText(this, R.string.not_found, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun chosen() = engine.shelf.games.isNotEmpty() || engine.shelf.vault != null

    private fun fill(s: Sys, list: List<Rom>, keep: String?) {
        roms = list
        val n = list.count { !it.test }
        val none = getString(if (chosen()) R.string.no_games else R.string.need_folder, s.folder, s.exts.joinToString(" ") { ".$it" })
        screen.empty = none
        // Con la sola ROM di prova l'elenco non è vuoto: il consiglio va in alto.
        note = if (list.isEmpty()) "" else if (n > 0) resources.getQuantityString(R.plurals.games, n, n)
            else if (!chosen()) getString(R.string.need_folder_short) else getString(if (s == Sys.SCUMMVM) R.string.only_folder else R.string.only_test, s.folder)
        header()
        screen.show(list.map { r -> Row(r.title, if (r.key in paused) getString(R.string.paused) else "", r.initial) { play(r, true) } },
            list.indexOfFirst { it.key == keep }.coerceAtLeast(0))
        onSelect(screen.sel)
    }

    /** Durante lo scaricamento il conto dei giochi lascia il posto all'avanzamento. */
    private fun head() = engine.missingBios(sys!!)?.let { getString(R.string.no_bios, it) } ?: (if (engine.noKickstart(sys!!)) getString(R.string.no_kickstart) else note)
    private fun header() { screen.note = if (Covers.running) getString(R.string.covers) + ": " + engine.coversText() else head(); screen.invalidate() }

    override fun onCovers(ended: Boolean) {
        // L'esito resta scritto finché si resta qui: gli avvisi spariscono in fretta.
        if (ended) note = engine.coversText()
        header()
        if (screen.art == null || ended) onSelect(screen.sel)
    }

    private fun play(r: Rom, resume: Boolean) {
        if (busy) return
        // Senza BIOS lo schermo resterebbe nero: meglio dirlo prima.
        if (!r.test) engine.missingFor(r)?.let { return Toast.makeText(this, getString(R.string.no_bios, it), Toast.LENGTH_LONG).show() }
        if (resume && engine.back(r.sys, r.key)) return
        busy = true
        val again = resume && engine.autoState(r).exists()
        if (!engine.outside(r)) return start(r, r.file, again)
        // Un gioco in una cartella scelta si copia la prima volta: con un CD ci vuole un po', e Indietro ferma tutto.
        cancel = false
        val from = System.currentTimeMillis(); var shown = 0L
        thread {
            val f = try {
                engine.bring(r, { p -> val now = System.currentTimeMillis(); if (now - from > 400 && now - shown > 150) { shown = now; runOnUiThread { if (busy) { screen.note = getString(R.string.copying, (p * 100).toInt()); screen.invalidate() } } } }, { !cancel })
            } catch (_: Shelf.NoSpace) { failed(getString(R.string.no_space)); return@thread } catch (_: Exception) { null }
            if (f == null) { failed(if (cancel) null else getString(R.string.no_copy)); return@thread }
            runOnUiThread { if (cancel || isFinishing || !front) { busy = false; header() } else start(r, f, again) }
        }
    }

    private fun start(r: Rom, f: File, again: Boolean) { direct = wanted && !intent.getBooleanExtra("list", false); wanted = false; engine.play(r, f, again) }

    @Volatile private var cancel = false
    private var front = false
    private fun failed(why: String?) = runOnUiThread { busy = false; wanted = false; header(); why?.let { Toast.makeText(this, it, Toast.LENGTH_LONG).show() } }

    override fun onPause() { super.onPause(); front = false; cancel = true }
    override fun onBack() { if (busy) cancel = true else super.onBack() }

    override fun onSelect(i: Int) {
        val r = roms.getOrNull(i)
        val state = r?.let(engine::autoState)?.takeIf { it.exists() }
        screen.hints = buildList {
            if (r != null) add(Hint("A", getString(if (state != null) R.string.resume else R.string.play)))
            if (state != null) add(Hint("X", getString(R.string.restart)))
            if (Covers.running) add(Hint("Y", getString(R.string.covers_stop))) else if (roms.any { !it.test }) add(Hint("Y", getString(R.string.covers)))
            add(Hint("START", getString(R.string.settings)))
            add(Hint("B", getString(R.string.close)))
        }
        screen.art = null
        // Una partita in pausa mostra dove si era rimasti, gli altri giochi la loro immagine.
        if (r != null) thread {
            val b = (if (state != null) BitmapFactory.decodeFile(state.path + ".png") else null) ?: engine.cover(r)?.let(::picture)
            runOnUiThread { if (screen.sel == i && roms.getOrNull(i) === r) screen.art = b }
        }
    }

    /** Le immagini messe a mano possono essere enormi: si leggono già ridotte. */
    private fun picture(f: File): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        o.inJustDecodeBounds = false
        o.inSampleSize = maxOf(1, maxOf(o.outWidth, o.outHeight) / 1000)
        return BitmapFactory.decodeFile(f.path, o)
    }

    override fun onPad(code: Int) {
        when (code) {
            KeyEvent.KEYCODE_BUTTON_X -> roms.getOrNull(screen.sel)?.let { play(it, false) }
            KeyEvent.KEYCODE_BUTTON_Y -> if (Covers.running) Covers.stop() else if (roms.any { !it.test }) { engine.covers(sys); header(); onSelect(screen.sel) }
            KeyEvent.KEYCODE_BUTTON_START -> startActivity(Intent(this, MainActivity::class.java))
        }
    }
}
