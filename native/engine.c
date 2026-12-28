/* Motore di Mosaik (runner.c) come libreria Android. Qui c'e' solo cio' che serve in piu':
   quando l'app va in secondo piano la partita si salva, perche' Android puo' chiuderla senza avvisare. */
#include <SDL.h>
#undef main
#define main mosaik_main
#include "runner.c"
#undef main

static int on_event(void *u, SDL_Event *e) {
    (void)u;
    /* arriva nel thread del gioco, fra un fotogramma e l'altro */
    if (e->type == SDL_APP_WILLENTERBACKGROUND && core.h && played_frames > 0 && exit_code < 0) {
        sram_save();
        ui_log("in secondo piano: partita %s", state_save(true) ? "salvata" : "non salvata");
    }
    return 1;
}

__attribute__((visibility("default"))) int SDL_main(int argc, char **argv) {
    SDL_AddEventWatch(on_event, NULL);
    return mosaik_main(argc, argv);
}

/* I comandi a schermo cambiano nome ai tasti quando e' aperto il menu. */
#include <jni.h>
__attribute__((visibility("default"))) jboolean Java_it_koghisoft_engine_PlayActivity_menuOpen(JNIEnv *e, jclass c) {
    (void)e; (void)c;
    return menu_open || ask_kind || suspend_ask;
}

/* Un tasto della tastiera del computer; code e' un RETROK_*. */
__attribute__((visibility("default"))) void Java_it_koghisoft_engine_PlayActivity_key(JNIEnv *e, jclass c, jint code, jboolean down) {
    (void)e; (void)c;
    kb_key(code, down);
}

/* Movimento del dito, in punti del gioco. */
__attribute__((visibility("default"))) void Java_it_koghisoft_engine_PlayActivity_mouse(JNIEnv *e, jclass c, jfloat x, jfloat y) {
    (void)e; (void)c;
    kb_mouse(x, y);
}
