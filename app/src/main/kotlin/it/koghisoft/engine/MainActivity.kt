package it.koghisoft.engine

import android.app.AlertDialog
import android.content.Intent
import android.os.Build
import android.provider.DocumentsContract
import android.view.KeyEvent
import android.widget.Toast
import java.io.File
import kotlin.concurrent.thread

/** Impostazioni del motore: cartelle dei giochi e dei salvataggi, emulatori da mostrare. */
class MainActivity : ListActivity() {
    private enum class Page { MAIN, SYSTEMS, FOLDER, VAULT, CHECK, LICENCES }
    private var page = Page.MAIN
    private var at = 0
    private var copies = -1L   // spazio dei giochi copiati, -1 = non ancora contato
    /** Com'è finito lo scaricamento delle immagini. */
    private var result = ""

    override fun onResume() {
        super.onResume()
        val s = checking
        if (s != null) {
            results[s] = engine.checked(s)
            val next = engine.checks.getOrNull(engine.checks.indexOf(s) + 1)
            checking = null
            // Con Indietro durante la prova ci si ferma qui; se invece un emulatore cade si passa al prossimo.
            if (engine.stopped(s)) results.remove(s) else if (all && next != null) check(next)
        }
        show()
    }

    /** Emulatore in prova e risultati raccolti. */
    private var checking: Sys? = null
    private var all = false
    private var ready = false   // dati pronti ed elenco delle prove gia' fatto
    private val results = LinkedHashMap<Sys, Check?>()

    private fun check(s: Sys) { checking = s; screen.postDelayed({ if (!engine.check(s)) checking = null }, 300) }

    /** Larghezza dello schermo in dp: su un telefono in verticale il risultato va accorciato. */
    private fun width() = resources.configuration.screenWidthDp

    /** Con il risparmio energetico o la console calda Android rallenta tutto, e le prove danno la colpa agli emulatori. */
    private fun checkNote(): String {
        val p = getSystemService(android.os.PowerManager::class.java)
        return getString(if (p.isPowerSaveMode) R.string.check_saver else if (Build.VERSION.SDK_INT >= 29 && p.currentThermalStatus >= android.os.PowerManager.THERMAL_STATUS_MODERATE) R.string.check_hot else R.string.check_note)
    }

    private fun checks(sel: Int) {
        screen.title = getString(R.string.check)
        // Di un emulatore che non va, o provato da solo, si scrive dove finisce il tempo: basta una foto per capire.
        screen.note = results.entries.lastOrNull { (it.value?.ok == false || !all) && it.value?.why?.isNotEmpty() == true }?.let { "${it.key.title}: ${it.value!!.why}" } ?: checkNote()
        screen.show(listOf(Row(getString(R.string.check_start)) { if (checking == null) { all = true; results.clear(); check(engine.checks.first()); show() } }) + engine.checks.map { s ->
            Row(s.title, when {
                checking == s -> "…"
                s !in results -> ""
                else -> results[s]?.let { r ->
                    val verdict = getString(when {
                        r.colors < 2 -> R.string.check_blank
                        r.slow -> R.string.check_slow
                        r.quick -> R.string.check_fast
                        r.peak <= 300 -> R.string.check_mute
                        r.gaps > 0 -> R.string.check_gaps
                        else -> R.string.check_ok
                    })
                    val cpu = if (r.mhz > 0) "   ${r.mhz} MHz" + (if (r.fast < 90) " (${r.fast}%)" else "") else if (r.fast < 90) "   (${r.fast}%)" else ""
                    (if (width() < 700) "%s  %.0f fps  %.0f%%".format(verdict, r.fps, r.load) else getString(R.string.check_line, verdict, r.fps, r.target, r.load) + cpu)
                } ?: getString(R.string.check_failed)
            }) { if (checking == null) { all = false; results.remove(s); check(s); show() } }
        }, sel)
    }

    override fun onCovers(ended: Boolean) {
        result = if (ended) engine.coversText() else ""
        if (ended) engine.shelf.pushLater()
        if (page == Page.MAIN) show()
    }

    private fun open(p: Page) { at = screen.sel; page = p; show(0) }

    override fun onBack() {
        when {
            page == Page.MAIN -> finish()
            else -> { page = Page.MAIN; show(at) }
        }
    }

