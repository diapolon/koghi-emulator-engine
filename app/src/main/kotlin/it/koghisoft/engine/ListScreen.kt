package it.koghisoft.engine

import android.annotation.SuppressLint
import android.app.Activity
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.OverScroller
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

class Row(val label: String, val value: String = "", val initial: Char = '#', val run: () -> Unit)
class Hint(val key: String, val text: String)

/** Un elenco a tutto schermo comandato dal gamepad: è l'unica forma delle schermate del motore. */
@SuppressLint("ViewConstructor")
class ListScreen(private val host: ListActivity) : View(host) {
    var title = ""; set(v) { if (field != v) band = false; field = v }
    var note = ""
    var empty = ""
    var tint = 0x5A6472
    var rows: List<Row> = emptyList(); private set
    var hints: List<Hint> = emptyList()
    /** Immagine a destra, per la riga scelta. */
    var art: Bitmap? = null; set(v) { field = v; if (v != null) band = true; invalidate() }
    /** In verticale l'immagine sta sopra l'elenco; lo spazio resta, per non far saltare le righe. */
    private var band = false
    private val tall get() = wide && band && width <= height * 1.2f
    /** Lascia posto all'immagine. */
    var wide = false
    var sel = 0; private set

    private var pos = 0f
    private var last = 0L
    private var snap = true
    private var letter = 0f
    private var u = 1f
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val r = RectF()
    private val light = Typeface.create("sans-serif-light", Typeface.NORMAL)
    private val regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    private val pad get() = 64 * u
    private val top get() = (if (tall) 480 else 150) * u
    private var foot = 76f
    private val bottom get() = height - foot * u
    private val rowH get() = 66 * u
    private val listW get() = if (wide && width > height * 1.2f) (width - 2 * pad) * 0.56f else width - 2 * pad

    fun show(list: List<Row>, at: Int = sel) {
        // Un aggiornamento dello stesso elenco non deve far saltare lo scorrimento.
        if (list.size != rows.size || at != sel) free = false
        rows = list; sel = at.coerceIn(0, max(0, list.size - 1)); snap = true
        invalidate()
    }

    /** Di nuovo in mano alla croce. */
    fun follow() { free = false; fling.forceFinished(true) }

    fun move(to: Int) {
        if (to !in rows.indices || to == sel) return
        sel = to; host.onSelect(to); invalidate()
    }

    fun jump(forward: Boolean) {
        if (rows.isEmpty()) return
        val c = rows[sel].initial
        val to = if (forward) (sel until rows.size).firstOrNull { rows[it].initial != c } ?: (rows.size - 1)
        else {
            var i = (sel downTo 0).firstOrNull { rows[it].initial != c } ?: 0
            while (i > 0 && rows[i - 1].initial == rows[i].initial) i--
            i
        }
        move(to); letter = 1.5f; invalidate()
    }

    private fun style(f: Typeface, size: Float, color: Int) { text.typeface = f; text.textSize = size * u; text.color = color }

