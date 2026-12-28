/* WonderSwan e WonderSwan Color (compilata con bcc, 8086) */
#include "test.h"
#include "gfx.h"
#ifdef COLOR
const char sys_name[] = "WONDERSWAN COLOR";
#else
const char sys_name[] = "WONDERSWAN";
#endif
const char *const names[] = { "X UP", "X DOWN", "X LEFT", "X RIGHT", "Y UP", "Y DOWN", "Y LEFT", "Y RIGHT", "A", "B", "START" };
const u8 count = 11; const u16 next = 1024; const char next_text[] = "START: NEXT PAGE";
const char *const voices[] = { "WAVE 1", "WAVE 2", "WAVE 3", "NOISE", "LEFT", "RIGHT" };
const u8 nvoices = 6, nchan = 4, W = 28, H = 18, MW = 32, MH = 32;
void out();                          /* ws.s: porta, valore */
int in();
#define MAP ((u16 *)0x1000)
#define WAVE ((u8 *)0x1800)
#define TILE ((u8 *)0x2000)
static const u16 t[] = { 367, 327, 291, 275, 245, 218, 194, 183 };
#ifdef COLOR
static const u16 pal[] = { 0xF00, 0x0F0, 0x00F, 0xFF0, 0x0FF, 0xF0F, 0xFFF, 0x888 };
#endif
void hw_init(void) {
    int i, r;
    out(0, 0);
    for (i = 0; i < T_SOLID * 8; ++i) TILE[i * 2] = TILE[i * 2 + 1] = i < T_COUNT * 8 ? gfx[i] : 0;
    for (; i < (T_SOLID + 1) * 8; ++i) TILE[i * 2] = TILE[i * 2 + 1] = 0xFF;
#ifdef COLOR
    out(0x60, 0x80);
    for (i = 0; i < 9; ++i) { ((u16 *)0xFE00)[i * 16] = 0x026; ((u16 *)0xFE00)[i * 16 + 3] = i ? pal[i - 1] : 0xFFF; }
#else
    /* otto grigi, dal chiaro allo scuro; ogni tavolozza usa il suo per il colore 3 */
    out(0x1C, 0x20); out(0x1D, 0x64); out(0x1E, 0xA8); out(0x1F, 0xFC);
    for (i = 0; i < 9; ++i) { out(0x20 + i * 2, 0); out(0x21 + i * 2, (i ? i - 1 : 7) << 4); }
#endif
    out(1, 0); out(7, 0x22); out(4, 0); out(6, 0);
    out(0x14, 1);
    for (i = 0; i < 64; ++i) { r = i & 15; WAVE[i] = i >> 4 == 1 ? (r < 8 ? r * 2 * 17 : (15 - r) * 2 * 17) : r < 8 ? 0xFF : 0; }
    out(0x8F, 0x60); out(0x90, 0); out(0x91, 0x0F);
    for (i = 0; i < 4; ++i) out(0x88 + i, 0);
    out(0x90, 0x0F);
}
void hw_vsync(void) { while (in(2) >= 144) ; while (in(2) < 144) ; }
void hw_screen(u8 on) { if (in(0)) hw_vsync(); out(0x10, 0); out(0x11, 0); out(0, on ? 1 : 0); }
void hw_raw(u8 x, u8 y, u8 c) { MAP[y * 32 + x] = c; }
void hw_color(u8 x, u8 y, u8 c) { MAP[y * 32 + x + 4] = T_SOLID | (c + 1) << 9; }
static u16 dir(v) int v; { return (v & 1) | (v >> 1 & 2) | (v >> 1 & 4) | (v << 2 & 8); }
u16 hw_pad(void) {
    u16 a, b, c;
    out(0xB5, 0x20); a = in(0xB5); a = in(0xB5);
    out(0xB5, 0x10); b = in(0xB5); b = in(0xB5);
    out(0xB5, 0x40); c = in(0xB5); c = in(0xB5);
    return dir(a & 15) | dir(b & 15) << 4 | (c & 4 ? 256 : 0) | (c & 8 ? 512 : 0) | (c & 2 ? 1024 : 0);
}
void hw_voice(u8 v, u8 n) {
    int ch = v > 3 ? 0 : v, f;
    if (!n) { out(0x88 + ch, 0); return; }
    f = 2048 - (v == 3 ? 40 >> (n & 3) : t[(n - 1) & 7]);
    out(0x80 + ch * 2, f & 255); out(0x81 + ch * 2, f >> 8);
    if (v == 3) out(0x8E, 0x18);
    out(0x90, v == 3 || in(0x90) & 0x80 ? 0x8F : 0x0F);
    out(0x88 + ch, v == 4 ? 0xA0 : v == 5 ? 0x0A : 0xAA);
}
void hw_stress(u8 f) { out(0x10, f); out(0x11, f); }
