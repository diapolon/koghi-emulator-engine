/* Koghi Emulator Engine: su quali processori gira il gioco. Incluso da runner.c solo su Android.
   I telefoni hanno core veloci e core lenti, e Android a volte lascia un gioco su quelli lenti: se il carico sale, tutto il processo
   passa sui veloci e ci resta. */
#include <sched.h>
#include <dirent.h>
#include <sys/resource.h>
#define SP_MAX 32
static int sp_n, sp_top, sp_khz[SP_MAX];   /* core, frequenza massima del piu' veloce, frequenza massima di ognuno */
static bool sp_mixed, sp_moved, sp_init;
static struct { double emu; int frames; } sp;
static struct { double khz; int n, fast, all; } sp_seen;   /* per la prova: frequenza vera e quanto si sta sui veloci */

static int sp_read(int cpu, const char *what) {
    char p[96]; int v = -1;
    snprintf(p, sizeof p, "/sys/devices/system/cpu/cpu%d/%s", cpu, what);
    FILE *f = fopen(p, "r");
    if (f) { if (fscanf(f, "%d", &v) != 1) v = -1; fclose(f); }
    return v;
}
static void sp_start(void) {
    sp_init = true;
    sp_n = (int)sysconf(_SC_NPROCESSORS_CONF);
    if (sp_n > SP_MAX) sp_n = SP_MAX;
    /* la capacita' distingue anche core diversi con la stessa frequenza; se non si legge si usa la frequenza */
    for (int pass = 0; pass < 2; pass++) {
        int lo = 1 << 30; bool ok = true;
        sp_top = 0;
        for (int i = 0; i < sp_n; i++) {
            sp_khz[i] = sp_read(i, pass ? "cpufreq/cpuinfo_max_freq" : "cpu_capacity");
            if (sp_khz[i] <= 0) ok = false;
            if (sp_khz[i] > sp_top) sp_top = sp_khz[i];
            if (sp_khz[i] < lo) lo = sp_khz[i];
        }
        sp_mixed = ok && lo * 10 < sp_top * 9;
        if (sp_mixed) return;
    }
}
/* un core solo in cima (i telefoni "1+3+4") non basta per tutti i thread: contano come veloci anche quelli di mezzo */
static bool sp_fast(int c) {
    int same = 0;
    for (int i = 0; i < sp_n; i++) same += sp_khz[i] == sp_top;
    if (same > 1) return sp_khz[c] == sp_top;
    int low = 1 << 30;
    for (int i = 0; i < sp_n; i++) if (sp_khz[i] < low) low = sp_khz[i];
    return sp_khz[c] > low;
}
static void sp_move(void) {
    static int tries;
    if (sp_moved && ++tries > 20) return;   /* Android non lo permette: si resta come prima */
    sp_moved = true;
    cpu_set_t s; CPU_ZERO(&s);
    for (int i = 0; i < sp_n; i++) if (sp_fast(i)) CPU_SET(i, &s);
    int done = 0, all = 0;
    DIR *d = opendir("/proc/self/task");
    for (struct dirent *e; d && (e = readdir(d)); ) if (e->d_name[0] != '.') { all++; done += !sched_setaffinity(atoi(e->d_name), sizeof s, &s); }
    if (d) closedir(d);
    ui_log("carico alto: %d thread su %d spostati sui core veloci", done, all);
}
static void speed_frame(double emu, double fps, bool idle) {
    if (!sp_init) { sp_start(); setpriority(PRIO_PROCESS, 0, -8); }   /* come i thread che disegnano lo schermo */
    if (!idle && at_measuring) {
        int c = sched_getcpu();
        if (c >= 0 && c < sp_n) {
            sp_seen.all++; sp_seen.fast += !sp_mixed || sp_fast(c);
            if (sp_seen.all % 20 == 1) { int k = sp_read(c, "cpufreq/scaling_cur_freq"); if (k > 0) { sp_seen.khz += k; sp_seen.n++; } }
        }
    }
    if (!sp_mixed || idle) { sp.emu = sp.frames = 0; return; }
    sp.emu += emu;
    if (++sp.frames < 40) return;
    int c = sched_getcpu();
    /* piu' del 35% del tempo di un fotogramma; dopo un giro in secondo piano Android puo' averlo rimesso sui lenti */
    if (sp.emu / sp.frames * fps > 350 && (!sp_moved || c >= 0 && c < sp_n && !sp_fast(c))) sp_move();
    sp.emu = sp.frames = 0;
}
