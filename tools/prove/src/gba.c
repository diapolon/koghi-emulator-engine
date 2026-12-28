#include "test.h"
#include "gfx.h"
#include "planar.h"
const char sys_name[] = "GAME BOY ADVANCE";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "B", "A", "L", "R", "SELECT", "START" };
const u8 count = 10; const u16 next = 512; const char next_text[] = "START: NEXT PAGE";
const char *const voices[] = { "PULSE 1", "PULSE 2", "WAVE", "NOISE", "PCM", "LEFT", "RIGHT" };
const u8 nvoices = 7, nchan = 5, W = 30, H = 20, MW = 32, MH = 32;
#define R(a) (*(volatile u16 *)(0x04000000 + (a)))
#define RL(a) (*(volatile unsigned *)(0x04000000 + (a)))
#define V ((volatile u16 *)0x06000000)
static const u16 t[] = { 1548, 1602, 1650, 1673, 1714, 1750, 1783, 1798, 1825, 1849 };
static const u16 pal[] = { 0x3464, 0x001F, 0x03E0, 0x7C00, 0x03FF, 0x7FE0, 0x7C1F, 0x7FFF, 0x4210 };
static signed char pcm[320] __attribute__((aligned(4)));
static u8 pcm_on;
void hw_init(void) {
    int i, r, b, k, p;
    R(0) = 0x80;
    for (i = 0; i < TILES; ++i) for (r = 0; r < 8; ++r) for (b = 0; b < 2; ++b) {
        u16 v = 0;
        for (k = 0; k < 4; ++k) for (p = 0; p < 4; ++p) v |= (plane(i, r, p) >> (7 - b * 4 - k) & 1) << (p + k * 4);
        V[i * 16 + r * 2 + b] = v;
    }
    for (i = 0; i < 9; ++i) ((volatile u16 *)0x05000000)[i] = pal[i];
    R(8) = 31 << 8;
    R(0x84) = 0x80; R(0x80) = 0xFF77; R(0x82) = 0x0B06;
    R(0x60) = 0; R(0x70) = 0x40; for (i = 0; i < 8; ++i) R(0x90 + i * 2) = i < 4 ? 0xCCCC : 0x3333;
    R(0x70) = 0;
    R(0x100) = 65536 - 924; R(0x102) = 0x80;       /* 304 campioni per fotogramma */
    R(0) = 0x100;
}
void hw_screen(u8 on) { hw_vsync(); R(0x10) = 0; R(0x12) = 0; R(0) = on ? 0x100 : 0x80; }
void hw_vsync(void) {
    while (R(6) >= 160) ;
    while (R(6) < 160) ;
    if (pcm_on) { RL(0xC4) = 0; RL(0xBC) = (unsigned)pcm; RL(0xC0) = 0x040000A0; RL(0xC4) = 0xB6400004; }
}
void hw_raw(u8 x, u8 y, u8 c) { V[0x7C00 + y * 32 + x] = c; }
void hw_color(u8 x, u8 y, u8 c) { hw_raw(x + 5, y + 1, T_SOLID + c); }
u16 hw_pad(void) {
    int k = ~R(0x130);                    /* A B SEL START R L U D RR LL */
    return (k >> 6 & 1) | (k >> 6 & 2) | (k >> 3 & 4) | (k >> 1 & 8) | (k << 3 & 16) | (k << 5 & 32) | (k >> 3 & 64) | (k >> 1 & 128) | (k << 6 & 256) | (k << 6 & 512);
}
void hw_voice(u8 v, u8 n) {
    int f = n ? t[n - 1] : 0, i;
    R(0x80) = v == 5 ? 0xF077 : v == 6 ? 0x0F77 : 0xFF77;
    if (v == 4) {
        pcm_on = n != 0;
        if (!n) { RL(0xC4) = 0; R(0x82) = 0x0B06; return; }
        /* cicli interi per fotogramma, cosi' il giro non fa scatti: 239, 299, ... Hz. Onda triangolare. */
        for (i = 0; i < 304; ++i) { int x = (i * (n + 3) * 256 / 304) & 255; pcm[i] = x < 128 ? x - 64 : 191 - x; }
        return;
    }
    if (v == 2) { R(0x70) = 0; if (!n) return; f = 1024 + (f >> 1); R(0x70) = 0x80; R(0x72) = 0x2000; R(0x74) = 0x8000 | f; return; }
    if (v == 3) { R(0x78) = n ? 0xA000 : 0; R(0x7C) = 0x8000 | (9 - n) << 4; return; }
    if (v == 1) { R(0x68) = n ? 0xA080 : 0; R(0x6C) = 0x8000 | f; return; }
    R(0x62) = n ? 0xA080 : 0; R(0x64) = 0x8000 | f;
}
void hw_stress(u8 f) { R(0x10) = f; R(0x12) = f; }
