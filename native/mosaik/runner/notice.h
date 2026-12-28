/* Koghi Emulator Engine: gli avvisi che il core chiede di mostrare. MAME 2003-Plus ci mette quelli di avvio, che la sua
   licenza vuole visibili; agli altri core non servono. Incluso da runner.c solo su Android. */
static char nt_text[600];
static double nt_until;
static void notice_set(const char *s) {
    if (strcmp(core_id, "mame2003_plus") || !s || !*s) return;
    snprintf(nt_text, sizeof nt_text, "%s", s);
    nt_until = UI.t + 6;
}
static void notice_draw(void) {
    if (!nt_text[0] || UI.t > nt_until || menu_open) return;
    char line[12][200]; int n = 0, fh = TTF_FontHeight(UI.f_small), pad = M(0.015f), max = UI.w - 4 * pad;
    line[0][0] = 0;
    for (const char *s = nt_text; *s && n < 12; ) {
        size_t w = strcspn(s, " \n");
        char t[260];
        snprintf(t, sizeof t, "%s%s%.*s", line[n], line[n][0] ? " " : "", (int)(w > 50 ? 50 : w), s);
        if (line[n][0] && ui_text_w(UI.f_small, t) > max) { if (++n == 12) break; snprintf(line[n], 200, "%.*s", (int)(w > 50 ? 50 : w), s); }
        else snprintf(line[n], 200, "%.199s", t);
        s += w;
        while (*s == ' ' || *s == '\n') { if (*s == '\n' && line[n][0] && n < 11) line[++n][0] = 0; s++; }
    }
    if (n > 11) n = 11;
    if (!line[n][0] && n) n--;
    int h = (n + 1) * fh + 2 * pad;
    ui_rect(0, UI.h - h, UI.w, h, rgba(0, 0, 0, 215));
    for (int i = 0; i <= n; i++) ui_text(UI.f_small, line[i], 2 * pad, UI.h - h + pad + i * fh, rgba(255, 255, 255, 235), ALIGN_LEFT);
}
