package it.koghisoft.engine

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.widget.ScrollView
import android.widget.TextView
import kotlin.concurrent.thread
import kotlin.math.abs

/** Il testo di una licenza. Si scorre con il dito, la croce o la levetta. */
class TextActivity : Activity() {
    private lateinit var scroll: ScrollView
    private var way = 0
    private val step = object : Runnable { override fun run() { scroll.scrollBy(0, way * scroll.height / 12); scroll.postDelayed(this, 60) } }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val d = resources.displayMetrics.density
        val text = TextView(this).apply {
            setTextColor(Color.rgb(225, 226, 232)); textSize = 13f; typeface = Typeface.MONOSPACE
            setPadding((20 * d).toInt(), (36 * d).toInt(), (20 * d).toInt(), (36 * d).toInt())
        }
        scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(27, 28, 33)); addView(text) }
        setContentView(scroll)
        val file = intent.getStringExtra(FILE)?.substringAfterLast('/') ?: return finish()
        thread {
            val t = runCatching { Engine(this).licence(file).readText().replace("\r", "") }.getOrDefault("")
            runOnUiThread { text.text = (intent.getStringExtra(LINK).orEmpty() + "\n\n" + t).trim() }
        }
    }

    private fun go(w: Int) { if (w == way) return; way = w; scroll.removeCallbacks(step); if (w != 0) scroll.post(step) }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val down = e.action == KeyEvent.ACTION_DOWN
        when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_BUTTON_L1 -> go(if (down) -1 else 0)
            KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BUTTON_R1 -> go(if (down) 1 else 0)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> if (!down) finish()
            else -> return super.dispatchKeyEvent(e)
        }
        return true
    }

    override fun dispatchGenericMotionEvent(e: MotionEvent): Boolean {
        val v = e.getAxisValue(MotionEvent.AXIS_HAT_Y).let { if (abs(it) > .5f) it else e.getAxisValue(MotionEvent.AXIS_Y) }
        if (e.action != MotionEvent.ACTION_MOVE) return super.dispatchGenericMotionEvent(e)
        go(if (v > .5f) 1 else if (v < -.5f) -1 else 0)
        return true
    }

    override fun onPause() { go(0); super.onPause() }

    companion object { const val FILE = "file"; const val LINK = "link" }
}
