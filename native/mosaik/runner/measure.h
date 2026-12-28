#include <time.h>
/* Koghi Emulator Engine: misure a schermo e prova automatica. Incluso da runner.c solo su Android.
   --measure mostra le misure; --auto-test FILE sfoglia la ROM di prova, misura, scrive il file ed esce. */
static char at_file[1024];
static char test_bios[1024];   /* --bios: cartella usata dalle ROM di prova al posto di Bios */
static bool mt_show;
static struct { double t0, last, emu, emu_max; int frames, starved; } mt;
static struct { double fps, target, emu, emu_max, load; int starved, total; bool ready; } mr;
static int at_boot, at_step, at_peak, at_colors, at_starved;
static double at_emu, at_emu_max;
static bool at_measuring;
/* dove va il tempo, in millisecondi: fotogramma, processore usato davvero, invio dell'immagine, audio; e per ogni pagina */
static struct { double wall, cpu, video, audio, page[4]; int n, pages[4]; } at_why;
static bool up_16;   /* upload.h */
static double why_ms(void) { return (double)SDL_GetPerformanceCounter() * 1000 / (double)SDL_GetPerformanceFrequency(); }

static void meter_audio(const int16_t *d, size_t frames) {
    if (!at_measuring) return;
    for (size_t i = 0; i < frames * 2; i += 2) { int v = abs(d[i]); if (v > at_peak) at_peak = v; }
}

/* quanti colori diversi ha il fotogramma (fino a 16): uno schermo vuoto ne ha uno */
static void meter_video(const void *data, unsigned w, unsigned h, size_t pitch) {
    static unsigned tick;
    if (!at_file[0] || tick++ % 10) return;
    Uint32 seen[16]; int n = 0;
    for (unsigned y = 0; y < h && n < 16; y += 2) for (unsigned x = 0; x < w && n < 16; x++) {
        const Uint8 *row = (const Uint8 *)data + y * pitch;
        Uint32 v = pixfmt == RETRO_PIXEL_FORMAT_XRGB8888 ? ((const Uint32 *)row)[x] & 0xFFFFFF : ((const Uint16 *)row)[x];
        int k = 0;
        while (k < n && seen[k] != v) k++;
        if (k == n) seen[n++] = v;
    }
    at_colors = n;
}

/* tasti premuti dalla prova automatica: Start, o 1 e 2 insieme sul Master System e SG-1000; sull'Intellivision Start e' la pausa */
static bool meter_presses(void) { return at_file[0] && at_step >= 60 && at_step < 240 && (at_step - 60) % 60 < 10; }
static bool computer(void);
static bool meter_press(unsigned id) {
    if (!meter_presses() || computer()) return false;   /* sui computer si preme Spazio, vedi keyboard.h */
    if (!strcmp(system_id, "intv")) return false;
    return !strcmp(system_id, "sms") || !strcmp(system_id, "sg1000") ? id == RETRO_DEVICE_ID_JOYPAD_B || id == RETRO_DEVICE_ID_JOYPAD_A : id == RETRO_DEVICE_ID_JOYPAD_START;
}

