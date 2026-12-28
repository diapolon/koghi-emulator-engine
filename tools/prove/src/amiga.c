/* Commodore Amiga: quattro piani di bit, copper, sprite, quattro voci di Paula, tastiera, joystick e mouse */
#include "test.h"
#include "gfx.h"
const char sys_name[] = "AMIGA";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "FIRE 1", "FIRE 2", "SPACE", "RETURN", "KEY A", "MOUSE 1", "MOVE", "MOUSE 2" };
const u8 count = 12; const u16 next = 64; const char next_text[] = "SPACE: NEXT PAGE";
const char *const voices[] = { "SQUARE", "TRIANGLE", "SAW", "NOISE" };
const u8 nvoices = 4, nchan = 4, W = 40, H = 25, MW = 40, MH = 25;
typedef unsigned long u32;
#define R(a) (*(volatile u16 *)(0xDFF000 + (a)))
#define RL(a) (*(volatile u32 *)(0xDFF000 + (a)))
#define CIA(a) (*(volatile u8 *)(0xBFE001 + (a)))
static u8 bits[4][8000] __attribute__((aligned(4)));
static u16 cop[64], spr[8][36], none[2];
static signed char wave[3][32], noise[1024];
static const u16 t[] = { 424, 377, 336, 317, 283, 252, 224, 212 };
static const u16 pal[] = { 0x000, 0xFFF, 0xF00, 0x0F0, 0x00F, 0xFF0, 0x0FF, 0xF0F, 0xFFF, 0x888 };
static u16 keys, last; static u8 moved, stress;
static void copper(void) {
    u16 *c = cop; int i;
    for (i = 0; i < 4; ++i) { u32 a = (u32)bits[i]; *c++ = 0xE0 + i * 4; *c++ = a >> 16; *c++ = 0xE2 + i * 4; *c++ = a; }
    for (i = 0; i < 8; ++i) { u32 a = stress ? (u32)spr[i] : (u32)none; *c++ = 0x120 + i * 4; *c++ = a >> 16; *c++ = 0x122 + i * 4; *c++ = a; }
    *c++ = 0xFFFF; *c++ = 0xFFFE;
}
void hw_init(void) {
    int i; u16 r = 0x1234;
    for (i = 0; i < 32; ++i) { wave[0][i] = i < 16 ? 100 : -100; wave[1][i] = i < 16 ? i * 14 - 105 : 105 - (i - 16) * 14; wave[2][i] = i * 6 - 93; }
    for (i = 0; i < 1024; ++i) { r = (r >> 1) ^ (-(r & 1) & 0xB400); noise[i] = (r & 0xFF) - 128; }
    R(0x100) = 0x4200; R(0x102) = 0; R(0x104) = 0x24; R(0x108) = 0; R(0x10A) = 0;
    R(0x8E) = 0x2C81; R(0x90) = 0xF4C1; R(0x92) = 0x38; R(0x94) = 0xD0;
    for (i = 0; i < 10; ++i) R(0x180 + i * 2) = pal[i];
    for (i = 0; i < 4; ++i) { R(0x1A2 + i * 8) = pal[2 + i]; R(0x1A4 + i * 8) = pal[2 + i]; R(0x1A6 + i * 8) = pal[2 + i]; }
    copper(); RL(0x80) = (u32)cop; R(0x88) = 0;
    R(0x34) = 0xFF00;
    CIA(0x200) = 0x03; CIA(0xE00) = 0; (void)CIA(0xC00);
    last = R(0x0A);
    hw_vsync(); R(0x96) = 0x83E0;
}
void hw_vsync(void) { while ((RL(4) >> 8 & 0x1FF) == 250) ; while ((RL(4) >> 8 & 0x1FF) != 250) ; }
void hw_screen(u8 on) { stress = 0; copper(); R(0x96) = on ? 0x8100 : 0x0100; }
void hw_raw(u8 x, u8 y, u8 c) {
    int r, p; u8 col = c >= T_SOLID ? c - T_SOLID + 2 : 1;
    for (r = 0; r < 8; ++r) { u8 b = c >= T_SOLID ? 255 : gfx[c * 8 + r]; for (p = 0; p < 4; ++p) bits[p][(y * 8 + r) * 40 + x] = col >> p & 1 ? b : 0; }
}
void hw_color(u8 x, u8 y, u8 c) { hw_raw(x + 10, y + 4, T_SOLID + c); }
u16 hw_pad(void) {
    u16 v, j = R(0x0C), m = R(0x0A); int i;
    if (CIA(0xC00) & 0) return 0;
    if (CIA(0xD00) & 8) {                   /* un tasto: codice ruotato e negato */
        u8 c = ~CIA(0xC00), k; c = c >> 1 | c << 7; k = c & 127;
        CIA(0xE00) |= 0x40; for (i = 0; i < 150; ++i) (void)CIA(0); CIA(0xE00) &= ~0x40;
        v = k == 0x40 ? 64 : k == 0x44 ? 128 : k == 0x20 ? 256 : 0;
        if (c & 128) keys &= ~v; else keys |= v;
    }
    v = keys;
    if ((j >> 9 ^ j >> 8) & 1) v |= 1;
    if ((j >> 1 ^ j) & 1) v |= 2;
    if (j & 0x200) v |= 4;
    if (j & 2) v |= 8;
    if (!(CIA(0) & 0x80)) v |= 16;
    if (!(R(0x16) & 0x4000)) v |= 32;
    if (!(CIA(0) & 0x40)) v |= 512;
    if (!(R(0x16) & 0x400)) v |= 2048;
    if (m != last) { last = m; moved = 8; }
    if (moved) { --moved; v |= 1024; }
    return v;
}
void hw_voice(u8 v, u8 n) {
    u16 a = 0xA0 + v * 16;
    if (!n) { R(a + 8) = 0; R(0x96) = 1 << v; return; }
    RL(a) = v == 3 ? (u32)noise : (u32)wave[v]; R(a + 4) = v == 3 ? 512 : 16; R(a + 6) = v == 3 ? t[(n - 1) & 7] >> 1 : t[(n - 1) & 7]; R(a + 8) = 48;
    R(0x96) = 0x8200 | 1 << v;
}
void hw_stress(u8 f) {
    int i, r;
    for (i = 0; i < 8; ++i) {
        u16 y = 44 + ((f + i * 24) & 127), x = 0x90 + f / 2 + i * 14, *s = spr[i];
        s[0] = y << 8 | x >> 1; s[1] = (y + 16) << 8 | (x & 1);
        for (r = 0; r < 16; ++r) { u8 b = gfx[T_BALL * 8 + r / 2]; u16 w = 0; int k; for (k = 0; k < 8; ++k) if (b >> k & 1) w |= 3 << k * 2; s[2 + r * 2] = w; s[3 + r * 2] = i & 1 ? w : 0; }
        s[34] = s[35] = 0;
    }
    if (!stress) { stress = 1; copper(); }
    R(0x102) = f & 15;
}
