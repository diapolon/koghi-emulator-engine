package it.koghisoft.engine;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import org.libsdl.app.SDLActivity;
import org.libsdl.app.SDLControllerManager;

/** Il gioco. Gira in un processo suo: a ogni partita il motore riparte pulito e, se cade, l'elenco resta. */
public class PlayActivity extends SDLActivity {
    static final String ARGS = "args", SWAP = "swap", TOUCH = "touch";
    private boolean swap, select, start, combo, alone, computer;
    private KeyboardView keys;
    private TouchPad pad;
    private String autoTest;

    private static native boolean menuOpen();
    /** Un tasto della tastiera del computer emulato (codici RETROK). */
    private static native void key(int code, boolean down);
    private static native void mouse(float x, float y);

    @Override protected String[] getLibraries() { return new String[] { "SDL2", "main" }; }
    @Override protected String[] getArguments() {
        String[] a = getIntent().getStringArrayExtra(ARGS);
        return a != null ? a : new String[0];
    }

    @Override protected void onCreate(Bundle state) {
        // Processo ricreato da Android dopo averlo chiuso: la partita è salvata, si torna all'elenco.
        boolean stale = state != null || getIntent().getStringArrayExtra(ARGS) == null;
        swap = getIntent().getBooleanExtra(SWAP, false);
        super.onCreate(null);
        if (stale) { finish(); return; }
        String sys = "";
        String[] a = getIntent().getStringArrayExtra(ARGS);
        for (int i = 0; i + 1 < a.length; i++) {
            if (a[i].equals("--system")) sys = a[i + 1];
            if (a[i].equals("--auto-test")) autoTest = a[i + 1];
        }
        computer = KeyboardView.computer(sys);
        // Da Android 15 le app disegnano anche sotto la fotocamera: gioco e comandi se ne tengono fuori.
        if (Build.VERSION.SDK_INT >= 28) mLayout.setOnApplyWindowInsetsListener((v, i) -> {
            android.view.DisplayCutout c = i.getDisplayCutout();
            if (c == null) v.setPadding(0, 0, 0, 0); else v.setPadding(c.getSafeInsetLeft(), c.getSafeInsetTop(), c.getSafeInsetRight(), c.getSafeInsetBottom());
            return i;
        });
        pad = new TouchPad(this, sys, (k, down) -> {
            if (k >= TouchPad.KEYS) key(k - TouchPad.KEYS, down);
            else if (computer && k == TouchPad.SELECT) { if (down) keyboard(false); }
            else if (down) onNativeKeyDown(k); else onNativeKeyUp(k);
        }, KeyboardView.mouse(sys) ? (x, y) -> mouse(x, y) : null, () -> menuOpen(), getIntent().getBooleanExtra(TOUCH, false));
        if (autoTest == null) mLayout.addView(pad, new android.widget.RelativeLayout.LayoutParams(-1, -1));
        if (autoTest == null && computer) {
            keys = new KeyboardView(this, sys, (k, down) -> key(k, down), () -> { if (padBack) pad.setShown(true); padBack = false; });
            mLayout.addView(keys, new android.widget.RelativeLayout.LayoutParams(-1, -1));
        }
        // Una prova dura meno di mezzo minuto: se dopo un minuto e' ancora qui si e' bloccata, e l'elenco dira' "Non parte".
        if (autoTest != null) getWindow().getDecorView().postDelayed(() -> android.os.Process.killProcess(android.os.Process.myPid()), 60_000);
        for (int ms : new int[] { 600, 1800 }) getWindow().getDecorView().postDelayed(this::hideBars, ms);
        nativeSetenv("TMPDIR", getCacheDir().getPath());
        nativeSetenv("HOME", getFilesDir().getPath());
        nativeSetenv("SDL_ACCELEROMETER_AS_JOYSTICK", "0");
    }

    private boolean padBack;

    /** Apre o chiude la tastiera; i comandi a schermo le lasciano il posto. */
    private void keyboard(boolean withPad) {
        if (keys == null || menuOpen()) return;
        if (keys.getOpen()) { keys.close(); return; }
        padBack = pad.getShown();
        pad.setShown(false);
        keys.open(withPad);
    }

