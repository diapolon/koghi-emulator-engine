#include "test.h"
#include "gfx.h"
#include "planar.h"
const char sys_name[] = "PC ENGINE";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "II", "I", "SELECT", "RUN" };
const u8 count = 8; const u16 next = 128; const char next_text[] = "RUN: NEXT PAGE";
const char *const voices[] = { "WAVE 1", "WAVE 2", "NOISE", "LEFT", "RIGHT" };
const u8 nvoices = 5, nchan = 3, W = 32, H = 28, MW = 32, MH = 32;
#define R(a) (*(volatile u8 *)(a))
/* chip video: si ripete ogni 4 indirizzi; sotto 256 il compilatore userebbe la pagina zero, che qui e' RAM */
#define VS R(0x0200)
#define VL R(0x0202)
#define VH R(0x0203)
static const u16 t[] = { 427, 380, 338, 319, 284, 253, 225, 213 };
static const u16 pal[] = { 0x4A, 0x38, 0x1C0, 0x07, 0x1F8, 0x1C7, 0x3F, 0x1FF, 0x124 };   /* GGGRRRBBB */
static const u8 regs[] = { 5, 0, 0, 6, 0, 0, 7, 0, 0, 8, 0, 0, 9, 0, 0, 10, 2, 2, 11, 31, 4, 12, 2, 15, 13, 223, 0, 14, 3, 0, 15, 0, 0 };
static u8 d;
static void reg(u8 r, u16 a) { VS = r; VL = a; VH = a >> 8; }
void hw_init(void) {
    u8 i, r, p;
    for (i = 0; i < sizeof regs; i += 3) { VS = regs[i]; VL = regs[i + 1]; VH = regs[i + 2]; }
    R(0x0400) = 0;
    R(0x0402) = 0; R(0x0403) = 0; for (i = 0; i < 9; ++i) { R(0x0404) = pal[i]; R(0x0405) = pal[i] >> 8; }
    R(0x0402) = 0; R(0x0403) = 1; R(0x0404) = 0; R(0x0405) = 0;
    reg(0, 0x1000); VS = 2;
    for (i = 0; i < TILES; ++i) for (p = 0; p < 4; p += 2) for (r = 0; r < 8; ++r) { VL = plane(i, r, p); VH = plane(i, r, p + 1); }
    R(0x0801) = 0xFF;
    for (i = 0; i < 6; ++i) {
        R(0x0800) = i; R(0x0807) = 0; R(0x0804) = 0x40; R(0x0804) = 0;
        for (r = 0; r < 32; ++r) R(0x0806) = i ? r : r < 16 ? 24 : 8;
        R(0x0805) = 0xFF;
    }
}
static u8 lit;
void hw_screen(u8 on) { if (on) { reg(7, 0); reg(8, 0); reg(5, 0x88); } else { if (lit) hw_vsync(); reg(5, 0x08); } lit = on; }
/* leggere lo stato lo azzera; il bit c'e' solo se l'interruzione verticale e' accesa nel registro 5 */
void hw_vsync(void) { d = VS; while (!(VS & 0x20)) ; }
void hw_raw(u8 x, u8 y, u8 c) { reg(0, ((u16)y << 5) + x); VS = 2; VL = c; VH = 1; }
void hw_color(u8 x, u8 y, u8 c) { hw_raw(x + 6, y + 5, T_SOLID + c); }
u16 hw_pad(void) {
    u8 a, b;
    R(0x1000) = 1; for (d = 0; d < 4; ++d) ;
    R(0x1000) = 3; for (d = 0; d < 4; ++d) ;
    R(0x1000) = 1; for (d = 0; d < 4; ++d) ;
    a = ~R(0x1000);                       /* U R D L */
    R(0x1000) = 0; for (d = 0; d < 4; ++d) ;
    b = ~R(0x1000);                       /* I II SEL RUN */
    b = (a & 1) | ((a >> 1) & 2) | ((a >> 1) & 4) | ((a << 2) & 8) | ((b << 3) & 16) | ((b << 5) & 32) | ((b << 4) & 64) | ((b << 4) & 128);
    return b;
}
void hw_voice(u8 v, u8 n) {
    u8 pan = v == 3 ? 0xF0 : v == 4 ? 0x0F : 0xFF, ch = v == 2 ? 4 : v > 2 ? 0 : v;
    R(0x0800) = ch;
    if (!n) { R(0x0804) = 0x80; if (ch == 4) R(0x0807) = 0; return; }
    if (ch == 4) R(0x0807) = 0x80 | (20 + n);
    R(0x0805) = pan;
    n = (n - 1) & 7;
    R(0x0802) = t[n]; R(0x0803) = t[n] >> 8; R(0x0804) = 0x9A;
}
void hw_stress(u8 f) { reg(7, f); reg(8, f); }
