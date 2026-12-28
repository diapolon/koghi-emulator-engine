#include "test.h"
#include "gfx.h"
#include "planar.h"
const char sys_name[] = "MEGA DRIVE";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "A", "B", "C", "START" };
const u8 count = 8; const u16 next = 128; const char next_text[] = "START: NEXT PAGE";
const char *const voices[] = { "FM 1", "FM 2", "FM 3", "PSG TONE", "PSG NOISE", "FM LEFT", "FM RIGHT" };
const u8 nvoices = 7, nchan = 5, W = 40, H = 28, MW = 64, MH = 32;
#define D (*(volatile u16 *)0xC00000)
#define C (*(volatile u16 *)0xC00004)
#define CL (*(volatile unsigned long *)0xC00004)
#define PSG (*(volatile u8 *)0xC00011)
#define P(a) (*(volatile u8 *)(0xA10000 + (a)))
#define YM(a) (*(volatile u8 *)(0xA04000 + (a)))
static const u16 t[] = { 427, 380, 338, 319, 284, 253, 225, 213 };
static const u16 fm[] = { 644, 723, 811, 859, 965, 1083, 1216, 1288 };
static const u16 regs[] = { 0x8004, 0x8134, 0x8230, 0x8300, 0x8407, 0x8578, 0x8700, 0x8AFF, 0x8B00, 0x8C81, 0x8D3F, 0x8F02, 0x9001, 0x9100, 0x9200 };
static const u16 pal[] = { 0x0622, 0x000E, 0x00E0, 0x0E00, 0x00EE, 0x0EE0, 0x0E0E, 0x0EEE, 0x0888 };
/* timbro FM: registro, valore, per i quattro operatori */
static const u8 patch[] = { 0x30,0x71, 0x34,0x0D, 0x38,0x33, 0x3C,0x01, 0x40,0x23, 0x44,0x2D, 0x48,0x26, 0x4C,0x08, 0x50,0x5F, 0x54,0x99, 0x58,0x5F, 0x5C,0x94,
    0x60,5, 0x64,5, 0x68,5, 0x6C,3, 0x70,0, 0x74,0, 0x78,0, 0x7C,0, 0x80,0x1F, 0x84,0x1F, 0x88,0x1F, 0x8C,0x2F, 0xB0,0x32 };
static void ym(u8 r, u8 v) {
    volatile int w;
    while (YM(0) & 0x80) ;
    YM(0) = r; for (w = 0; w < 2; ++w) ;
    YM(1) = v; for (w = 0; w < 4; ++w) ;
}
static void vram(unsigned long a) { CL = 0x40000000UL | ((a & 0x3FFF) << 16) | (a >> 14); }
void hw_init(void) {
    int i, r, b;
    if (P(1) & 15) *(volatile unsigned long *)0xA14000 = 0x53454741UL;
    for (i = 0; i < 15; ++i) C = regs[i];
    vram(0); for (i = 0; i < 32768; ++i) D = 0;
    vram(0);
    for (i = 0; i < TILES; ++i) for (r = 0; r < 8; ++r) for (b = 7; b > 0; b -= 4) {
        u16 v = 0; int k, p;
        for (k = 0; k < 4; ++k) { v <<= 4; for (p = 0; p < 4; ++p) v |= (plane(i, r, p) >> (b - k) & 1) << p; }
        D = v;
    }
    CL = 0xC0000000UL; for (i = 0; i < 9; ++i) D = pal[i];
    CL = 0x40000010UL; D = 0; D = 0;
    PSG = 0x9F; PSG = 0xBF; PSG = 0xDF; PSG = 0xFF;
    *(volatile u16 *)0xA11200 = 0x100; *(volatile u16 *)0xA11100 = 0x100;
    while (*(volatile u16 *)0xA11100 & 0x100) ;
    ym(0x22, 0); ym(0x27, 0); ym(0x2B, 0);
    for (b = 0; b < 3; ++b) { ym(0x28, b); for (i = 0; i < (int)sizeof patch; i += 2) ym(patch[i] + b, patch[i + 1]); ym(0xB4 + b, 0xC0); }
    P(9) = 0x40;
}
static void scroll(u16 x, u16 y) { vram(0xFC00); D = x; CL = 0x40000010UL; D = y; }
/* a schermo spento il segnale di ritorno verticale resta fisso: non si aspetta */
static u8 lit;
void hw_screen(u8 on) { if (lit) hw_vsync(); lit = on; scroll(0, 0); C = on ? 0x8174 : 0x8134; }
void hw_vsync(void) { while (C & 8) ; while (!(C & 8)) ; }
void hw_raw(u8 x, u8 y, u8 c) { vram(0xC000 + (y * 64 + x) * 2); D = c; }
void hw_color(u8 x, u8 y, u8 c) { hw_raw(x + 10, y + 5, T_SOLID + c); }
u16 hw_pad(void) {
    volatile int w; u8 a, b;
    P(3) = 0x40; for (w = 0; w < 4; ++w) ; a = ~P(3);    /* U D L R B C */
    P(3) = 0; for (w = 0; w < 4; ++w) ; b = ~P(3);       /* .. .. .. .. A START */
    P(3) = 0x40;
    return (a & 15) | (b & 16) | ((a & 16) << 1) | ((a & 32) << 1) | ((b & 32) << 2);
}
void hw_voice(u8 v, u8 n) {
    u8 ch = v > 4 ? 0 : v; u16 f = 0;
    if (n) f = (n - 1) & 7;
    if (ch == 3) { if (!n) { PSG = 0x9F; return; } f = t[f]; PSG = 0x80 | (f & 15); PSG = f >> 4; PSG = 0x94; return; }
    if (ch == 4) { if (n) PSG = 0xE4 | (n & 3 ? 3 - (n & 3) : 0); PSG = n ? 0xF4 : 0xFF; return; }
    ym(0x28, ch);
    if (!n) return;
    ym(0xB4 + ch, v == 5 ? 0x80 : v == 6 ? 0x40 : 0xC0);
    f = fm[f] | 4 << 11;
    ym(0xA4 + ch, f >> 8); ym(0xA0 + ch, f); ym(0x28, 0xF0 | ch);
}
void hw_stress(u8 f) { scroll(f, f); }
