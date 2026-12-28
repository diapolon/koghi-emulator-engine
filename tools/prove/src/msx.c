/* MSX: stesso chip video di SG-1000 e ColecoVision, altre porte; chip sonoro AY-3-8910; joystick e tastiera */
#include "test.h"
#include "gfx.h"
const char sys_name[] = "MSX";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "FIRE 1", "FIRE 2", "SPACE", "RETURN", "KEY A", "SHIFT", "F1" };
const u8 count = 11; const u16 next = 64; const char next_text[] = "SPACE: NEXT PAGE";
const char *const voices[] = { "TONE 1", "TONE 2", "TONE 3", "NOISE" };
const u8 nvoices = 4, nchan = 3, W = 32, H = 24, MW = 32, MH = 24;
__sfr __at 0x98 VD;
__sfr __at 0x99 VC;
__sfr __at 0xA0 AYR;
__sfr __at 0xA1 AYW;
__sfr __at 0xA2 AYI;
__sfr __at 0xA9 KEYS;
__sfr __at 0xAA ROW;
static const u16 t[] = { 427, 380, 338, 319, 284, 253, 225, 213 };
static const u8 pal[] = { 6, 2, 4, 11, 7, 13, 15, 14 };
static const u8 regs[] = { 0x02, 0x80, 0x0E, 0xFF, 0x03, 0x76, 0x00, 0x01 };
static void addr(u16 a) { VC = a; VC = (a >> 8) | 0x40; }
static void reg(u8 r, u8 v) { VC = v; VC = 0x80 | r; }
static void ay(u8 r, u8 v) { AYR = r; AYW = v; }
static u8 row(u8 r) { ROW = ROW & 0xF0 | r; return ~KEYS; }
void hw_init(void) {
    u8 k, i, r;
    for (k = 0; k < 8; ++k) reg(k, regs[k]);
    for (k = 0; k < 3; ++k) {
        addr((u16)k << 11);
        for (i = 0; i < T_SOLID + 8; ++i) for (r = 0; r < 8; ++r) VD = i < T_COUNT ? gfx[((u16)i << 3) + r] : i < T_SOLID ? 0 : 0xFF;
        addr(0x2000 + ((u16)k << 11));
        for (i = 0; i < T_SOLID + 8; ++i) for (r = 0; r < 8; ++r) VD = i < T_SOLID ? 0xF1 : pal[i - T_SOLID] << 4 | 1;
    }
    addr(0x3B00); VD = 0xD0;
    ay(7, 0xB8); ay(8, 0); ay(9, 0); ay(10, 0);
}
void hw_screen(u8 on) { hw_vsync(); reg(1, on ? 0xC0 : 0x80); addr(0x3B00); VD = 0xD0; }
void hw_vsync(void) { u8 a = VC; (void)a; while (!(VC & 0x80)) ; }
void hw_raw(u8 x, u8 y, u8 c) { if (y >= 24) return; addr(0x3800 + ((u16)y << 5) + x); VD = c; }
void hw_color(u8 x, u8 y, u8 c) { hw_raw(x + 6, y + 3, T_SOLID + c); }
u16 hw_pad(void) {
    u16 v; u8 a;
    AYR = 15; AYW = 0x0F;                 /* joystick 1 */
    AYR = 14; v = ~AYI & 0x3F;
    if (row(8) & 1) v |= 64;
    a = row(7); if (a & 0x80) v |= 128;
    a = row(2); if (a & 0x40) v |= 256;
    a = row(6); if (a & 1) v |= 512;
    if (a & 0x20) v |= 1024;
    return v;
}
void hw_voice(u8 v, u8 n) {
    u8 c = v == 3 ? 2 : v; u16 f;
    if (!n) { ay(8 + c, 0); return; }
    if (v == 3) { ay(6, 31 - (n << 1)); ay(7, 0x9C); ay(10, 12); return; }
    f = t[(n - 1) & 7];
    ay(7, 0xB8); ay(c << 1, f); ay((c << 1) + 1, f >> 8); ay(8 + c, 12);
}
void hw_stress(u8 f) {
    u8 i;
    addr(0x3B00);
    for (i = 0; i < 32; ++i) { VD = (u8)(f + (i << 2) + (i << 4)) % 184; VD = f + (i << 3); VD = T_BALL; VD = pal[i & 7]; }
}
