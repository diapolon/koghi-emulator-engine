package it.koghisoft.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Comandi a schermo per chi non ha un gamepad. I tasti arrivano al motore come quelli di una tastiera. */
@SuppressLint("ViewConstructor")
class TouchPad(ctx: Context, private val sys: String, private val key: Key, private val mouse: Mouse?, private val inMenu: Check, visible: Boolean) : View(ctx) {
    fun interface Key { fun set(code: Int, down: Boolean) }
    /** Il dito usato come mouse: spostamento in punti del gioco. */
    fun interface Mouse { fun move(x: Float, y: Float) }
    fun interface Check { fun ask(): Boolean }

    private class Button(val code: Int, val label: String, val x: Float, val y: Float, val r: Float, val wide: Boolean = false) {
        fun hit(px: Float, py: Float): Float = if (wide) max(abs(px - x) / 1.7f, abs(py - y)) / r else hypot(px - x, py - y) / r
    }

    private var u = 1f
    private var dx = 0f
    private var dy = 0f
    private var dr = 0f
    private var game: List<Button> = emptyList()
    private var menu: List<Button> = emptyList()
    private var menuOn = false
    private val held = HashSet<Int>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    private val box = RectF()

    // I nomi sui tasti cambiano quando si apre il menu del gioco.
    private val watch = object : Runnable {
        override fun run() {
            val m = inMenu.ask()
            if (m != menuOn) { menuOn = m; release(); invalidate() }
            postDelayed(this, 100)
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); post(watch) }
    override fun onDetachedFromWindow() { removeCallbacks(watch); super.onDetachedFromWindow() }

    var shown = visible
        set(v) { if (field == v) return; field = v; if (!v) release(); invalidate() }

    // ------------------------------------------------------------ disposizione

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = place()
    override fun onApplyWindowInsets(i: android.view.WindowInsets): android.view.WindowInsets { post { place(); invalidate() }; return super.onApplyWindowInsets(i) }

