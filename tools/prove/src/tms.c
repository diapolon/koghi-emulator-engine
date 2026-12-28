/* SG-1000 e ColecoVision: stesso chip video (TMS9918) e stesso chip sonoro, porte diverse */
#include "test.h"
#include "gfx.h"
#ifdef COLECO
const char sys_name[] = "COLECOVISION";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "YELLOW", "RED", "STAR", "HASH" };
const u8 count = 8; const u16 next = 64; const char next_text[] = "STAR: NEXT PAGE";
__sfr __at 0xBE VD;
__sfr __at 0xBF VC;
__sfr __at 0xFF PSG;
__sfr __at 0x80 KEYS;
__sfr __at 0xC0 STICK;
__sfr __at 0xFC PAD;
#else
const char sys_name[] = "SG-1000";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "1", "2" };
const u8 count = 6; const u16 next = 48; const char next_text[] = "1+2: NEXT PAGE";
__sfr __at 0xBE VD;
__sfr __at 0xBF VC;
__sfr __at 0x7F PSG;
__sfr __at 0xDC PAD;
#endif
const char *const voices[] = { "TONE 1", "TONE 2", "TONE 3", "NOISE" };
const u8 nvoices = 4, nchan = 4, W = 32, H = 24, MW = 32, MH = 24;
static const u16 t[] = { 427, 380, 338, 319, 284, 253, 225, 213 };
/* rosso verde blu giallo ciano magenta bianco grigio nella tavolozza fissa del chip */
static const u8 pal[] = { 6, 2, 4, 11, 7, 13, 15, 14 };
static const u8 regs[] = { 0x02, 0x80, 0x0E, 0xFF, 0x03, 0x76, 0x00, 0x01 };
static void addr(u16 a) { VC = a; VC = (a >> 8) | 0x40; }
static void reg(u8 r, u8 v) { VC = v; VC = 0x80 | r; }
void hw_init(void) {
    u8 k, i, r;
    for (k = 0; k < 8; ++k) reg(k, regs[k]);
    /* i disegni si ripetono in ognuno dei tre terzi dello schermo */
    for (k = 0; k < 3; ++k) {
        addr((u16)k << 11);
        for (i = 0; i < T_SOLID + 8; ++i) for (r = 0; r < 8; ++r) VD = i < T_COUNT ? gfx[((u16)i << 3) + r] : i < T_SOLID ? 0 : 0xFF;
        addr(0x2000 + ((u16)k << 11));
        for (i = 0; i < T_SOLID + 8; ++i) for (r = 0; r < 8; ++r) VD = i < T_SOLID ? 0xF1 : pal[i - T_SOLID] << 4 | 1;
    }
    addr(0x3B00); VD = 0xD0;
    PSG = 0x9F; PSG = 0xBF; PSG = 0xDF; PSG = 0xFF;
}
void hw_screen(u8 on) { hw_vsync(); reg(1, on ? 0xC0 : 0x80); addr(0x3B00); VD = 0xD0; }
void hw_vsync(void) { u8 a = VC; (void)a; while (!(VC & 0x80)) ; }
void hw_raw(u8 x, u8 y, u8 c) { if (y >= 24) return; addr(0x3800 + ((u16)y << 5) + x); VD = c; }
void hw_color(u8 x, u8 y, u8 c) { hw_raw(x + 6, y + 3, T_SOLID + c); }
u16 hw_pad(void) {
#ifdef COLECO
    u8 a, b, k;
    STICK = 0; a = ~PAD; KEYS = 0; b = ~PAD;
    k = ~b & 15;                          /* tastierino: un codice per tasto */
    return (a & 1) | (a >> 1 & 2) | (a >> 1 & 4) | (a << 2 & 8) | (a >> 2 & 16) | (b >> 1 & 32) | (k == 9 ? 64 : 0) | (k == 6 ? 128 : 0);
#else
    return ~PAD & 0x3F;
#endif
}
void hw_voice(u8 v, u8 n) {
    u8 c = v << 5; u16 f;
    if (!n) { PSG = 0x9F | c; return; }
    if (v == 3) { PSG = 0xE4 | (n & 3 ? 3 - (n & 3) : 0); PSG = 0xF4; return; }
    f = t[(n - 1) & 7];
    PSG = 0x80 | c | (f & 15); PSG = f >> 4; PSG = 0x94 | c;
}
/* questo chip non scorre: 32 palline in movimento */
void hw_stress(u8 f) {
    u8 i;
    addr(0x3B00);
    for (i = 0; i < 32; ++i) { VD = (u8)(f + (i << 2) + (i << 4)) % 184; VD = f + (i << 3); VD = T_BALL; VD = pal[i & 7]; }
}