    private fun show(sel: Int = screen.sel) {
        screen.hints = listOf(Hint("A", getString(R.string.choose)), Hint("B", getString(if (page == Page.MAIN) R.string.close else R.string.back)))
        when (page) {
            Page.MAIN -> main(sel)
            Page.SYSTEMS -> systems(sel)
            Page.FOLDER -> folder(sel)
            Page.VAULT -> vault(sel)
            Page.CHECK -> if (ready) checks(sel) else {
                screen.title = getString(R.string.check); screen.note = getString(R.string.check_note); screen.empty = getString(R.string.searching); screen.show(emptyList())
                thread { engine.checks; runOnUiThread { ready = true; if (page == Page.CHECK) show() } }
            }
            Page.LICENCES -> {
                screen.title = getString(R.string.licences); screen.note = getString(R.string.licences_note)
                screen.empty = ""
                screen.show(emptyList())
                thread {
                    val l = runCatching { engine.licence("elenco.tsv").readLines() }.getOrDefault(emptyList()).map { it.split('\t') }.filter { it.size == 4 }
                    runOnUiThread { if (page == Page.LICENCES) screen.show(l.map { (n, k, f, u) -> Row(n, k) {
                        startActivity(Intent(this, TextActivity::class.java).putExtra(TextActivity.FILE, f).putExtra(TextActivity.LINK, "$n\n$k\n$u"))
                    } }, sel) }
                }
            }
        }
    }

    private fun main(sel: Int) {
        screen.title = getString(R.string.app_name)
        val shelf = engine.shelf; val trees = shelf.games; val v = shelf.vault
        screen.note = getString(if (v == null && trees.isEmpty()) R.string.no_folder else if (trees.isEmpty() && !shelf.hasRoms) R.string.no_roms else if (shelf.broken) R.string.vault_broken else R.string.folder_ok)
        if (copies < 0) thread { val n = shelf.copied(); runOnUiThread { copies = n; if (page == Page.MAIN) show() } }
        screen.show(buildList {
            if (v == null && trees.isEmpty()) add(Row(getString(R.string.vault_pick)) { pick(VAULT) })
            else if (trees.isEmpty() && !shelf.hasRoms) add(Row(getString(R.string.pick_games)) { pick(GAMES) })
            add(Row(getString(R.string.systems)) { open(Page.SYSTEMS) })
            add(Row(getString(R.string.check)) { open(Page.CHECK) })
            add(Row(getString(R.string.vault), v?.let(shelf::label) ?: getString(R.string.only_own)) { open(Page.VAULT) })
            add(Row(getString(R.string.folder), if (trees.isEmpty()) getString(R.string.none) else trees.joinToString("  ") { shelf.label(it) }) { open(Page.FOLDER) })
            if (copies >= 1_000_000) add(Row(getString(R.string.copies), getString(R.string.copies_size, copies / 1e6)) {
                thread { shelf.clearCopies(); runOnUiThread { copies = -1; show(); say(getString(R.string.copies_gone)) } }
            })
            add(Row(getString(if (Covers.running) R.string.covers_stop else R.string.covers), if (Covers.running) engine.coversText() else result.ifEmpty { getString(R.string.covers_all) }) {
                if (Covers.running) Covers.stop() else { engine.covers(null); show() }
            })
            add(Row(getString(R.string.buttons), if (engine.nintendo) "Nintendo" else "Xbox") { engine.nintendo = !engine.nintendo; show() })
            add(Row(getString(R.string.in_game), getString(if (engine.swap) R.string.swapped else R.string.normal)) { engine.swap = !engine.swap; show() })
            add(Row(getString(R.string.tests), getString(if (engine.tests) R.string.tests_on else R.string.tests_off)) { engine.tests = !engine.tests; show() })
            add(Row(getString(R.string.measure), getString(if (engine.measure) R.string.always else R.string.only_tests)) { engine.measure = !engine.measure; show() })
            add(Row(getString(R.string.licences)) { open(Page.LICENCES) })
        }, sel)
    }