static void meter_draw(void) {
    if (at_file[0] && !mr.ready) {   /* prova automatica: quanto manca, cosi' si capisce che sta lavorando */
        char s[48]; int left = at_step < 1 ? 0 : at_step < 300 ? 5 + (300 - at_step) / 60 : mt.t0 ? 5 - (int)(mt.last - mt.t0) : 5;
        bool it = !strcmp(UI.set.lang, "it");
        if (left) snprintf(s, sizeof s, it ? "prova: ancora %d s" : "test: %d s left", left < 1 ? 1 : left); else snprintf(s, sizeof s, it ? "prova: avvio" : "test: starting");
        int fh = TTF_FontHeight(UI.f_small), pad = M(0.012f), w = ui_text_w(UI.f_small, s);
        ui_rect(0, UI.h - fh - 2 * pad, w + 2 * pad, fh + 2 * pad, rgba(0, 0, 0, 190));
        ui_text(UI.f_small, s, pad, UI.h - fh - pad, rgba(255, 255, 255, 230), ALIGN_LEFT);
        return;
    }
    if (!mt_show || menu_open || !mr.ready) return;
    bool it = !strcmp(UI.set.lang, "it"), slow = mr.fps < mr.target * 0.985, gaps = mr.starved > 0;
    char l[4][48];
    snprintf(l[0], 48, slow ? (it ? "LENTO" : "SLOW") : gaps ? (it ? "AUDIO A SCATTI" : "SOUND GAPS") : (it ? "VA BENE" : "GOOD"));
    snprintf(l[1], 48, "%.1f / %.1f fps", mr.fps, mr.target);
    snprintf(l[2], 48, it ? "carico %.0f%%" : "load %.0f%%", mr.load);
    snprintf(l[3], 48, it ? "vuoti audio %d" : "audio gaps %d", mr.total);
    color_t c = slow || gaps ? rgba(255, 120, 90, 255) : rgba(110, 230, 130, 255), w = rgba(255, 255, 255, 230);
    int fh = TTF_FontHeight(UI.f_small), pad = M(0.012f);
    if (UI.w * 4 >= UI.h * 5) {   /* colonna a sinistra, nella banda nera dei giochi 4:3 */
        int bw = 0;
        for (int i = 0; i < 4; i++) { int t = ui_text_w(UI.f_small, l[i]); if (t > bw) bw = t; }
        int y = M(0.32f);
        ui_rect(0, y - pad, bw + 2 * pad, fh * 4 + 2 * pad, rgba(0, 0, 0, 190));
        for (int i = 0; i < 4; i++) ui_text(UI.f_small, l[i], pad, y + i * fh, i ? w : c, ALIGN_LEFT);
    } else {
        char s[160];
        snprintf(s, sizeof s, "%s  %.1f fps  %s  %s", l[0], mr.fps, l[2], l[3]);
        ui_rect(0, UI.h - fh - 2 * pad, UI.w, fh + 2 * pad, rgba(0, 0, 0, 190));
        ui_text(UI.f_small, s, pad, UI.h - fh - pad, c, ALIGN_LEFT);
    }
}

/* Il carico vero in due casi in cui il tempo di core.run() inganna: ScummVM vi aspetta apposta meta' fotogramma, quindi si conta
   il processore usato; DOSBox Pure lavora in un altro thread, quindi si conta tutto il processo. */
static double cpu_ms(int clock) { struct timespec t; clock_gettime(clock, &t); return t.tv_sec * 1000.0 + t.tv_nsec / 1e6; }
static int meter_clock(void) { return !strcmp(system_id, "scummvm") ? CLOCK_THREAD_CPUTIME_ID : !strcmp(system_id, "dos") ? CLOCK_PROCESS_CPUTIME_ID : -1; }
static double why_cpu;
static double mt_cpu;   /* millisecondi di questo fotogramma, -1 = quelli misurati fuori */
static void meter_begin(void) { if (at_file[0]) why_cpu = cpu_ms(CLOCK_THREAD_CPUTIME_ID); static double before; int c = meter_clock(); if (c == CLOCK_PROCESS_CPUTIME_ID) { double n = cpu_ms(c); mt_cpu = before ? n - before : 0; before = n; } else mt_cpu = c == -1 ? -1 : cpu_ms(c); }
static void meter_end(void) { if (at_file[0]) why_cpu = cpu_ms(CLOCK_THREAD_CPUTIME_ID) - why_cpu; if (meter_clock() == CLOCK_THREAD_CPUTIME_ID) mt_cpu = cpu_ms(CLOCK_THREAD_CPUTIME_ID) - mt_cpu; }

#include "speed.h"

static void meter_reset(void) { memset(&mt, 0, sizeof mt); }

