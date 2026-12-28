package it.koghisoft.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.min

/** La tastiera dei computer, sopra il gioco: si usa con le dita o con il gamepad. I codici sono quelli di libretro (RETROK). */
@SuppressLint("ViewConstructor")
class KeyboardView(ctx: Context, private val sys: String, private val key: TouchPad.Key, private val onClose: Runnable) : View(ctx) {
    /** [alt]: il simbolo che esce con Shift (Symbol Shift sullo Spectrum). [mod]: resta premuto fino al tasto dopo. */
    private class K(val label: String, val code: Int, val w: Float = 1f, val alt: String = "", val mod: Boolean = false) { val box = RectF() }

    private val rows: List<List<K>> = layout(sys)
    private val altMod = if (sys == "zx") LCTRL else LSHIFT
    private var row = min(2, rows.size - 1)
    private var col = 4
    private var pad = false            // si sta usando il gamepad: si vede il tasto scelto
    private var top = false
    private var u = 1f
    private val panel = RectF()
    private val move = RectF()
    private val close = RectF()
    private val fingers = HashMap<Int, K>()
    private var padKey: K? = null
    private val armed = LinkedHashSet<K>()
    private var dirX = 0
    private var dirY = 0
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }

    private val again = object : Runnable { override fun run() { step(); postDelayed(this, 90) } }
    // I modificatori si lasciano un attimo dopo il tasto, come fa una mano.
    private val disarm = Runnable { for (m in armed) key.set(m.code, false); armed.clear(); invalidate() }

    init { visibility = GONE }
    val open get() = visibility == VISIBLE

    fun open(withPad: Boolean) { pad = withPad; visibility = VISIBLE; place(); invalidate() }

    fun close() {
        if (!open) return
        release(); visibility = GONE; onClose.run()
    }

    /** Lascia tutto: anche quando si va in secondo piano. */
    fun release() {
        removeCallbacks(again); dirX = 0; dirY = 0
        for (k in fingers.values) key.set(k.code, false)
        padKey?.let { key.set(it.code, false) }
        fingers.clear(); padKey = null
        removeCallbacks(disarm); disarm.run()
    }

    // ------------------------------------------------------------ disposizione

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = place()

    private fun place() {
        if (width == 0) return
        val tall = height > width
        u = if (tall) min(width / 360f, height / 760f) else min(height / 360f, width / 640f)
        val w = if (tall) width.toFloat() else min(width.toFloat(), 640 * u)
        val head = 26 * u; val rh = (if (tall) 40 else 30) * u; val h = head + rh * rows.size + 4 * u
        val l = (width - w) / 2; val t = if (top) 0f else height - h
        panel.set(l, t, l + w, t + h)
        close.set(l + w - 44 * u, t, l + w, t + head); move.set(l + w - 92 * u, t, l + w - 48 * u, t + head)
        for ((r, list) in rows.withIndex()) {
            val unit = (w - 6 * u) / list.sumOf { it.w.toDouble() }.toFloat()
            var x = l + 3 * u; val y = t + head + r * rh
            for (k in list) { k.box.set(x + 1.5f * u, y + 1.5f * u, x + unit * k.w - 1.5f * u, y + rh - 1.5f * u); x += unit * k.w }
        }
    }

    private fun flip() { top = !top; place(); invalidate() }

    // ------------------------------------------------------------ tasti

    private fun press(k: K) {
        if (k.mod) {
            if (k in armed) { armed -= k; key.set(k.code, false) } else { armed += k; key.set(k.code, true) }
        } else { removeCallbacks(disarm); key.set(k.code, true) }
        invalidate()
    }

    private fun lift(k: K) {
        if (k.mod) return
        key.set(k.code, false)
        if (armed.isNotEmpty() && fingers.isEmpty() && padKey == null) { removeCallbacks(disarm); postDelayed(disarm, 140) }
        invalidate()
    }

    private fun find(code: Int) = rows.flatten().firstOrNull { it.code == code }

    // ------------------------------------------------------------ gamepad

    /** Un pulsante del gamepad; la tastiera li prende tutti finché è aperta. */
    fun button(code: Int, down: Boolean, first: Boolean) {
        if (down && !first) return
        val k = when (code) {
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER -> rows[row][col]
            KeyEvent.KEYCODE_BUTTON_X -> find(SPACE)
            KeyEvent.KEYCODE_BUTTON_START -> find(RETURN)
            KeyEvent.KEYCODE_BUTTON_L1 -> rows.flatten().firstOrNull { it.mod && it.code == altMod }
            KeyEvent.KEYCODE_BUTTON_R1 -> find(BACKSPACE)
            KeyEvent.KEYCODE_BUTTON_L2 -> find(ESC)
            KeyEvent.KEYCODE_BUTTON_B -> { if (down) close(); return }
            KeyEvent.KEYCODE_BUTTON_Y -> { if (down) flip(); return }
            else -> return
        }
        if (down) {
            pad = true
            padKey?.let { padKey = null; lift(it) }
            if (k != null) { if (!k.mod) padKey = k; press(k) }
        } else padKey?.let { padKey = null; lift(it) }
    }

    /** Croce o levetta: un passo subito, poi si ripete. */
    fun steer(x: Int, y: Int) {
        if (x == dirX && y == dirY) return
        dirX = x; dirY = y
        removeCallbacks(again)
        if (x == 0 && y == 0) return
        pad = true
        step(); postDelayed(again, 350)
    }

    private fun step() {
        if (dirY != 0) {
            // Il tasto piu' vicino nella riga accanto: le righe non sono allineate.
            val x = rows[row][col].box.centerX()
            row = (row + dirY + rows.size) % rows.size
            col = rows[row].indices.minByOrNull { val b = rows[row][it].box; if (x in b.left..b.right) 0f else abs(b.centerX() - x) }!!
        } else col = (col + dirX + rows[row].size) % rows[row].size
        invalidate()
    }

    // ------------------------------------------------------------ dita

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val i = e.actionIndex; val id = e.getPointerId(i)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = e.getX(i); val y = e.getY(i)
                pad = false
                if (close.contains(x, y)) { close(); return true }
                if (move.contains(x, y)) { flip(); return true }
                val k = rows.flatten().firstOrNull { it.box.left - 2 * u <= x && x < it.box.right + 2 * u && it.box.top - 2 * u <= y && y < it.box.bottom + 2 * u }
                if (k != null) { if (!k.mod) fingers[id] = k; press(k); performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> fingers.remove(id)?.let { lift(it) }
            MotionEvent.ACTION_CANCEL -> { val all = fingers.values.toList(); fingers.clear(); all.forEach(::lift) }
        }
        return true
    }

    // ------------------------------------------------------------ disegno

    override fun onDraw(c: Canvas) {
        fill.color = Color.argb(205, 14, 14, 18)
        c.drawRect(panel, fill)
        val mid = panel.top + 13 * u
        fun put(s: String, x: Float, y: Float, size: Float, color: Int) { text.textSize = size; text.color = color; c.drawText(s, x, y - (text.ascent() + text.descent()) / 2, text) }
        put(if (top) "\u25BC" else "\u25B2", move.centerX(), mid, 13 * u, Color.WHITE)
        put("\u2715", close.centerX(), mid, 14 * u, Color.WHITE)
        text.textAlign = Paint.Align.LEFT
        if (pad) put(context.getString(R.string.keyboard_pad), panel.left + 8 * u, mid, 10.5f * u, Color.argb(200, 255, 255, 255))
        text.textAlign = Paint.Align.CENTER
        val shift = armed.any { it.code == altMod }
        for ((r, list) in rows.withIndex()) for ((n, k) in list.withIndex()) {
            val on = k in armed || k === padKey || fingers.containsValue(k)
            val here = pad && r == row && n == col
            fill.color = if (on) Color.rgb(242, 184, 75) else if (k.label.length > 1 || k.mod) Color.argb(230, 52, 54, 64) else Color.argb(230, 78, 80, 94)
            c.drawRoundRect(k.box, 4 * u, 4 * u, fill)
            if (here) { fill.style = Paint.Style.STROKE; fill.strokeWidth = 2.5f * u; fill.color = Color.WHITE; c.drawRoundRect(k.box, 4 * u, 4 * u, fill); fill.style = Paint.Style.FILL }
            val ink = if (on) Color.BLACK else Color.WHITE
            var size = (if (k.label.length > 1) 10f else 15f) * u
            text.textSize = size
            val room = k.box.width() - 3 * u
            if (text.measureText(k.label) > room) size *= room / text.measureText(k.label)
            if (k.alt.isEmpty()) put(k.label, k.box.centerX(), k.box.centerY(), size, ink)
            else {
                // Con Shift armato il simbolo passa in evidenza.
                put(k.label, k.box.centerX() - 4 * u, k.box.centerY() + 2 * u, if (shift) size * .7f else size, ink)
                put(k.alt, k.box.right - 7 * u, k.box.top + 8 * u, (if (shift) 13f else 9.5f) * u, if (on) Color.BLACK else Color.rgb(242, 184, 75))
            }
        }
    }

    companion object {
        const val SPACE = 32; const val RETURN = 13; const val BACKSPACE = 8; const val TAB = 9; const val ESC = 27; const val DELETE = 127
        const val UP = 273; const val DOWN = 274; const val RIGHT = 275; const val LEFT = 276
        const val INSERT = 277; const val HOME = 278; const val END = 279; const val PAGEUP = 280
        const val F1 = 282; const val CAPSLOCK = 301; const val RSHIFT = 303; const val LSHIFT = 304; const val RCTRL = 305; const val LCTRL = 306; const val LALT = 308

        const val LSUPER = 311; const val RSUPER = 312; const val HELP = 315
        /** Non sono tasti, vedi native/mosaik/runner/keyboard.h: menu di DOSBox Pure e pulsanti del mouse. */
        const val DOS_MENU = 509; const val MOUSE_L = 510; const val MOUSE_R = 511

        @JvmStatic fun computer(sys: String) = sys in setOf("c64", "zx", "msx", "amiga", "dos", "scummvm")
        @JvmStatic fun mouse(sys: String) = sys == "amiga" || sys == "dos" || sys == "scummvm"

        /** "1!2\"" = tasti 1 e 2 con i loro simboli; uno spazio = nessun simbolo. */
        private fun chars(s: String) = s.chunked(2).map { K(it.substring(0, 1), it[0].lowercaseChar().code, 1f, it.substring(1).trim()) }
        private fun arrows() = listOf(K("\u25C0", LEFT), K("\u25BC", DOWN), K("\u25B2", UP), K("\u25B6", RIGHT))

        private fun layout(sys: String): List<List<K>> = when (sys) {
            "zx" -> listOf(
                chars("1!2@3#4$5%6&7'8(9)0_"),
                chars("Q W E R<T>Y U I O;P\""),
                chars("A S D F G H^J-K+L=") + K("ENTER", RETURN, 1.3f),
                listOf(K("CAPS", LSHIFT, 1.4f, mod = true)) + chars("Z:X\u00A3C?V/B*N,M.") + K("SYM", LCTRL, 1.4f, mod = true),
                listOf(K("DELETE", BACKSPACE, 1.8f), K("SPACE", SPACE, 4.4f)) + arrows())
            "c64" -> listOf(
                listOf(K("F1", F1), K("F3", F1 + 2), K("F5", F1 + 4), K("F7", F1 + 6), K("\u2190", 96), K("\u2191", DELETE), K("\u00A3", INSERT), K("HOME", HOME, 1.3f), K("STOP", ESC, 1.3f), K("RESTORE", PAGEUP, 1.5f), K("DEL", BACKSPACE, 1.3f)),
                chars("1!2\"3#4$5%6&7'8(9)0 ") + K("+", 45) + K("-", 61),
                chars("Q W E R T Y U I O P ") + K("@", 91) + K("*", 93),
                chars("A S D F G H J K L ") + K(":", 59, 1f, "[") + K(";", 39, 1f, "]") + K("=", 92),
                listOf(K("SHIFT", LSHIFT, 1.6f, mod = true)) + chars("Z X C V B N M ,<.>/?"),
                listOf(K("C=", LCTRL, 1.2f, mod = true), K("CTRL", TAB, 1.3f, mod = true), K("SPACE", SPACE, 4f)) + arrows() + K("RETURN", RETURN, 1.8f))
            "amiga" -> listOf(
                listOf(K("ESC", ESC)) + (1..10).map { K("F$it", F1 + it - 1) } + listOf(K("DEL", DELETE), K("HELP", HELP, 1.2f)),
                listOf(K("`", 96, 1f, "~")) + chars("1!2@3#4$5%6^7&8*9(0)-_=+") + K("\u2190", BACKSPACE),
                listOf(K("TAB", TAB, 1.3f)) + chars("Q W E R T Y U I O P [{]}\\|"),
                listOf(K("CTRL", LCTRL, 1.3f, mod = true)) + chars("A S D F G H J K L ;:'\"") + K("RETURN", RETURN, 1.8f),
                listOf(K("SHIFT", LSHIFT, 1.6f, mod = true)) + chars("Z X C V B N M ,<.>/?") + K("\u25B2", UP),
                listOf(K("ALT", LALT, 1.2f, mod = true), K("A\u25E7", LSUPER, 1.2f, mod = true), K("SPACE", SPACE, 4f), K("A\u25E8", RSUPER, 1.2f, mod = true), K("\u25C0", LEFT), K("\u25BC", DOWN), K("\u25B6", RIGHT)))
            "dos", "scummvm" -> listOf(
                listOf(K("ESC", ESC)) + (1..12).map { K("F$it", F1 + it - 1) } + (if (sys == "dos") listOf(K("MENU", DOS_MENU, 1.3f)) else emptyList()),
                listOf(K("`", 96, 1f, "~")) + chars("1!2@3#4$5%6^7&8*9(0)-_=+") + K("\u2190", BACKSPACE, 1.3f),
                listOf(K("TAB", TAB, 1.3f)) + chars("Q W E R T Y U I O P [{]}\\|"),
                listOf(K("CAPS", CAPSLOCK, 1.3f)) + chars("A S D F G H J K L ;:'\"") + K("ENTER", RETURN, 1.8f),
                listOf(K("SHIFT", LSHIFT, 1.6f, mod = true)) + chars("Z X C V B N M ,<.>/?") + K("\u25B2", UP) + K("DEL", DELETE),
                listOf(K("CTRL", LCTRL, 1.2f, mod = true), K("ALT", LALT, 1.2f, mod = true), K("SPACE", SPACE, 3f), K("INS", INSERT), K("HOME", HOME), K("END", END), K("PG\u25B2", PAGEUP), K("PG\u25BC", PAGEUP + 1), K("\u25C0", LEFT), K("\u25BC", DOWN), K("\u25B6", RIGHT)))
            else -> listOf(
                (1..5).map { K("F$it", F1 + it - 1) } + listOf(K("ESC", ESC), K("TAB", TAB), K("STOP", END, 1.1f), K("CLS", HOME), K("SELECT", PAGEUP, 1.3f), K("INS", INSERT), K("DEL", DELETE)),
                chars("1!2@3#4$5%6^7&8*9(0)-_=+"),
                chars("Q W E R T Y U I O P ") + K("[", 96, 1f, "{") + K("]", 91, 1f, "}"),
                chars("A S D F G H J K L ;:'\"") + K("BS", BACKSPACE, 1.2f),
                listOf(K("SHIFT", LSHIFT, 1.4f, mod = true)) + chars("Z X C V B N M ,<.>/?\\|"),
                listOf(K("CTRL", LCTRL, 1.2f, mod = true), K("CAPS", CAPSLOCK, 1.2f), K("GRAPH", LALT, 1.3f, mod = true), K("SPACE", SPACE, 3.4f)) + arrows() + K("RETURN", RETURN, 1.8f))
        }

        /** Tastiera vera: il tasto di Android in quello del computer; 0 = non serve al computer. */
        @JvmStatic fun fromAndroid(k: Int): Int = when (k) {
            in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> 'a'.code + k - KeyEvent.KEYCODE_A
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> '0'.code + k - KeyEvent.KEYCODE_0
            in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 -> F1 + k - KeyEvent.KEYCODE_F1
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> RETURN
            KeyEvent.KEYCODE_SPACE -> SPACE; KeyEvent.KEYCODE_DEL -> BACKSPACE; KeyEvent.KEYCODE_TAB -> TAB; KeyEvent.KEYCODE_FORWARD_DEL -> DELETE
            KeyEvent.KEYCODE_INSERT -> INSERT; KeyEvent.KEYCODE_MOVE_HOME -> HOME; KeyEvent.KEYCODE_MOVE_END -> END; KeyEvent.KEYCODE_PAGE_UP -> PAGEUP; KeyEvent.KEYCODE_PAGE_DOWN -> PAGEUP + 1
            KeyEvent.KEYCODE_CAPS_LOCK -> CAPSLOCK; KeyEvent.KEYCODE_ALT_LEFT -> LALT
            KeyEvent.KEYCODE_SHIFT_LEFT -> LSHIFT; KeyEvent.KEYCODE_SHIFT_RIGHT -> RSHIFT; KeyEvent.KEYCODE_CTRL_LEFT -> LCTRL
            KeyEvent.KEYCODE_COMMA -> 44; KeyEvent.KEYCODE_PERIOD -> 46; KeyEvent.KEYCODE_SLASH -> 47; KeyEvent.KEYCODE_MINUS -> 45; KeyEvent.KEYCODE_EQUALS -> 61
            KeyEvent.KEYCODE_SEMICOLON -> 59; KeyEvent.KEYCODE_APOSTROPHE -> 39; KeyEvent.KEYCODE_GRAVE -> 96
            KeyEvent.KEYCODE_LEFT_BRACKET -> 91; KeyEvent.KEYCODE_RIGHT_BRACKET -> 93; KeyEvent.KEYCODE_BACKSLASH -> 92
            else -> 0
        }
    }
}