    private fun place() {
        if (width == 0) return
        // In verticale il gioco sta in mezzo e i comandi tutti sotto, a portata di pollice.
        val tall = height > width
        u = if (tall) min(width / 360f, height / 760f) else min(height / 360f, width / 640f)
        var l = 12 * u; var r = 12 * u
        if (Build.VERSION.SDK_INT >= 28) rootWindowInsets?.displayCutout?.let { l = max(l, it.safeInsetLeft.toFloat()); r = max(r, it.safeInsetRight.toFloat()) }
        val w = width.toFloat(); val h = height.toFloat()
        dr = 72 * u; dx = l + 80 * u; dy = h - (if (tall) 136 else 96) * u
        val cx = w - r - 80 * u; val cy = dy
        fun b(code: Int, label: String, x: Float, y: Float, radius: Float = 28f) = Button(code, label, cx + x * u, cy + y * u, radius * u)
        fun wide(code: Int, label: String, x: Float, y: Float) = Button(code, label, x, y, 17 * u, true)
        fun top(code: Int, label: String, left: Boolean, second: Boolean = false) =
            wide(code, label, if (left) l + (if (second) 114 else 42) * u else w - r - (if (second) 114 else 42) * u, if (tall) h - 244 * u else 30 * u)
        val (nameA, nameB) = when (sys) {
            "sms", "gg", "sg1000", "a7800" -> "2" to "1"
            "pce", "pcecd" -> "I" to "II"
            "ngp" -> "B" to "A"
            "intv" -> "L" to "R"          // pulsanti laterali della console
            "coleco" -> "R" to "L"
            else -> "A" to "B"
        }
        val a = b(A, nameA, 34f, -18f, 34f)
        val bb = b(B, nameB, -40f, 18f, 34f)
        val start = wide(START, when (sys) { "pce", "pcecd" -> "RUN"; "a2600" -> "RESET"; "a7800", "lynx", "sg1000", "intv" -> "PAUSE"; "ngp" -> "OPTION"; "coleco" -> "\u2217"; "c64" -> "F1"; "zx" -> "ENTER"; "msx" -> "SPACE"; "amiga" -> "F1"; "dos" -> "ENTER"; "scummvm" -> "MENU 2"; else -> "START" }, cx, if (tall) h - 32 * u else 88 * u)
        val select = wide(SELECT, when (sys) { "coleco" -> "#"; "ws", "wsc" -> "ROTATE"; "c64", "zx", "msx", "amiga", "dos", "scummvm" -> context.getString(it.koghisoft.engine.R.string.keyboard); else -> "SELECT" }, dx, if (tall) h - 32 * u else 88 * u)
        // Gli stessi abbinamenti dei core: nome del tasto della console, posizione del suo gamepad.
        game = when (sys) {
            "snes" -> listOf(b(A, "A", 47f, 0f), b(B, "B", 0f, 47f), b(X, "X", 0f, -47f), b(Y, "Y", -47f, 0f), top(L, "L", true), top(R, "R", false), select, start)
            "ps" -> listOf(b(A, "○", 47f, 0f), b(B, "✕", 0f, 47f), b(X, "△", 0f, -47f), b(Y, "□", -47f, 0f),
                top(L, "L1", true), top(R, "R1", false), top(L2, "L2", true, true), top(R2, "R2", false, true), select, start)
            "md", "segacd" -> listOf(b(Y, "A", -54f, 36f, 25f), b(B, "B", 0f, 24f, 25f), b(A, "C", 54f, 12f, 25f),
                b(L, "X", -54f, -24f, 21f), b(X, "Y", 0f, -36f, 21f), b(R, "Z", 54f, -48f, 21f), start)
            "fbneo", "mame" -> listOf(b(A, "A", 47f, 0f), b(B, "B", 0f, 47f), b(X, "X", 0f, -47f), b(Y, "Y", -47f, 0f), top(L, "L", true), top(R, "R", false),
                wide(SELECT, "COIN", dx, if (tall) h - 32 * u else 88 * u), start)
            "gba" -> listOf(a, bb, top(L, "L", true), top(R, "R", false), select, start)
            "sms", "gg", "sg1000", "ngp" -> listOf(a, bb, start)
            // Computer: al posto di Select la tastiera (vedi keyboard.h per i tasti scritti dai pulsanti).
            "c64" -> listOf(b(B, "FIRE", -24f, 14f, 36f), b(X, "SPACE", 44f, -22f, 28f), top(L2, "STOP", true), top(R2, "RETURN", false), top(R, "PORT", false, true), select, start)
            "zx" -> listOf(b(A, "FIRE", 30f, 14f, 36f), b(B, "\u25B2", -44f, 14f, 28f), top(R, "SPACE", false), select, start)
            "msx" -> listOf(a, bb, top(L, "F1", true), top(R, "RETURN", false), select, start)
            "amiga" -> listOf(b(B, "FIRE", -24f, 14f, 36f), b(A, "2", 44f, -22f, 28f), top(L2, "MOUSE 1", true), top(R2, "MOUSE 2", false), top(X, "SPACE", false, true), select, start)
            "dos" -> listOf(b(B, "CTRL", 0f, 47f), b(A, "ALT", 47f, 0f), b(X, "SPACE", 0f, -47f), b(Y, "SHIFT", -47f, 0f),
                top(ESC, "ESC", true), top(L2, "MOUSE 1", true, true), top(R2, "MOUSE 2", false), select, start)
            "scummvm" -> listOf(b(B, "MOUSE 1", -24f, 14f, 36f), b(A, "MOUSE 2", 44f, -22f, 28f), top(Y, "ESC", true), top(X, "F5", false), top(R, "SPACE", false, true), select, start)
            "a2600" -> listOf(b(B, "FIRE", 0f, 0f, 40f), select, start)
            "lynx" -> listOf(a, bb, top(L, "OPT 1", true), top(R, "OPT 2", false), start)
            "pokemini" -> listOf(a, bb, top(L, "SHAKE", true), top(R, "C", false))
            "intv" -> listOf(a, bb, b(Y, "TOP", -34f, -48f, 26f), top(L, "KEYPAD", true), start)
            // Le quattro direzioni Y: servono ai giochi che si tengono in verticale.
            "ws", "wsc" -> listOf(a, bb, top(L, "Y \u25C0", true), top(L2, "Y \u25BC", true, true), top(R2, "Y \u25B2", false, true), top(R, "Y \u25B6", false), select, start)
            // Tastierino: i primi sei numeri, piu' asterisco e cancelletto.
            "coleco" -> listOf(a, bb, b(Y, "1", -34f, -54f, 21f), b(X, "2", 14f, -72f, 21f), top(L, "3", true), top(L2, "5", true, true), top(R2, "6", false, true), top(R, "4", false), select, start)
            // Seconda croce, sopra i pulsanti.
            "vb" -> listOf(b(A, "A", 47f, 30f, 28f), b(B, "B", -20f, 44f, 28f), b(L2, "\u25B2", 0f, -92f, 20f), b(X, "\u25BC", 0f, -28f, 20f), b(R2, "\u25C0", -36f, -60f, 20f), b(Y, "\u25B6", 36f, -60f, 20f),
                top(L, "L", true), top(R, "R", false), select, start)
            else -> listOf(a, bb, select, start)
        } + wide(MENU, "MENU", w / 2, if (tall) h - 32 * u else 20 * u)
        menu = listOf(b(A, "A", 34f, -18f, 34f), b(B, "B", -40f, 18f, 34f))
        if (Build.VERSION.SDK_INT >= 29) systemGestureExclusionRects =
            listOf(Rect(0, (dy - dr).toInt(), (dx + dr).toInt(), height), Rect((cx - 80 * u).toInt(), (cy - 80 * u).toInt(), width, height))
    }