/* un fotogramma: a-b il tempo dell'emulatore, queued l'audio in coda. true = la prova e' finita */
static bool meter_frame(Uint64 a, Uint64 b, Uint32 queued, Uint32 frame_bytes, double fps) {
    double f = (double)SDL_GetPerformanceFrequency(), now = (double)a / f, emu = mt_cpu >= 0 ? mt_cpu : (double)(b - a) * 1000 / f;
    speed_frame(emu, fps, menu_open || fast_forward);
    if (at_file[0] && at_step == 0) {
        /* avvio: veloce finche' non compare qualcosa (il disco PlayStation ci mette di piu') */
        fast_forward = true;
        /* I computer mostrano prima le loro scritte di avvio, e solo dopo il programma */
        int wait = !strcmp(system_id, "c64") ? 100 : !strcmp(system_id, "msx") ? 140 : !strcmp(system_id, "dos") ? 130 : !strcmp(system_id, "amiga") ? 220 : 40;
        if ((at_colors < 2 || ++at_boot < wait) && played_frames < 2700) return false;
        fast_forward = false;
        at_step = 1;
        return false;
    }
    /* una pausa azzera la misura; nella prova automatica no, o un emulatore lentissimo non finirebbe mai */
    if (menu_open || fast_forward || (!at_file[0] && mt.last && now - mt.last > 0.5)) { meter_reset(); mr.ready = false; return false; }
    if (at_file[0]) {
        at_step++;
        double wall = (double)(b - a) * 1000 / f;
        int s = at_step < 60 ? 0 : at_step < 120 ? 1 : at_step < 180 ? 2 : 3;
        if (at_step % 60 > 20) { at_why.page[s] += wall; at_why.pages[s]++; }   /* non mentre disegna la pagina nuova */
        if (at_measuring) { at_why.wall += wall; at_why.cpu += why_cpu; at_why.n++; }
        if (at_step == 300) { at_measuring = true; at_peak = 0; at_starved = 0; at_emu = at_emu_max = 0; meter_reset(); }
    }
    mt.last = now;
    if (!mt.t0) { mt.t0 = now; return false; }
    mt.frames++;
    mt.emu += emu;
    if (emu > mt.emu_max) mt.emu_max = emu;
    if (queued < frame_bytes) mt.starved++;
    double secs = now - mt.t0;
    if (secs < (at_file[0] ? 5 : 1.5)) return false;
    static bool warm;   /* il primo giro comprende il caricamento */
    mr.fps = mt.frames / secs; mr.target = fps; mr.emu = mt.emu / mt.frames; mr.emu_max = mt.emu_max;
    mr.load = mr.emu * fps / 10; mr.starved = mt.starved;
    if (warm) mr.total += mt.starved;
    mr.ready = warm || at_file[0];
    warm = true;
    meter_reset();
    if (!at_measuring) return false;
    FILE *o = fopen(at_file, "w");
    if (o) { fprintf(o, "%.2f %.2f %.2f %.2f %d %d %d %.0f %d %d\n", mr.fps, mr.target, mr.emu, mr.emu_max, mr.starved, audio_on ? at_peak : -1, at_colors,
        sp_seen.n ? sp_seen.khz / sp_seen.n / 1000 : 0, sp_seen.all ? sp_seen.fast * 100 / sp_seen.all : 0, sp_moved);
        double n = at_why.n ? at_why.n : 1;
        fprintf(o, "core %.1f ms, cpu %.1f, video %.1f, audio %.1f | pag.", at_why.wall / n, at_why.cpu / n, at_why.video / n, at_why.audio / n);
        for (int i = 0; i < 4; i++) fprintf(o, " %.1f", at_why.pages[i] ? at_why.page[i] / at_why.pages[i] : 0);
        fprintf(o, " | max %.0f | %dx%d%s", mr.emu_max, frame_w, frame_h, up_16 ? " 16 bit" : "");
        for (int i = 0, k = 0; i < ncopts && k < 6; i++) if (copts[i].nvals && strcmp(copts[i].value, copts[i].vals[0])) { const char *u = strchr(copts[i].key, '_'); fprintf(o, " | %s=%s", u ? u + 1 : copts[i].key, copts[i].value); k++; }
        fprintf(o, "\n");
        fclose(o); }
    return true;
}
