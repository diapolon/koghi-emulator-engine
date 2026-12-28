/* Atari Lynx: schermo di 160x102 punti; con caselle alte 6 ci stanno le 17 righe di tutte le altre macchine */
#include "test.h"
#include "gfx.h"
const char sys_name[] = "ATARI LYNX";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "A", "B", "OPT 1", "OPT 2", "PAUSE" };
const u8 count = 9; const u16 next = 256; const char next_text[] = "PAUSE: NEXT PAGE";
const char *const voices[] = { "SQUARE 1", "SQUARE 2", "SQUARE 3", "NOISE" };
const u8 nvoices = 4, nchan = 4, W = 20, H = 17, MW = 20, MH = 17;
#define R(a) (*(volatile u8 *)(a))
#define SCREEN 0xC038
static const u8 t[] = { 118, 105, 94, 88, 79, 70, 62, 59 };
static const u8 pal[] = { 0x00, 0x00, 0x0F, 0x00, 0x0F, 0x0F, 0x00, 0x0F, 0x07 };                   /* verde */
static const u8 pal2[] = { 0x40, 0x0F, 0x00, 0xF0, 0x0F, 0xF0, 0xFF, 0xFF, 0x77 };                  /* blu, rosso */
static const u8 rows[] = { 0, 1, 3, 5, 6, 7 };       /* le righe tenute dei disegni alti 8 */
static const u8 two[] = { 0x00, 0x07, 0x70, 0x77 };
static u8 i, b, r, col; static u8 *p; static const u8 *g;
void hw_init(void) {
    __asm__("sei");
    for (i = 0; i < 9; ++i) { R(0xFDA0 + i) = pal[i]; R(0xFDB0 + i) = pal2[i]; }
    R(0xFD94) = SCREEN & 0xFF; R(0xFD95) = SCREEN >> 8;
    R(0xFD50) = 0;
    R(0xFD09) |= 0x80; R(0xFD80) = 0xFF;
}
#pragma code-name(push, "LOWCODE")   /* il caricatore di cc65 vuole che questa parte ci sia */
void hw_vsync(void) { R(0xFD80) = 4; while (!(R(0xFD81) & 4)) ; }
#pragma code-name(pop)
void hw_screen(u8 on) { R(0xFD92) = 0x0D; on = 0; }
static void cell(u8 x, u8 y) { p = (u8 *)SCREEN + (u16)y * 480 + ((u16)x << 2); }
void hw_raw(u8 x, u8 y, u8 c) {
    if (y >= 17) return;
    cell(x, y); g = gfx + ((u16)c << 3);
    for (r = 0; r < 6; ++r) {
        b = c == '4' - 32 && r == 3 ? 0x7C : g[c > T_CHECK - 1 && c < T_BALL ? (r == 5 ? 7 : r) : rows[r]];
        p[0] = two[b >> 6]; p[1] = two[b >> 4 & 3]; p[2] = two[b >> 2 & 3]; p[3] = two[b & 3];
        p += 80;
    }
}
void hw_color(u8 x, u8 y, u8 c) { cell(x, y); col = (c + 1) * 17; for (r = 0; r < 6; ++r) { p[0] = p[1] = p[2] = p[3] = col; p += 80; } }
u16 hw_pad(void) {
    u8 a = R(0xFCB0);
    u16 v = (a >> 6 & 1) | (a >> 6 & 2) | (a >> 2 & 4) | (a >> 2 & 8) | (a & 1 ? 16 : 0) | (a & 2 ? 32 : 0) | (a & 8 ? 64 : 0) | (a & 4 ? 128 : 0);
    if (R(0xFCB1) & 1) v |= 256;
    return v;
}
void hw_voice(u8 v, u8 n) {
    p = (u8 *)0xFD20 + (v << 3);
    if (!n) { p[0] = 0; p[5] = 0; p[2] = 0; return; }
    p[5] = 0; p[0] = v == 3 ? 40 : 30;
    p[1] = v == 3 ? 0x89 : 0x01;          /* un solo contatto: onda quadra */
    p[3] = 0; p[7] = 0;
    p[4] = v == 3 ? t[(n - 1) & 7] >> 3 : t[(n - 1) & 7];
    p[5] = 0x1C;
}
/* il processore ridisegna una colonna di caselle a ogni fotogramma */
void hw_stress(u8 f) {
    static u8 y; col = f;
    for (y = 2; y < 17; ++y) hw_raw(col % 20, y, 33 + ((col + (y << 2)) & 31));
}
