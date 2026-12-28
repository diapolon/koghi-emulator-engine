#include "test.h"
#include "gfx.h"
#include "planar.h"
#ifdef GG
const char sys_name[] = "GAME GEAR";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "1", "2", "START" };
const u8 count = 7; const u16 next = 64; const char next_text[] = "START: NEXT PAGE";
const char *const voices[] = { "TONE 1", "TONE 2", "TONE 3", "NOISE", "LEFT", "RIGHT" };
const u8 nvoices = 6, nchan = 4, W = 20, H = 18;
#define EX 6
#define EY 3
static const u16 pal[] = { 0x643, 0x00F, 0x0F0, 0xF00, 0x0FF, 0xFF0, 0xF0F, 0xFFF, 0x888 };
#else
const char sys_name[] = "MASTER SYSTEM";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "1", "2" };
const u8 count = 6; const u16 next = 48; const char next_text[] = "1+2: NEXT PAGE";
const char *const voices[] = { "TONE 1", "TONE 2", "TONE 3", "NOISE" };
const u8 nvoices = 4, nchan = 4, W = 32, H = 24;
#define EX 0
#define EY 0
static const u8 pal[] = { 0x10, 0x03, 0x0C, 0x30, 0x0F, 0x3C, 0x33, 0x3F, 0x2A };
#endif
const u8 MW = 32, MH = 28;
__sfr __at 0x00 GGP;
__sfr __at 0x06 GGS;
__sfr __at 0x7F PSG;
__sfr __at 0xBE VD;
__sfr __at 0xBF VC;
__sfr __at 0xDC PAD;
static const u16 t[] = { 427, 380, 338, 319, 284, 253, 225, 213 };
static const u8 regs[] = { 0x04, 0x80, 0xFF, 0xFF, 0xFF, 0xFF, 0xFB, 0, 0, 0, 0xFF };
static void addr(u16 a, u8 c) { VC = a; VC = (a >> 8) | c; }
static void reg(u8 r, u8 v) { VC = v; VC = 0x80 | r; }
void hw_init(void) {
    u8 k, i, r;
    for (k = 0; k < 11; ++k) reg(k, regs[k]);
    addr(0, 0x40);
    for (i = 0; i < TILES; ++i) for (r = 0; r < 8; ++r) for (k = 0; k < 4; ++k) VD = plane(i, r, k);
    addr(0x3F00, 0x40); VD = 0xD0;
    addr(0, 0xC0);
#ifdef GG
    for (k = 0; k < 9; ++k) { VD = pal[k]; VD = pal[k] >> 8; }
    GGS = 0xFF;
#else
    for (k = 0; k < 9; ++k) VD = pal[k];
#endif
    PSG = 0x9F; PSG = 0xBF; PSG = 0xDF; PSG = 0xFF;
}
void hw_screen(u8 on) { hw_vsync(); reg(1, on ? 0xC0 : 0x80); reg(8, 0); reg(9, 0); }
void hw_vsync(void) { u8 a = VC; (void)a; while (!(VC & 0x80)) ; }
void hw_raw(u8 x, u8 y, u8 c) {
    x += EX; y += EY;
    x &= 31; if (y >= 28) y -= 28;
    addr(0x3800 + (((u16)y << 5) + x) * 2, 0x40); VD = c; VD = 0;
}
#ifdef GG
void hw_color(u8 x, u8 y, u8 c) { hw_raw(x, y, T_SOLID + c); }
#else
void hw_color(u8 x, u8 y, u8 c) { hw_raw(x + 6, y + 3, T_SOLID + c); }
#endif
u16 hw_pad(void) {
    u8 a = ~PAD & 0x3F;                   /* U D L R 1 2 */
#ifdef GG
    if (!(GGP & 0x80)) a |= 0x40;
#endif
    return a;
}
void hw_voice(u8 v, u8 n) {
    u8 c = v > 3 ? 0 : v << 5; u16 f;
#ifdef GG
    GGS = v == 4 ? 0xF0 : v == 5 ? 0x0F : 0xFF;
#endif
    if (!n) { PSG = 0x9F | c; return; }
    if (v == 3) { PSG = 0xE4 | (n & 3 ? 3 - (n & 3) : 0); PSG = 0xF4; return; }
    f = t[(n - 1) & 7];
    PSG = 0x80 | c | (f & 15); PSG = f >> 4; PSG = 0x94 | c;
}
void hw_stress(u8 f) { reg(8, f); reg(9, f % 224); }