    // ------------------------------------------------------------ dita

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        // Con un gamepad i comandi sono nascosti: il primo tocco li fa solo comparire.
        if (!shown) { if (e.actionMasked == MotionEvent.ACTION_UP) shown = true; return true }
        if (mouse != null) finger(e)
        val now = HashSet<Int>()
        if (e.actionMasked != MotionEvent.ACTION_UP && e.actionMasked != MotionEvent.ACTION_CANCEL) for (i in 0 until e.pointerCount) {
            if (e.actionMasked == MotionEvent.ACTION_POINTER_UP && i == e.actionIndex) continue
            if (free.containsKey(e.getPointerId(i))) continue
            val x = e.getX(i); val y = e.getY(i)
            val d = hypot(x - dx, y - dy)
            if (d < dr * 1.45f) { if (d > dr * .22f) now += directions(x, y); continue }
            // Il tasto più vicino, con un po' di margine: il dito può scivolare da uno all'altro.
            (if (menuOn) menu else game).minByOrNull { it.hit(x, y) }?.takeIf { it.hit(x, y) < 1.4f }?.let { now += it.code }
        }
        for (k in held - now) key.set(k, false)
        val fresh = now - held
        for (k in fresh) key.set(k, true)
        if (fresh.isNotEmpty()) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        if (fresh.isNotEmpty() || held.size != now.size) { held.clear(); held += now; invalidate() }
        return true
    }

    // ------------------------------------------------------------ mouse

    // Le dita posate lontano dai comandi muovono il mouse, come su un touchpad: un tocco e' il pulsante sinistro, due dita
    // il destro, due tocchi di cui il secondo tenuto trascinano.
    private class Free(var x: Float, var y: Float, val at: Long) { var far = 0f }
    private val free = HashMap<Int, Free>()
    private var lastTap = 0L
    private var two = false
    private var dragging = false

    private fun onControl(x: Float, y: Float) = hypot(x - dx, y - dy) < dr * 1.45f || (if (menuOn) menu else game).any { it.hit(x, y) < 1.3f }

    private fun click(code: Int) { key.set(code, true); postDelayed({ key.set(code, false) }, 60) }

    private fun finger(e: MotionEvent) {
        val i = e.actionIndex; val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> if (!menuOn && !onControl(e.getX(i), e.getY(i))) {
                if (free.isEmpty()) {
                    two = false
                    if (e.eventTime - lastTap < 280) { dragging = true; key.set(MOUSE_L, true) }
                } else two = true
                free[id] = Free(e.getX(i), e.getY(i), e.eventTime)
            }
            MotionEvent.ACTION_MOVE -> for (p in 0 until e.pointerCount) free[e.getPointerId(p)]?.let { f ->
                val mx = e.getX(p) - f.x; val my = e.getY(p) - f.y
                f.x = e.getX(p); f.y = e.getY(p); f.far += hypot(mx, my)
                if (!two) mouse?.move(mx / u * .9f, my / u * .9f)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> free.remove(id)?.let { f ->
                val tap = e.eventTime - f.at < 260 && f.far < 9 * u
                lastTap = 0
                if (dragging) { if (free.isEmpty()) { dragging = false; key.set(MOUSE_L, false) } }
                else if (tap && free.isEmpty()) { click(if (two) MOUSE_R else MOUSE_L); if (!two) lastTap = e.eventTime }
            }
            MotionEvent.ACTION_CANCEL -> quiet()
        }
    }

    private fun quiet() { free.clear(); if (dragging) { dragging = false; key.set(MOUSE_L, false) } }

    /** Otto direzioni da 45 gradi. */
    private fun directions(x: Float, y: Float): List<Int> = when (((atan2(y - dy, x - dx) / (PI / 4)).roundToInt() + 8) % 8) {
        0 -> listOf(RIGHT); 1 -> listOf(RIGHT, DOWN); 2 -> listOf(DOWN); 3 -> listOf(DOWN, LEFT)
        4 -> listOf(LEFT); 5 -> listOf(LEFT, UP); 6 -> listOf(UP); else -> listOf(UP, RIGHT)
    }

    fun release() { for (k in held) key.set(k, false); held.clear(); quiet() }

    // ------------------------------------------------------------ disegno

    override fun onDraw(c: Canvas) {
        if (!shown) return
        val arm = dr * .34f
        fun bar(l: Float, t: Float, r: Float, b: Float, on: Boolean) { box.set(l, t, r, b); shape(c, on, 9 * u) }
        bar(dx - arm, dy - dr, dx + arm, dy - arm, UP in held); bar(dx - arm, dy + arm, dx + arm, dy + dr, DOWN in held)
        bar(dx - dr, dy - arm, dx - arm, dy + arm, LEFT in held); bar(dx + arm, dy - arm, dx + dr, dy + arm, RIGHT in held)
        for (b in if (menuOn) menu else game) {
            val on = b.code in held
            val w = if (b.wide) b.r * 1.75f else b.r
            box.set(b.x - w, b.y - b.r * if (b.wide) .85f else 1f, b.x + w, b.y + b.r * if (b.wide) .85f else 1f)
            shape(c, on, b.r)
            text.textSize = if (b.wide) 12 * u else b.r * .8f
            text.color = if (on) Color.BLACK else Color.WHITE; text.alpha = if (on) 255 else 210
            if (!b.wide) { val m = text.measureText(b.label); if (m > w * 1.7f) text.textSize *= w * 1.7f / m }
            c.drawText(b.label, b.x, b.y - (text.ascent() + text.descent()) / 2, text)
        }
    }

    private fun shape(c: Canvas, on: Boolean, round: Float) {
        // Sfondo scuro e bordo chiaro: si vede sia sulle bande nere sia sopra il gioco.
        paint.style = Paint.Style.FILL; paint.color = if (on) Color.WHITE else Color.BLACK; paint.alpha = if (on) 190 else 70
        c.drawRoundRect(box, round, round, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.5f * u; paint.color = Color.WHITE; paint.alpha = 110
        c.drawRoundRect(box, round, round, paint)
    }

    companion object {
        private const val A = KeyEvent.KEYCODE_X
        private const val B = KeyEvent.KEYCODE_Z
        private const val X = KeyEvent.KEYCODE_S
        private const val Y = KeyEvent.KEYCODE_A
        private const val L = KeyEvent.KEYCODE_Q
        private const val R = KeyEvent.KEYCODE_W
        private const val L2 = KeyEvent.KEYCODE_1
        private const val R2 = KeyEvent.KEYCODE_2
        private const val START = KeyEvent.KEYCODE_ENTER
        /** Da qui in su sono tasti del computer: codice piu' [KEYS]. */
        const val KEYS = 10000
        private const val ESC = KEYS + KeyboardView.ESC
        private const val MOUSE_L = KEYS + KeyboardView.MOUSE_L
        private const val MOUSE_R = KEYS + KeyboardView.MOUSE_R
        const val SELECT = KeyEvent.KEYCODE_DEL
        private const val MENU = KeyEvent.KEYCODE_ESCAPE
        private const val UP = KeyEvent.KEYCODE_DPAD_UP
        private const val DOWN = KeyEvent.KEYCODE_DPAD_DOWN
        private const val LEFT = KeyEvent.KEYCODE_DPAD_LEFT
        private const val RIGHT = KeyEvent.KEYCODE_DPAD_RIGHT

        /** Il tasto di tastiera che per il motore equivale a quello del gamepad (posizioni Xbox). */
        @JvmStatic fun keyFor(k: Int): Int = when (k) {
            KeyEvent.KEYCODE_BUTTON_A -> B; KeyEvent.KEYCODE_BUTTON_B -> A; KeyEvent.KEYCODE_BUTTON_X -> Y; KeyEvent.KEYCODE_BUTTON_Y -> X
            KeyEvent.KEYCODE_BUTTON_L1 -> L; KeyEvent.KEYCODE_BUTTON_R1 -> R; KeyEvent.KEYCODE_BUTTON_L2 -> L2; KeyEvent.KEYCODE_BUTTON_R2 -> R2
            KeyEvent.KEYCODE_BUTTON_START -> START; KeyEvent.KEYCODE_BUTTON_SELECT -> SELECT; KeyEvent.KEYCODE_BUTTON_MODE -> MENU
            else -> 0
        }

        @JvmStatic fun hasGamepad(): Boolean = InputDevice.getDeviceIds().any { id ->
            val d = InputDevice.getDevice(id)
            d != null && !d.isVirtual && (d.supportsSource(InputDevice.SOURCE_GAMEPAD) || d.supportsSource(InputDevice.SOURCE_JOYSTICK))
        }
    }
}