    override fun onDraw(c: Canvas) {
        u = min(width / 960f, height / 720f)
        // Senza gamepad si usa il dito: le righe non scendono sotto i 48 dp.
        if (touch) u = max(u, resources.displayMetrics.density * 48 / 66)
        layHints()
        val now = System.nanoTime()
        val dt = if (last == 0L) .016f else min(.05f, (now - last) / 1e9f)
        var busy = false
        val room = bottom - top
        val most = max(0f, rows.size * rowH - room)
        if (free) {
            if (fling.computeScrollOffset()) { pos = fling.currY.toFloat(); busy = true }
            pos = pos.coerceIn(0f, most)
            // La scelta segue lo scorrimento, così a destra resta l'immagine di un gioco che si vede.
            if (rows.isNotEmpty()) {
                val a = ceil(pos / rowH - .3f).toInt(); val b = floor((pos + room) / rowH - .7f).toInt()
                val s = sel.coerceIn(min(a, rows.size - 1), max(a, b).coerceAtMost(rows.size - 1))
                if (s != sel) { sel = s; host.onSelect(s); layHints() }
            }
        }
        val goal = if (free) pos else ((sel + .5f) * rowH - room / 2).coerceIn(0f, most)
        if (snap || abs(goal - pos) < .5f) pos = goal else { pos += (goal - pos) * (1 - exp(-18 * dt)); busy = true }
        snap = false
        if (letter > 0) { letter = max(0f, letter - dt * 2); busy = true }

        c.drawColor(mix(BASE, tint or OPAQUE, .16f))
        style(light, 44f, INK)
        c.drawText(TextUtils.ellipsize(title, text, width - 2 * pad, TextUtils.TruncateAt.END).toString(), pad, 84 * u, text)
        style(regular, 21f, DIM)
        c.drawText(TextUtils.ellipsize(note, text, width - 2 * pad, TextUtils.TruncateAt.MIDDLE).toString(), pad, 118 * u, text)

        if (rows.isEmpty()) {
            style(light, 28f, DIM)
            val l = StaticLayout.Builder.obtain(empty, 0, empty.length, text, (width - 2 * pad).toInt()).setLineSpacing(6 * u, 1f).build()
            c.save(); c.translate(pad, top + 30 * u); l.draw(c); c.restore()
        }
        c.save()
        c.clipRect(0f, top, width.toFloat(), bottom)
        val from = max(0, (pos / rowH).toInt() - 1)
        for (i in from..min(rows.size - 1, from + (room / rowH).toInt() + 3)) {
            val y = top + i * rowH - pos
            val on = i == sel
            if (on) { r.set(pad - 18 * u, y, pad + listW, y + rowH - 6 * u); paint.color = INK; c.drawRoundRect(r, 14 * u, 14 * u, paint) }
            val base = y + rowH / 2 + 5 * u
            var w = listW - 24 * u
            if (rows[i].value.isNotEmpty()) {
                style(regular, 20f, if (on) 0xFF4A4E58.toInt() else DIM)
                val v = TextUtils.ellipsize(rows[i].value, text, w * .55f, TextUtils.TruncateAt.MIDDLE).toString()
                val vw = text.measureText(v)
                c.drawText(v, pad + listW - 20 * u - vw, base, text)
                w -= vw + 24 * u
            }
            style(if (on) medium else regular, 25f, if (on) PANEL else INK)
            c.drawText(TextUtils.ellipsize(rows[i].label, text, w, TextUtils.TruncateAt.END).toString(), pad, base, text)
        }
        c.restore()

        val a = art
        if (a != null && listW < width - 2 * pad - 1) {
            val x = pad + listW + 40 * u; val mw = width - pad - x; val mh = room * .8f
            val k = min(mw / a.width, mh / a.height)
            r.set(x + (mw - a.width * k) / 2, top + (room - a.height * k) / 2, x + (mw + a.width * k) / 2, top + (room + a.height * k) / 2)
            paint.color = Color.BLACK
            c.drawBitmap(a, null, r, paint)
        }
        if (a != null && tall) {
            val k = min((width - 2 * pad) / a.width, 310 * u / a.height)
            r.set((width - a.width * k) / 2, 145 * u + (310 * u - a.height * k) / 2, (width + a.width * k) / 2, 145 * u + (310 * u + a.height * k) / 2)
            paint.color = Color.BLACK
            c.drawBitmap(a, null, r, paint)
        }
        if (letter > 0 && rows.isNotEmpty()) {
            val s = 170 * u; val k = min(1f, letter)
            r.set(width / 2f - s / 2, height / 2f - s / 2, width / 2f + s / 2, height / 2f + s / 2)
            paint.color = PANEL; paint.alpha = (k * 235).toInt(); c.drawRoundRect(r, 34 * u, 34 * u, paint)
            style(light, 108f, INK); text.alpha = (k * 255).toInt(); text.textAlign = Paint.Align.CENTER
            c.drawText(rows[sel].initial.toString(), width / 2f, height / 2f - (text.ascent() + text.descent()) / 2, text)
            text.textAlign = Paint.Align.LEFT
        }
        for ((h, box) in chips) {
            var x = box.left; val y = box.centerY() + 7 * u
            paint.color = Color.WHITE; paint.alpha = 34
            if (touch) {
                c.drawRoundRect(box, 14 * u, 14 * u, paint)
                style(regular, 20f, INK); c.drawText(h.text, x + 18 * u, y, text)
                continue
            }
            style(medium, 19f, INK)
            val kw = text.measureText(h.key); val w = max(30 * u, kw + 20 * u)
            r.set(x, y - 22 * u, x + w, y + 8 * u)
            c.drawRoundRect(r, 15 * u, 15 * u, paint)
            c.drawText(h.key, x + (w - kw) / 2, y, text)
            x += w + 10 * u
            style(regular, 20f, DIM); c.drawText(h.text, x, y, text)
        }
        if (busy) { last = now; postInvalidateOnAnimation() } else last = 0L
    }

