#include "test.h"
const char sys_name[] = "ATARI 7800";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "1", "2", "SELECT", "PAUSE" };
const u8 count = 8; const u16 next = 128; const char next_text[] = "PAUSE: NEXT PAGE";
const char *const voices[] = { "SQUARE 1", "SQUARE 2" };   /* questo chip ha poche note: la scala e' approssimata */
const u8 nvoices = 2, nchan = 2, W = 40, H = 24, MW = 40, MH = 24;
#define R(a) (*(volatile u8 *)(a))
/* memoria video: mappa dei caratteri, liste di disegno delle 24 righe, elenco delle righe */
#define MAP ((u8 *)0x2200)
#define DL ((u8 *)0x25C0)
#define DLL ((u8 *)0x26E0)
static const u8 t[] = { 19, 17, 15, 14, 12, 11, 10, 9 };
static const u8 pal[] = { 0x44, 0xC8, 0x86, 0x1C, 0xAA, 0x68, 0x0F, 0x08 };
static u8 cdl[4][52];
static u8 i, k;
static u8 *p;
static void rows(void) {
    p = DLL; for (i = 0; i < 3; ++i) { *p++ = 7; *p++ = 0x27; *p++ = 0xF0; }
    for (i = 0; i < 24; ++i) { u16 a = (u16)DL + i * 12; *p++ = 7; *p++ = a >> 8; *p++ = a; }
    for (i = 0; i < 6; ++i) { *p++ = 7; *p++ = 0x27; *p++ = 0xF0; }
}
static u8 *part(u8 *d, u16 a, u8 w, u8 c, u8 x) { d[0] = a; d[1] = 0x60; d[2] = a >> 8; d[3] = c << 5 | ((0 - w) & 31); d[4] = x << 2; return d + 5; }
void hw_init(void) {
    R(0x3C) = 0x60; R(0x20) = 0x00;
    for (i = 0; i < 8; ++i) { R(0x22 + (i << 2)) = pal[i]; }
    R(0x27F0) = 0; R(0x27F1) = 0;
    for (i = 0; i < 24; ++i) { u16 a = (u16)MAP + i * 40; p = DL + i * 12; p = part(p, a, 20, 6, 0); p = part(p, a + 20, 20, 6, 20); p[0] = p[1] = 0; }
    rows();
    R(0x34) = 0xF0;                       /* caratteri */
    R(0x2C) = (u16)DLL >> 8; R(0x30) = (u16)DLL;
    R(0x15) = 12; R(0x16) = 12; R(0x19) = 0; R(0x1A) = 0;
    R(0x281) = 0; R(0x283) = 0x14; R(0x282) = 0;   /* due pulsanti separati */
}
void hw_vsync(void) { while (R(0x28) & 0x80) ; while (!(R(0x28) & 0x80)) ; }
void hw_screen(u8 on) { hw_vsync(); if (!on) rows(); R(0x3C) = on ? 0x43 : 0x60; R(0x20) = 0; }
void hw_raw(u8 x, u8 y, u8 c) { MAP[(u16)y * 40 + x] = c; }
/* il colore sta nella lista della riga: le righe colorate ne hanno una piu' lunga */
void hw_color(u8 x, u8 y, u8 c) {
    u8 row = y - 4; u16 a = (u16)MAP + (u16)(y + 3) * 40;
    hw_raw(x + 10, y + 3, T_SOLID);
    if (x != 2 || row > 3) return;
    p = part(cdl[row], a, 12, 6, 0);
    for (k = 0; k < 8; ++k) p = part(p, a + 12 + (k << 1), 2, k, 12 + (k << 1));
    p = part(p, a + 28, 12, 6, 28); p[0] = p[1] = 0;
    p = DLL + (3 + y + 3) * 3; p[1] = (u16)cdl[row] >> 8; p[2] = (u16)cdl[row];
    c = 0;
}
u16 hw_pad(void) {
    u8 a = ~R(0x280), b = ~R(0x282), r;
    r = (a >> 4 & 3) | (a >> 4 & 4) | (a >> 4 & 8);
    if (R(0x09) & 0x80) r |= 16;
    if (R(0x08) & 0x80) r |= 32;
    if (b & 2) r |= 64;
    if (b & 8) r |= 128;
    return r;
}
void hw_voice(u8 v, u8 n) {
    if (!n) { R(0x19 + v) = 0; return; }
    R(0x17 + v) = t[(n - 1) & 7]; R(0x19 + v) = 10;
}
/* ogni riga scorre per conto suo */
void hw_stress(u8 f) { p = DL; for (i = 0; i < 24; ++i) { k = (i & 1 ? f : 0 - f) & 7; p[4] = k; p[9] = 80 + k; p += 12; } }
