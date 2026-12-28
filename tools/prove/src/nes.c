#include "test.h"
#include "gfx.h"
const char sys_name[] = "NES";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "B", "A", "SELECT", "START" };
const u8 count = 8; const u16 next = 128; const char next_text[] = "START: NEXT PAGE";
const char *const voices[] = { "PULSE 1", "PULSE 2", "TRIANGLE", "NOISE" };
const u8 nvoices = 4, nchan = 4, W = 32, H = 28, MW = 32, MH = 30;
#define R(a) (*(volatile u8 *)(a))
static const u16 t[] = { 427, 380, 338, 319, 284, 253, 225, 213 };
static const u8 pals[] = { 0x01, 0x16, 0x2A, 0x30, 0x01, 0x12, 0x28, 0x30, 0x01, 0x2C, 0x24, 0x30, 0x01, 0x10, 0x10, 0x30 };
static const u8 cp[] = { 0, 0, 1, 1, 2, 2, 0, 3 }, cc[] = { 1, 2, 1, 2, 1, 2, 3, 1 };
static u8 at[64], sx, sy, dark;
static void addr(u16 a) { R(0x2006) = a >> 8; R(0x2006) = a; }
static void home(void) { R(0x2005) = sx; R(0x2005) = sy; R(0x2000) = 0; }
void hw_init(void) {
    u16 i; u8 p, r;
    addr(0);
    for (i = 0; i < T_COUNT * 8; i += 8) for (p = 0; p < 2; ++p) for (r = 0; r < 8; ++r) R(0x2007) = gfx[i + r];
    addr(T_SOLID * 16);
    for (i = 1; i < 4; ++i) for (p = 0; p < 2; ++p) for (r = 0; r < 8; ++r) R(0x2007) = (i >> p) & 1 ? 0xFF : 0;
    addr(0x3F00); for (i = 0; i < 16; ++i) R(0x2007) = pals[i];
    R(0x4015) = 15; R(0x4001) = 8; R(0x4005) = 8;
}
void hw_screen(u8 on) {
    u8 i;
    dark = !on;
    if (on) { hw_vsync(); addr(0x23C0); for (i = 0; i < 64; ++i) R(0x2007) = at[i]; addr(0x2BC0); for (i = 0; i < 64; ++i) R(0x2007) = at[i]; sx = sy = 0; home(); hw_vsync(); R(0x2001) = 0x0A; home(); }
    else { hw_vsync(); R(0x2001) = 0; for (i = 0; i < 64; ++i) at[i] = 0; }
}
void hw_vsync(void) { u8 a = R(0x2002); while (!(R(0x2002) & 0x80)) ; }
void hw_raw(u8 x, u8 y, u8 c) {
    u16 a;
    if (++y == 30) y = 0;         /* le 8 righe in alto e in basso i televisori le tagliavano, e il core pure */
    a = 0x2000 + ((u16)y << 5) + x;
    addr(a); R(0x2007) = c;
    if (dark) { addr(a + 0x800); R(0x2007) = c; }     /* seconda mappa, per lo scorrimento in verticale */
    home();
}
void hw_color(u8 x, u8 y, u8 c) {
    u8 s;
    x += 6; y += 6;
    s = ((y & 2) << 1) | (x & 2);
    at[((y >> 2) << 3) | (x >> 2)] |= cp[c] << s;
    hw_raw(x, y - 1, T_SOLID + cc[c] - 1);
}
u16 hw_pad(void) {
    u8 i, b = 0;
    R(0x4016) = 1; R(0x4016) = 0;
    for (i = 0; i < 8; ++i) b = (b << 1) | (R(0x4016) & 1);   /* A B SEL START U D L R */
    b = ((b >> 3) & 1) | ((b >> 1) & 2) | ((b << 1) & 4) | ((b << 3) & 8) | ((b >> 2) & 16) | ((b >> 2) & 32) | ((b << 1) & 64) | ((b << 3) & 128);
    return b;
}
void hw_voice(u8 v, u8 n) {
    u16 p = n ? t[(n - 1) & 7] : 0;
    if (v == 2) { R(0x4008) = n ? 0xFF : 0x80; p >>= 1; R(0x400A) = p; R(0x400B) = p >> 8; return; }
    if (v == 3) { R(0x400C) = n ? 0x3A : 0x30; R(0x400E) = 12 - n; R(0x400F) = 0; return; }
    v <<= 2;
    R(0x4000 + v) = n ? 0xB8 : 0x30;
    if (n) { R(0x4002 + v) = p; R(0x4003 + v) = p >> 8; }
}
void hw_stress(u8 f) { sx = f; sy = f % 240; home(); }
