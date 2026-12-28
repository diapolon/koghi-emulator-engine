/* Il 65816 parte in emulazione 6502 e ci resta: basta cc65. */
#include "test.h"
#include "gfx.h"
#include "planar.h"
const char sys_name[] = "SUPER NINTENDO";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "B", "A", "Y", "X", "L", "R", "SELECT", "START" };
const u8 count = 12; const u16 next = 2048; const char next_text[] = "START: NEXT PAGE";
const char *const voices[] = { "VOICE 1", "VOICE 2", "VOICE 3", "NOISE", "LEFT", "RIGHT" };
const u8 nvoices = 6, nchan = 4, W = 32, H = 28, MW = 32, MH = 32;
#define R(a) (*(volatile u8 *)(a))
static const u16 t[] = { 536, 602, 676, 716, 803, 901, 1012, 1072, 1203, 1351, 1432, 1607 };
static const u16 pal[] = { 0x3464, 0x001F, 0x03E0, 0x7C00, 0x03FF, 0x7FE0, 0x7C1F, 0x7FFF, 0x4210 };
/* SPC700: riceve coppie registro, valore e le scrive nel DSP. In coda, indice e campione di un'onda quadra. */
static const u8 spc[] = { 0xE4,0xF4,0xC4,0x00, 0xE4,0xF4,0x64,0x00,0xF0,0xFA,0xC4,0x00,0xFA,0xF5,0xF2,0xFA,0xF6,0xF3,0xFA,0x00,0xF4,0x2F,0xED };
static const u8 smp[] = { 0x10,0x03,0x10,0x03,0,0,0,0,0,0,0,0,0,0,0,0, 0xB3,0x77,0x77,0x77,0x77,0x88,0x88,0x88,0x88 };
static u8 k;
static void wait(u8 v) { while (R(0x2140) != v) ; }
static void dsp(u8 r, u8 v) { ++k; R(0x2141) = r; R(0x2142) = v; R(0x2140) = k; wait(k); }
static void send(u8 v) { R(0x2141) = v; R(0x2140) = k; wait(k); ++k; }
static void block(u8 hi, const u8 *p, u8 n, u8 kick) {
    u8 i;
    R(0x2142) = 0; R(0x2143) = hi; R(0x2141) = 1; R(0x2140) = kick; wait(kick);
    k = 0; for (i = 0; i < n; ++i) send(p[i]);
}
void hw_init(void) {
    u8 r, i, p;
    R(0x4200) = 0; R(0x420B) = 0; R(0x420C) = 0; R(0x2100) = 0x8F;
    for (r = 0x01; r < 0x34; ++r) if (r != 0x18 && r != 0x19 && r != 0x22 && r != 0x04) { R(0x2100 + r) = 0; R(0x2100 + r) = 0; }
    R(0x2115) = 0x80; R(0x2105) = 1; R(0x2107) = 0; R(0x210B) = 1; R(0x212C) = 1; R(0x2130) = 0x30;
    R(0x2116) = 0; R(0x2117) = 0x10;
    for (i = 0; i < TILES; ++i) for (p = 0; p < 4; p += 2) for (r = 0; r < 8; ++r) { R(0x2118) = plane(i, r, p); R(0x2119) = plane(i, r, p + 1); }
    R(0x2121) = 0; for (i = 0; i < 9; ++i) { R(0x2122) = pal[i]; R(0x2122) = pal[i] >> 8; }
    while (R(0x2140) != 0xAA || R(0x2141) != 0xBB) ;
    block(2, spc, sizeof spc, 0xCC);
    block(3, smp, sizeof smp, k + 2);
    R(0x2142) = 0; R(0x2143) = 2; R(0x2141) = 0; k += 2; R(0x2140) = k; wait(k);
    dsp(0x6C, 0x38); dsp(0x0C, 0x60); dsp(0x1C, 0x60); dsp(0x2C, 0); dsp(0x3C, 0); dsp(0x4D, 0); dsp(0x3D, 8); dsp(0x2D, 0);
    dsp(0x5D, 3); dsp(0x5C, 0);
    for (i = 0; i < 0x40; i += 0x10) { dsp(i | 4, 0); dsp(i | 5, 0x8F); dsp(i | 6, 0xE0); }
    R(0x4200) = 1;
}
void hw_screen(u8 on) {
    if (on) { R(0x210D) = 0; R(0x210D) = 0; R(0x210E) = 0xFF; R(0x210E) = 0xFF; hw_vsync(); R(0x2100) = 0x0F; } else { hw_vsync(); R(0x2100) = 0x8F; }
}
void hw_vsync(void) { while (R(0x4212) & 0x80) ; while (!(R(0x4212) & 0x80)) ; }
void hw_raw(u8 x, u8 y, u8 c) { u16 a = ((u16)y << 5) + x; R(0x2116) = a; R(0x2117) = a >> 8; R(0x2118) = c; R(0x2119) = 0; }
void hw_color(u8 x, u8 y, u8 c) { hw_raw(x + 6, y + 5, T_SOLID + c); }
u16 hw_pad(void) {
    u8 a, b, l; u16 r;
    for (a = 0; a < 40; ++a) ;            /* la lettura automatica parte un attimo dopo il ritorno verticale */
    while (R(0x4212) & 1) ;
    b = R(0x4219); a = R(0x4218);         /* B Y SEL START U D L R ; A X L R */
    /* prima gli 8 bit bassi da soli: cc65 sbaglia la parte alta di questa espressione */
    l = ((b >> 3) & 1) | ((b >> 1) & 2) | ((b << 1) & 4) | ((b << 3) & 8) | ((b >> 3) & 16) | ((a >> 2) & 32) | (b & 64) | ((a << 1) & 128);
    r = l;
    if (a & 32) r |= 256;
    if (a & 16) r |= 512;
    if (b & 32) r |= 1024;
    if (b & 16) r |= 2048;
    return r;
}
void hw_voice(u8 v, u8 n) {
    u8 ch = v > 3 ? 0 : v, r = ch << 4, bit = 1 << ch;
    if (!n) { dsp(0x5C, bit); return; }
    dsp(r, v == 5 ? 0 : 0x40); dsp(r | 1, v == 4 ? 0 : 0x40);
    if (ch == 3) dsp(0x6C, 0x20 | (21 + n));
    --n;
    dsp(0x5C, 0); dsp(r | 2, t[n]); dsp(r | 3, t[n] >> 8); dsp(0x4C, bit);
}
void hw_stress(u8 f) { R(0x210D) = f; R(0x210D) = 0; R(0x210E) = f; R(0x210E) = 0; }
