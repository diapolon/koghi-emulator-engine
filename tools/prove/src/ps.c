#include "test.h"
#include "gfx.h"
const char sys_name[] = "PLAYSTATION";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "CROSS", "CIRCLE", "SQUARE", "TRIANG", "L1", "R1", "L2", "R2", "SELECT", "START" };
const u8 count = 14; const u16 next = 8192; const char next_text[] = "START: NEXT PAGE";
const char *const voices[] = { "VOICE 1", "VOICE 2", "VOICE 3", "NOISE", "LEFT", "RIGHT" };
const u8 nvoices = 6, nchan = 4, W = 40, H = 30, MW = 40, MH = 30;
#define H_(a) (*(volatile u16 *)(0x1F800000 + (a)))
#define L(a) (*(volatile unsigned *)(0x1F800000 + (a)))
#define B(a) (*(volatile u8 *)(0x1F800000 + (a)))
#define BG 0x683818
static const u16 t[] = { 680, 763, 857, 908, 1019, 1144, 1284, 1360, 1527, 1714, 1816, 2038, 2288, 2424 };
static const u16 wave[] = { 0x0700, 0x7777, 0x7777, 0x7777, 0x8877, 0x8888, 0x8888, 0x8888 };
static const unsigned pal[] = { 0x0000FF, 0x00FF00, 0xFF0000, 0x00FFFF, 0xFFFF00, 0xFF00FF, 0xFFFFFF, 0x808080 };
static u8 buf;
static void gp0(unsigned v) { while (!(L(0x1814) & 1 << 26)) ; L(0x1810) = v; }
static void pause(int n) { volatile int i; for (i = 0; i < n; ++i) ; }
static void rect(int x, int y, int w, int h, unsigned c) { gp0(0x60000000 | c); gp0(y << 16 | x); gp0(h << 16 | w); }
static void area(int y) { gp0(0xE3000000 | y << 10); gp0(0xE4000000 | (y + 239) << 10 | 319); gp0(0xE5000000 | y << 11); }
void hw_init(void) {
    int i;
    L(0x1074) = 0;
    L(0x1814) = 0; L(0x1814) = 0x08000001; L(0x1814) = 0x06C60260; L(0x1814) = 0x07040010; L(0x1814) = 0x05000000;
    gp0(0xE1000600); area(0); gp0(0xE6000000);
    L(0x1814) = 0x03000000;
    H_(0x1DAA) = 0; pause(2000); H_(0x1D80) = 0x3FFF; H_(0x1D82) = 0x3FFF; H_(0x1DAC) = 4;
    H_(0x1D90) = 0; H_(0x1D92) = 0; H_(0x1D94) = 8; H_(0x1D96) = 0; H_(0x1D98) = 0; H_(0x1D9A) = 0;
    H_(0x1DA6) = 0x200; for (i = 0; i < 8; ++i) H_(0x1DA8) = wave[i];
    H_(0x1DAA) = 0xC010; pause(20000); H_(0x1DAA) = 0xC000;
    for (i = 0; i < 0x40; i += 0x10) { H_(0x1C06 + i) = 0x200; H_(0x1C0E + i) = 0x200; H_(0x1C08 + i) = 0x000F; H_(0x1C0A + i) = 0; }
    H_(0x104A) = 0x40; H_(0x1048) = 0xD; H_(0x104E) = 0x88; H_(0x104A) = 0;
    L(0x1070) = 0;
}
void hw_screen(u8 on) { if (!on) { area(0); L(0x1814) = 0x05000000; buf = 0; gp0(0x02000000 | BG); gp0(0); gp0(240 << 16 | 320); } }
void hw_vsync(void) { while (!(L(0x1070) & 1)) ; L(0x1070) = ~1u; }
void hw_raw(u8 x, u8 y, u8 c) {
    int i, j, e;
    rect(x * 8, y * 8, 8, 8, BG);
    for (j = 0; j < 8; ++j) {
        u8 b = gfx[c * 8 + j];
        for (i = 0; i < 8; i = e + 1) { for (e = i; e < 8 && b << e & 0x80; ++e) ; if (e > i) rect(x * 8 + i, y * 8 + j, e - i, 1, 0xFFFFFF); }
    }
}
void hw_color(u8 x, u8 y, u8 c) { rect((x + 10) * 8, (y + 6) * 8, 8, 8, pal[c]); }
static int swap(int v) {
    int n = 0;
    while (!(H_(0x1044) & 1) && ++n < 5000) ;
    B(0x1040) = v; n = 0;
    while (!(H_(0x1044) & 2) && ++n < 5000) ;
    v = B(0x1040); pause(60);
    return v;
}
u16 hw_pad(void) {
    static u16 last; int a, b, id;
    H_(0x104A) = 0x1003; pause(60);
    swap(1); id = swap(0x42); swap(0); a = ~swap(0); b = ~swap(0);
    H_(0x104A) = 0;
    if (id == 0xFF) return last;
    /* a: SEL L3 R3 START U R D L ; b: L2 R2 L1 R1 T O X S */
    return last = (a >> 4 & 1) | (a >> 5 & 2) | (a >> 5 & 4) | (a >> 2 & 8) | (b >> 2 & 16) | (b & 32) | (b >> 1 & 64) | (b << 3 & 128)
        | (b << 6 & 256) | (b << 6 & 512) | (b << 10 & 1024) | (b << 10 & 2048) | (a << 12 & 4096) | (a << 10 & 8192);
}
void hw_voice(u8 v, u8 n) {
    int ch = v > 3 ? 0 : v;
    if (!n) { H_(0x1D8C) = 1 << ch; H_(0x1D8E) = 0; return; }
    H_(0x1C00 + ch * 16) = v == 5 ? 0 : 0x1000; H_(0x1C02 + ch * 16) = v == 4 ? 0 : 0x1000;
    if (ch == 3) H_(0x1DAA) = 0xC000 | (30 + n * 2) << 8;
    H_(0x1C04 + ch * 16) = t[n - 1]; H_(0x1D88) = 1 << ch; H_(0x1D8A) = 0;
}
/* 900 triangoli sfumati al fotogramma, su due pagine: molti giochi 3D dell'epoca ne disegnavano meno */
void hw_stress(u8 f) {
    static unsigned s = 1; int i;
    L(0x1814) = 0x05000000 | (buf ? 240 << 10 : 0);
    buf ^= 1; area(buf ? 240 : 0);
    gp0(0x02000000 | BG); gp0((buf ? 240 : 0) << 16); gp0(240 << 16 | 320);
    for (i = 0; i < 900; ++i) {
        int x, y;
        s = s * 1103515245 + 12345; x = (s >> 16) % 300; y = (s >> 8 & 0xFF) % 220;
        gp0(0x300000FF); gp0(y << 16 | x); gp0(0x0000FF00); gp0((y + 20) << 16 | (x + (f & 15))); gp0(0x00FF0000); gp0((y + 8) << 16 | (x + 24));
    }
}