    private boolean typing() { return keys != null && keys.getOpen(); }

    @Override protected void onPause() {
        if (typing()) keys.release();
        if (computer) key(0, false);   // anche i tasti di una tastiera vera: il rilascio non arriverebbe piu'
        if (pad != null) pad.release();
        super.onPause();
    }

    /** Chi usa il gamepad non vuole i comandi sopra il gioco. */
    private void hidePad(int source) {
        boolean g = (source & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD || (source & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK;
        if (g && pad != null) { pad.setShown(false); padBack = false; }
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) {
        // Le levette mandano piccoli movimenti anche da ferme.
        if (Math.abs(e.getX()) > .5f || Math.abs(e.getY()) > .5f || Math.abs(e.getAxisValue(MotionEvent.AXIS_HAT_X)) > .5f
            || Math.abs(e.getAxisValue(MotionEvent.AXIS_HAT_Y)) > .5f) hidePad(e.getSource());
        if (typing() && (e.getSource() & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK) {
            int x = way(e, MotionEvent.AXIS_HAT_X, MotionEvent.AXIS_X), y = way(e, MotionEvent.AXIS_HAT_Y, MotionEvent.AXIS_Y);
            keys.steer(x, x != 0 ? 0 : y);
            if (x != 0 || y != 0) return true;   // da ferma la levetta arriva anche al gioco, che cosi' non resta con una direzione premuta
        }
        // Direttamente a SDL, qualunque vista abbia il fuoco.
        if ((e.getSource() & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK && SDLControllerManager.isDeviceSDLJoystick(e.getDeviceId()))
            return SDLControllerManager.handleJoystickMotionEvent(e);
        return super.dispatchGenericMotionEvent(e);
    }

    private static int way(MotionEvent e, int hat, int stick) {
        float v = Math.abs(e.getAxisValue(hat)) > .5f ? e.getAxisValue(hat) : e.getAxisValue(stick);
        return v > .5f ? 1 : v < -.5f ? -1 : 0;
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) hideBars();
    }

    /** SDL rimette le barre quando apre la sua finestra: si nascondono di nuovo. */
    @Override public void onSystemUiVisibilityChange(int visibility) {
        if ((visibility & View.SYSTEM_UI_FLAG_FULLSCREEN) == 0) getWindow().getDecorView().postDelayed(this::hideBars, 200);
    }

    @SuppressWarnings("deprecation")
    private void hideBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                c.hide(WindowInsets.Type.systemBars());
            }
            return;
        }
        getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    /** Il tasto Menu di Mosaik: qui Indietro, oppure Select e Start insieme. */
    private void menu() {
        onNativeKeyDown(KeyEvent.KEYCODE_ESCAPE);
        // Il motore guarda lo stato dei tasti a ogni fotogramma: la pressione deve durarne almeno uno.
        getWindow().getDecorView().postDelayed(() -> onNativeKeyUp(KeyEvent.KEYCODE_ESCAPE), 160);
    }

    private static boolean trigger(int k) { return k == KeyEvent.KEYCODE_BUTTON_L2 || k == KeyEvent.KEYCODE_BUTTON_R2; }

    private static boolean hasTriggers(InputDevice d) {
        return d != null && (d.getMotionRange(MotionEvent.AXIS_LTRIGGER) != null || d.getMotionRange(MotionEvent.AXIS_BRAKE) != null);
    }

    private static int swapped(int k) {
        switch (k) {
            case KeyEvent.KEYCODE_BUTTON_A: return KeyEvent.KEYCODE_BUTTON_B;
            case KeyEvent.KEYCODE_BUTTON_B: return KeyEvent.KEYCODE_BUTTON_A;
            case KeyEvent.KEYCODE_BUTTON_X: return KeyEvent.KEYCODE_BUTTON_Y;
            case KeyEvent.KEYCODE_BUTTON_Y: return KeyEvent.KEYCODE_BUTTON_X;
            default: return k;
        }
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (down && k != KeyEvent.KEYCODE_BACK) hidePad(e.getSource());
        if (autoTest != null) {   // prova automatica: solo Indietro, per fermarla
            if (k == KeyEvent.KEYCODE_BACK && down) {
                try { new java.io.File(autoTest + ".stop").createNewFile(); } catch (java.io.IOException ignored) { }
                finish();
            }
            return true;
        }
        if (k == KeyEvent.KEYCODE_BACK && typing()) { if (down && e.getRepeatCount() == 0) keys.close(); return true; }
        if (k == KeyEvent.KEYCODE_BACK) { if (down && e.getRepeatCount() == 0) menu(); return true; }
        if (k == KeyEvent.KEYCODE_BUTTON_SELECT) select = down;
        if (k == KeyEvent.KEYCODE_BUTTON_START) start = down;
        if (select && start && !combo) { combo = true; alone = false; if (typing()) keys.close(); menu(); }
        if (!select && !start) combo = false;
        if (keys != null) {
            // Select da solo apre la tastiera; insieme a un altro tasto resta quello che era.
            if (k == KeyEvent.KEYCODE_BUTTON_SELECT) {
                if (down) { if (e.getRepeatCount() == 0) alone = true; }
                else if (alone) { alone = false; keyboard(true); }
                if (!menuOpen()) return true;
            } else if (down) alone = false;
            if (typing()) {
                if (KeyEvent.isGamepadButton(k) || k == KeyEvent.KEYCODE_DPAD_CENTER) { keys.button(k, down, e.getRepeatCount() == 0); if (down) return true; }
                else if (k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_RIGHT) {
                    keys.steer(!down ? 0 : k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0,
                        !down ? 0 : k == KeyEvent.KEYCODE_DPAD_UP ? -1 : k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0);
                    if (down) return true;
                }
            }
            // Una tastiera vera scrive nel computer; frecce e Ctrl destro fanno da joystick.
            InputDevice d = e.getDevice();
            if (d != null && d.getKeyboardType() == InputDevice.KEYBOARD_TYPE_ALPHABETIC && !KeyEvent.isGamepadButton(k) && !(down && menuOpen())) {
                if (k == KeyEvent.KEYCODE_CTRL_RIGHT) { if (!down) onNativeKeyUp(KeyEvent.KEYCODE_Z); else if (e.getRepeatCount() == 0) onNativeKeyDown(KeyEvent.KEYCODE_Z); return true; }
                int code = KeyboardView.fromAndroid(k);
                if (code != 0) { if (!down || e.getRepeatCount() == 0) key(code, down); if (down || !menuOpen()) return true; }
            }
        }
        int s = swap ? swapped(k) : k;
        if (s != k) e = new KeyEvent(e.getDownTime(), e.getEventTime(), e.getAction(), s, e.getRepeatCount(),
            e.getMetaState(), e.getDeviceId(), e.getScanCode(), e.getFlags(), e.getSource());
        if (KeyEvent.isGamepadButton(s)) {
            // Con un gamepad che Android non dichiara, o con L2 e R2 che SDL non aspetta come tasti, si passa dalla tastiera.
            boolean sdl = SDLControllerManager.isDeviceSDLJoystick(e.getDeviceId());
            int b = !sdl || trigger(s) && !hasTriggers(e.getDevice()) ? TouchPad.keyFor(s) : 0;
            if (b != 0) { if (!down) onNativeKeyUp(b); else if (e.getRepeatCount() == 0) onNativeKeyDown(b); }
            else if (sdl) handleKeyEvent(mSurface, s, e, null);
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    /** [game]: sistema e nome del gioco; null per una prova automatica, che resta nella schermata da cui parte. */
    static Intent intent(Context c, String[] args, boolean swap, boolean touch, android.net.Uri game) {
        Intent i = new Intent(c, PlayActivity.class).putExtra(ARGS, args).putExtra(SWAP, swap).putExtra(TOUCH, touch);
        // Il gioco sta in un'attivita' sua: rientrando dall'icona del sistema non viene chiuso e si puo' riportare davanti.
        if (game != null) i.setData(game).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return i;
    }
}
