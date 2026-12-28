/* ZX Spectrum 128: schermo a punti con un colore per casella, AY-3-8912 e altoparlante pilotato dal processore */
#include "test.h"
#include "gfx.h"
const char sys_name[] = "ZX SPECTRUM";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "FIRE", "SPACE", "ENTER", "KEY A", "CAPS", "SYMBOL" };
const u8 count = 10; const u16 next = 32; const char next_text[] = "SPACE: NEXT PAGE";
const char *const voices[] = { "TONE 1", "TONE 2", "TONE 3", "NOISE", "SPEAKER" };
const u8 nvoices = 5, nchan = 3, W = 32, H = 24, MW = 32, MH = 24;
__sfr __banked __at 0xFFFD AYR;
__sfr __banked __at 0xBFFD AYW;
__sfr __at 0x1F JOY;
__sfr __at 0xFE BORDER;
__sfr __banked __at 0x7FFE KB_SPACE;
__sfr __banked __at 0xBFFE KB_ENTER;
__sfr __banked __at 0xFDFE KB_A;
__sfr __banked __at 0xFEFE KB_CAPS;
static const u16 t[] = { 424, 377, 336, 317, 283, 252, 224, 212 };
static const u8 half[] = { 238, 212, 189, 178, 159, 142, 126, 119 };   /* giri di attesa per mezza onda dell'altoparlante */
static const u8 pal[] = { 0x42, 0x44, 0x41, 0x46, 0x45, 0x43, 0x47, 0x07 };
volatile u8 tick; u8 beep;                 /* tick: lo alza l'interruzione, 50 volte al secondo (zxcrt.s) */
static void ay(u8 r, u8 v) { AYR = r; AYW = v; }
void speaker(void);
void hw_init(void) {
    u16 a;
    for (a = 0; a < 6144; ++a) ((u8 *)0x4000)[a] = 0;
    for (a = 0; a < 768; ++a) ((u8 *)0x5800)[a] = 0x47;
    beep = 0; BORDER = 0;
    ay(7, 0x38); ay(8, 0); ay(9, 0); ay(10, 0);
}
void hw_screen(u8 on) { u16 a; on; if (!on) for (a = 0; a < 768; ++a) ((u8 *)0x5800)[a] = 0x47; }
void hw_vsync(void) { tick = 0; if (beep) speaker(); else while (!tick) ; }
static void cell(u8 x, u8 y, const u8 *g) { u8 *p = (u8 *)(0x4000 | (u16)(y & 0x18) << 8 | (y & 7) << 5 | x); u8 r; for (r = 0; r < 8; ++r) { *p = *g; ++g; p += 256; } }
static const u8 full[] = { 255, 255, 255, 255, 255, 255, 255, 255 };
void hw_raw(u8 x, u8 y, u8 c) { if (y < 24) cell(x, y, c >= T_SOLID ? full : gfx + ((u16)c << 3)); }
void hw_color(u8 x, u8 y, u8 c) { x += 6; y += 3; cell(x, y, full); ((u8 *)0x5800)[((u16)y << 5) + x] = pal[c]; }
u16 hw_pad(void) {
    u8 j = JOY, a = ~KB_SPACE;
    u16 v = (j >> 3 & 1) | (j >> 1 & 2) | (j << 1 & 4) | (j << 3 & 8) | (j & 16);
    if (a & 1) v |= 32;
    if (a & 2) v |= 512;
    if (~KB_ENTER & 1) v |= 64;
    if (~KB_A & 1) v |= 128;
    if (~KB_CAPS & 1) v |= 256;
    return v;
}
void hw_voice(u8 v, u8 n) {
    u8 c = v == 3 ? 2 : v; u16 f;
    if (v == 4) { beep = n ? half[(n - 1) & 7] : 0; return; }
    if (!n) { ay(8 + c, 0); return; }
    if (v == 3) { ay(6, 31 - (n << 1)); ay(7, 0x1C); ay(10, 12); return; }
    f = t[(n - 1) & 7];
    ay(7, 0x38); ay(c << 1, f); ay((c << 1) + 1, f >> 8); ay(8 + c, 12);
}
/* niente scorrimento nel chip: ventiquattro caselle ridisegnate a ogni fotogramma, che cambiano colore */
void hw_stress(u8 f) {
    u8 i, x;
    for (i = 2; i < 24; ++i) { x = (f + (i << 2)) & 31; cell(x, i, gfx + ((u16)(33 + ((f + i) & 31)) << 3)); ((u8 *)0x5800)[((u16)i << 5) + x] = pal[(f + i) & 7]; }
}
