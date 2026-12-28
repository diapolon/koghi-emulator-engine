/* Koghi Emulator Engine: tastiera e mouse dei computer (C64, ZX Spectrum, MSX, Amiga, DOS, ScummVM). Incluso da runner.c solo su Android.
   I tasti arrivano dall'app (kb_key, da un altro thread) e da alcuni pulsanti; il core li legge un fotogramma alla volta. */
#define KB_MAX 512
#define KB_HOLD 5   /* fotogrammi minimi: i computer leggono la tastiera a intervalli, un tocco breve si perderebbe */
static volatile Uint8 kb_want[KB_MAX], kb_hit[KB_MAX];
static Uint8 kb_state[KB_MAX], kb_age[KB_MAX];
static retro_keyboard_event_t kb_call;
/* pulsanti che scrivono un tasto; il core non li vede piu' come pulsanti */
static const struct { const char *sys; int pad, key; } kb_pad[] = {
    { "c64", RETRO_DEVICE_ID_JOYPAD_START, RETROK_F1 }, { "c64", RETRO_DEVICE_ID_JOYPAD_R, RETROK_RCTRL },   /* Ctrl destro: il core scambia le porte dei joystick */
    { "zx", RETRO_DEVICE_ID_JOYPAD_START, RETROK_RETURN },
    { "msx", RETRO_DEVICE_ID_JOYPAD_START, RETROK_SPACE }, { "msx", RETRO_DEVICE_ID_JOYPAD_L, RETROK_F1 }, { "msx", RETRO_DEVICE_ID_JOYPAD_R, RETROK_RETURN },
    { "amiga", RETRO_DEVICE_ID_JOYPAD_START, RETROK_F1 },
};
/* codici che non sono tasti: l'app li manda come gli altri */
#define KB_L3 509       /* DOS: il menu di DOSBox Pure, che sta sulla levetta premuta */
#define KB_MOUSE_L 510
#define KB_MOUSE_R 511
#define NKB_PAD ((int)(sizeof kb_pad / sizeof kb_pad[0]))

static bool is_sys(const char *s) { return !strcmp(system_id, s); }
static bool computer(void) { return is_sys("c64") || is_sys("zx") || is_sys("msx") || is_sys("amiga") || is_sys("dos") || is_sys("scummvm"); }

/* Mouse: il dito sullo schermo (kb_mouse, da un altro thread) e la levetta destra. ScummVM legge le levette da solo; in DOS
   la levetta e L2/R2 restano al gioco quando DOSBox Pure ne ha riconosciuto i comandi. */
static bool stick_mouse(void) { return is_sys("amiga") || (is_sys("dos") && !dos_mapped); }
static SDL_atomic_t ms_x, ms_y;       /* movimento del dito, in ventesimi di punto */
static float ms_rx, ms_ry;
static int ms_dx, ms_dy;              /* movimento di questo fotogramma */
static void kb_mouse(float x, float y) { SDL_AtomicAdd(&ms_x, (int)(x * 20)); SDL_AtomicAdd(&ms_y, (int)(y * 20)); }
static int16_t analog_value(unsigned port, unsigned index, unsigned id);
static void mouse_tick(void) {
    ms_rx += SDL_AtomicSet(&ms_x, 0) / 20.0f; ms_ry += SDL_AtomicSet(&ms_y, 0) / 20.0f;
    if (stick_mouse()) for (int i = 0; i < 2; i++) {
        /* lenta vicino al centro, per la precisione; veloce in fondo */
        float v = analog_value(0, 1, i) / 32767.0f, a = v < 0 ? -v : v;
        if (a > 0.12f) *(i ? &ms_ry : &ms_rx) += v * (0.6f + 4.4f * a * a);
    }
    ms_dx = (int)ms_rx; ms_rx -= ms_dx; ms_dy = (int)ms_ry; ms_ry -= ms_dy;
}

/* il pulsante non arriva al core: Select apre la tastiera dell'app, gli altri scrivono un tasto */
static bool kb_steals(unsigned id) {
    if (!computer()) return false;
    if (id == RETRO_DEVICE_ID_JOYPAD_SELECT) return true;
    if (is_sys("dos") && !dos_mapped && (id == RETRO_DEVICE_ID_JOYPAD_L2 || id == RETRO_DEVICE_ID_JOYPAD_R2)) return true;   /* pulsanti del mouse */
    for (int i = 0; i < NKB_PAD; i++) if ((unsigned)kb_pad[i].pad == id && !strcmp(kb_pad[i].sys, system_id)) return true;
    return false;
}

static void kb_key(int k, bool on) {
    if (k == 0) { for (int i = 0; i < KB_MAX; i++) kb_want[i] = 0; return; }   /* lascia tutto: si va in secondo piano */
    if (k <= 0 || k >= KB_MAX) return;
    if (on) kb_hit[k] = 1;
    kb_want[k] = on;
}

static bool retro_pressed(int port, int id);

/* prima di ogni fotogramma del gioco */
static void kb_tick(void) {
    if (!computer()) return;
    mouse_tick();
    for (int k = 1; k < KB_MAX; k++) {
        bool on = kb_want[k] || kb_hit[k];
        for (int i = 0; !on && !at_file[0] && i < NKB_PAD; i++) if (kb_pad[i].key == k && !strcmp(kb_pad[i].sys, system_id)) on = retro_pressed(0, kb_pad[i].pad);
        if (k >= KB_MOUSE_L && !on && !at_file[0] && is_sys("dos") && !dos_mapped) on = retro_pressed(0, k == KB_MOUSE_L ? RETRO_DEVICE_ID_JOYPAD_L2 : RETRO_DEVICE_ID_JOYPAD_R2);
        if (k == RETROK_SPACE && meter_presses()) on = true;
        if (kb_state[k]) { if (kb_age[k] < KB_HOLD) kb_age[k]++; if (!on && kb_age[k] < KB_HOLD) on = true; }
        if (on == (bool)kb_state[k]) { if (on) kb_hit[k] = 0; continue; }
        kb_state[k] = on; kb_age[k] = 0; kb_hit[k] = 0;
        if (kb_call && k < KB_L3) kb_call(on, (unsigned)k, 0, 0);
    }
}

static int16_t mouse_state(unsigned id) {
    switch (id) {
    case RETRO_DEVICE_ID_MOUSE_X: return (int16_t)ms_dx;
    case RETRO_DEVICE_ID_MOUSE_Y: return (int16_t)ms_dy;
    case RETRO_DEVICE_ID_MOUSE_LEFT: return kb_state[KB_MOUSE_L];
    case RETRO_DEVICE_ID_MOUSE_RIGHT: return kb_state[KB_MOUSE_R];
    default: return 0;
    }
}

/* Amiga senza Kickstart: parte AROS, il sostituto libero che sta nel core. Diversi giochi cosi' vanno, molti altri no. */
static bool no_kickstart(void) {
    DIR *d = opendir(sys_dir); struct dirent *e; bool none = true;
    while (d && (e = readdir(d))) if (!strncasecmp(e->d_name, "kick", 4) || !strncasecmp(e->d_name, "amiga-os-", 9)) none = false;
    if (d) closedir(d);
    return none;
}