    /** Nessun gamepad collegato: misure per le dita e voci in basso come pulsanti. */
    var touch = false; set(v) { if (field != v) { field = v; snap = true; invalidate() } }
    private var chips: List<Pair<Hint, RectF>> = emptyList()

    /** Dove stanno le voci in basso; con il dito vanno a capo se non ci stanno. */
    private fun layHints() {
        val out = ArrayList<Pair<Hint, RectF>>()
        var x = pad; var line = 0
        val high = if (touch) 54 * u else 60 * u
        for (h in hints) {
            style(regular, 20f, DIM)
            var w = text.measureText(h.text)
            if (touch) w += 36 * u else { style(medium, 19f, INK); w += max(30 * u, text.measureText(h.key) + 20 * u) + 10 * u }
            if (touch && x > pad && x + w > width - pad) { x = pad; line++ }
            out += h to RectF(x, line * (high + 10 * u), x + w, line * (high + 10 * u) + high)
            x += w + (if (touch) 12 else 32) * u
        }
        val all = line * (high + 10 * u) + high
        val y = height - all - if (touch) 14 * u else 7 * u
        out.forEach { it.second.offset(0f, y) }
        foot = if (touch) (all / u + 26) else 76f
        chips = out
    }

    /** Lo scorrimento lo guida il dito; torna alla scelta appena si usa la croce. */
    private var free = false
    private val fling = OverScroller(host)
    private val gestures = GestureDetector(host, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean { fling.forceFinished(true); return true }
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            if (e.y > bottom) {
                chips.firstOrNull { (_, b) -> e.x >= b.left - 6 * u && e.x <= b.right + 6 * u && e.y >= b.top - 5 * u && e.y <= b.bottom + 5 * u }?.let { host.onHint(it.first.key) }
                return true
            }
            val i = ((e.y - top + pos) / rowH).toInt()
            if (e.y >= top && i in rows.indices) { free = true; move(i); rows[i].run() }
            return true
        }
        override fun onScroll(a: MotionEvent?, b: MotionEvent, dx: Float, dy: Float): Boolean {
            if (a != null && a.y > bottom) return true
            free = true; pos += dy; invalidate()
            return true
        }
        override fun onFling(a: MotionEvent?, b: MotionEvent, vx: Float, vy: Float): Boolean {
            if (!free) return true
            fling.fling(0, pos.toInt(), 0, -vy.toInt(), 0, 0, 0, max(0f, rows.size * rowH - (bottom - top)).toInt())
            invalidate()
            return true
        }
        /** Sceglie senza aprire: serve per "Da capo" e per vedere l'immagine. */
        override fun onLongPress(e: MotionEvent) {
            val i = ((e.y - top + pos) / rowH).toInt()
            if (e.y < top || e.y > bottom || i !in rows.indices) return
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            free = true; move(i)
        }
    })

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val r = gestures.onTouchEvent(e) || super.onTouchEvent(e)
        // Alla fine del tocco, così le misure non cambiano sotto il dito.
        if (e.actionMasked == MotionEvent.ACTION_UP) host.touched()
        return r
    }

    companion object {
        private const val OPAQUE = 0xFF shl 24
        private const val BASE = 0xFF0C0D10.toInt()
        private const val PANEL = 0xFF181A20.toInt()
        private const val INK = 0xFFF1F2F5.toInt()
        private const val DIM = 0xFFA3A8B4.toInt()
        private fun mix(a: Int, b: Int, t: Float) = Color.rgb((Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
            (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(), (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt())
    }
}

abstract class ListActivity : Activity() {
    protected lateinit var engine: Engine
    protected lateinit var screen: ListScreen

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        engine = Engine(this)
        kotlin.concurrent.thread { engine.warm() }
        screen = ListScreen(this)
        // Da Android 15 le app disegnano anche sotto la fotocamera: le scritte se ne tengono fuori.
        setContentView(android.widget.FrameLayout(this).apply {
            setBackgroundColor(0xFF0C0D10.toInt()); addView(screen)
            if (Build.VERSION.SDK_INT >= 28) setOnApplyWindowInsetsListener { v, i -> i.displayCutout.let { c -> v.setPadding(c?.safeInsetLeft ?: 0, c?.safeInsetTop ?: 0, c?.safeInsetRight ?: 0, c?.safeInsetBottom ?: 0) }; i }
        })
    }

    /** Lo scaricamento delle immagini è andato avanti; [ended] = si è appena fermato. */
    open fun onCovers(ended: Boolean) = Unit
    private val covers = { runOnUiThread { keepOn(); onCovers(!Covers.running) } }
    private fun keepOn() {
        if (Covers.running) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onResume() { super.onResume(); screen.touch = engine.touch; Covers.onChange = covers; keepOn() }
    override fun onPause() { if (Covers.onChange === covers) Covers.onChange = null; super.onPause() }

    open fun onSelect(i: Int) = Unit
    /** Tasti che non riguardano l'elenco: X, Y, Start. */
    open fun onPad(code: Int) = Unit
    open fun onBack() = finish()

    fun touched() { engine.padUsed = false; screen.touch = engine.touch }

    /** Una voce in basso toccata col dito. I nomi dei tasti qui sono quelli Xbox. */
    fun onHint(key: String) {
        when (key) {
            "A" -> screen.rows.getOrNull(screen.sel)?.run?.invoke()
            "B" -> onBack()
            "X" -> onPad(KeyEvent.KEYCODE_BUTTON_X)
            "Y" -> onPad(KeyEvent.KEYCODE_BUTTON_Y)
            "START" -> onPad(KeyEvent.KEYCODE_BUTTON_START)
        }
    }

    override fun onConfigurationChanged(c: Configuration) { super.onConfigurationChanged(c); screen.touch = engine.touch }

    @Deprecated("Gesto Indietro")
    override fun onBackPressed() = onBack()

    private var lastRepeat = 0L
    private var trigger = 0L

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (KeyEvent.isGamepadButton(e.keyCode)) { engine.padUsed = true; screen.touch = engine.touch }
        val n = engine.nintendo
        val k = when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> OK
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> BACK
            KeyEvent.KEYCODE_BUTTON_A -> if (n) BACK else OK
            KeyEvent.KEYCODE_BUTTON_B -> if (n) OK else BACK
            KeyEvent.KEYCODE_BUTTON_X -> if (n) KeyEvent.KEYCODE_BUTTON_Y else KeyEvent.KEYCODE_BUTTON_X
            KeyEvent.KEYCODE_BUTTON_Y -> if (n) KeyEvent.KEYCODE_BUTTON_X else KeyEvent.KEYCODE_BUTTON_Y
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BUTTON_START,
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2 -> e.keyCode
            else -> return super.dispatchKeyEvent(e)
        }
        if (e.action != KeyEvent.ACTION_DOWN) return true
        val now = SystemClock.uptimeMillis()
        val scroll = k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN
        if (e.repeatCount > 0 && (!scroll || now - lastRepeat < 60)) return true
        lastRepeat = now
        screen.follow()
        when (k) {
            KeyEvent.KEYCODE_DPAD_UP -> screen.move(screen.sel - 1)
            KeyEvent.KEYCODE_DPAD_DOWN -> screen.move(screen.sel + 1)
            KeyEvent.KEYCODE_BUTTON_L1 -> screen.move(max(0, screen.sel - 8))
            KeyEvent.KEYCODE_BUTTON_R1 -> screen.move(min(screen.rows.size - 1, screen.sel + 8))
            KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2 -> jump(k == KeyEvent.KEYCODE_BUTTON_R2, now)
            OK -> screen.rows.getOrNull(screen.sel)?.run?.invoke()
            BACK -> onBack()
            else -> onPad(k)
        }
        return true
    }

    /** Alcune console mandano il grilletto sia come tasto sia come asse: vale una volta sola. */
    private fun jump(forward: Boolean, now: Long) { if (now - trigger > 120) { trigger = now; screen.jump(forward) } }

    private var lHeld = false
    private var rHeld = false

    override fun dispatchGenericMotionEvent(e: MotionEvent): Boolean {
        if (e.isFromSource(InputDevice.SOURCE_JOYSTICK)) {
            val l = max(e.getAxisValue(MotionEvent.AXIS_LTRIGGER), e.getAxisValue(MotionEvent.AXIS_BRAKE))
            val r = max(e.getAxisValue(MotionEvent.AXIS_RTRIGGER), e.getAxisValue(MotionEvent.AXIS_GAS))
            val now = SystemClock.uptimeMillis()
            if (l > .5f && !lHeld) { lHeld = true; jump(false, now) } else if (l < .3f) lHeld = false
            if (r > .5f && !rHeld) { rHeld = true; jump(true, now) } else if (r < .3f) rHeld = false
        }
        return super.dispatchGenericMotionEvent(e)
    }

    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(focus: Boolean) {
        super.onWindowFocusChanged(focus)
        if (!focus) return
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.run {
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        } else window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    private companion object { const val OK = -1; const val BACK = -2 }
}