    private fun systems(sel: Int) {
        screen.title = getString(R.string.systems); screen.note = getString(R.string.systems_note)
        fun rows(count: Map<Sys, Int>) = listOf(Row(getString(R.string.with_games)) {
            if (count.values.any { it > 0 }) { for (s in Sys.entries) engine.show(s, count[s]!! > 0); show() }
            else if (count.isNotEmpty()) say(getString(R.string.no_games_any))
        }) + Sys.entries.map { s ->
            val n = count[s]?.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.games, it, it) + "   " } ?: ""
            Row(s.title, n + getString(if (engine.shown(s)) R.string.shown else R.string.hidden)) { engine.show(s, !engine.shown(s)); show() }
        }
        screen.show(rows(emptyMap()), sel)
        thread {
            val n = Sys.entries.associateWith { engine.roms(it).size }
            runOnUiThread { if (page == Page.SYSTEMS) screen.show(rows(n)) }
        }
    }

    private fun folder(sel: Int) {
        screen.title = getString(R.string.folder); screen.note = getString(R.string.folder_note)
        screen.hints = listOf(Hint("A", getString(R.string.choose)), Hint("B", getString(R.string.back)))
        val shelf = engine.shelf
        screen.show(buildList {
            add(Row(getString(R.string.folder_add)) { pick(GAMES) })
            for (t in shelf.games) add(Row(shelf.label(t), getString(R.string.remove)) { shelf.removeGames(t); show() })
            // Quella dell'app c'è sempre: chi non vuole scegliere niente mette i giochi lì.
            add(Row(getString(R.string.own_folder), short(shelf.home) + "/Roms") { engine.createFolders(); say(getString(R.string.created, short(shelf.home))) })
        }, sel)
    }

    private fun short(f: File) = f.path.removePrefix("/storage/emulated/0/")

    /** La cartella principale: giochi, BIOS e copia dei salvataggi, che stanno nella cartella dell'app, che Android cancella quando la si disinstalla. */
    private fun vault(sel: Int) {
        val shelf = engine.shelf; val v = shelf.vault
        screen.title = getString(R.string.vault); screen.note = getString(R.string.vault_note)
        screen.show(buildList {
            add(Row(getString(if (v == null) R.string.vault_pick else R.string.vault_change), v?.let(shelf::label) ?: "") { pick(VAULT) })
            if (v != null) {
                add(Row(getString(R.string.vault_prepare)) { prepare() })
                add(Row(getString(R.string.vault_now)) { sync(false) })
                add(Row(getString(R.string.vault_back)) { sync(true) })
                add(Row(getString(R.string.vault_off)) { shelf.chooseVault(null); show() })
            }
            add(Row(getString(R.string.own_folder), short(shelf.home)) { engine.createFolders(); say(getString(R.string.created, short(shelf.home))) })
        }, sel)
    }

    private fun sync(back: Boolean) {
        val shelf = engine.shelf
        say(getString(R.string.vault_busy))
        thread {
            val n = if (back) shelf.pull(true) else 0
            shelf.vaultHasRoms()
            shelf.push()
            runOnUiThread { say(if (shelf.broken) getString(R.string.vault_broken) else if (back) (if (shelf.missed > 0) getString(R.string.vault_part, n, shelf.missed) else getString(R.string.vault_got, n)) else getString(R.string.vault_done)); show() }
        }
    }

    private fun pick(what: Int) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
            if (what == VAULT) Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)
        // Si parte da dove i giochi e i salvataggi stanno di solito.
        i.putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri(Shelf.FILES, if (what == VAULT) "primary:Koghi" else "primary:Roms"))
        try { startActivityForResult(i, what) } catch (_: Exception) { say(getString(R.string.no_picker, short(engine.shelf.home))) }
    }

    @Deprecated("Scelta della cartella")
    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        val tree = data?.data
        if (result != RESULT_OK || tree == null) return
        val shelf = engine.shelf
        fun ask(text: Int, yes: () -> Unit) {
            val d = AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setMessage(getString(text, shelf.label(tree)))
                .setPositiveButton(R.string.yes) { _, _ -> yes() }.setNegativeButton(R.string.no, null).create()
            val ok = if (engine.nintendo) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
            val no = if (engine.nintendo) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B
            d.setOnKeyListener { _, code, e ->
                if (code != ok && code != no) return@setOnKeyListener false
                if (e.action == KeyEvent.ACTION_UP) { if (code == no) d.dismiss() else (d.currentFocus ?: d.getButton(AlertDialog.BUTTON_POSITIVE)).performClick() }
                true
            }
            d.show()
            // Arrivando dal dito Android non evidenzia niente, e il primo tasto finirebbe su No.
            d.getButton(AlertDialog.BUTTON_POSITIVE).run { isFocusableInTouchMode = true; requestFocus() }
        }
        fun keep(what: () -> Unit) = try { what(); true } catch (_: SecurityException) { say(getString(R.string.no_picker, short(shelf.home))); false }
        thread {
            val kind = shelf.look(tree)
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                when {
                    // Solo le cartelle dei sistemi: è una raccolta di giochi, anche se scelta come cartella principale.
                    kind == Shelf.Kind.GAMES || code == GAMES && kind == Shelf.Kind.READY -> if (keep { shelf.addGames(tree) }) { say(getString(R.string.folder_added)); show() }
                    kind == Shelf.Kind.READY -> if (keep { shelf.chooseVault(tree) }) sync(true)
                    code == GAMES -> say(getString(R.string.folder_odd))
                    else -> ask(R.string.vault_ask) { if (keep { shelf.chooseVault(tree) }) prepare() }
                }
            }
        }
    }

    private fun prepare() {
        val shelf = engine.shelf
        say(getString(R.string.preparing))
        show()
        thread {
            val ok = shelf.prepare()
            if (ok) { shelf.pull(true); shelf.push() }
            runOnUiThread { say(if (ok) getString(R.string.prepared, shelf.vault?.let(shelf::label) ?: "") else getString(R.string.vault_broken)); show() }
        }
    }

    private fun say(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private companion object { const val GAMES = 1; const val VAULT = 2 }
}
