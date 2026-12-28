/* PC con DOS: VGA 320x200, AdLib e altoparlante, tastiera letta dal controllore, mouse dal suo driver */
#include "test.h"
#include "gfx.h"
const char sys_name[] = "MS-DOS PC";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "CTRL", "ALT", "SPACE", "ENTER", "ESC", "MOUSE 1", "MOVE", "MOUSE 2" };
const u8 count = 12; const u16 next = 64; const char next_text[] = "SPACE: NEXT PAGE";
const char *const voices[] = { "FM 1", "FM 2", "FM 3", "SPEAKER" };
const u8 nvoices = 4, nchan = 3, W = 40, H = 25, MW = 40, MH = 25;
extern void out(); extern u16 in(); extern void int10(); extern void mouse(); extern void tile(); extern void ball();
static const u16 fm[] = { 345, 387, 435, 460, 517, 580, 651, 690 };
static const u16 sp[] = { 4561, 4063, 3620, 3417, 3044, 2712, 2416, 2280 };
static const u8 pal[] = { 12, 10, 9, 14, 11, 13, 15, 7 };
static const u8 scan[] = { 0x48, 0x50, 0x4B, 0x4D, 0x1D, 0x38, 0x39, 0x1C, 0x01 };
static u16 keys, bx[3], pos[8]; static u8 on, moved;
static void opl(r, v) u16 r; u16 v; { u8 i; out(0x388, r); for (i = 0; i < 6; ++i) in(0x388); out(0x389, v); for (i = 0; i < 35; ++i) in(0x388); }
void hw_init() {
    u8 i;
    keys = 0; on = 0; moved = 0;
    int10(0x13); mouse(0, bx);
    out(0x21, in(0x21) | 2);          /* la tastiera la leggiamo noi */
    for (i = 0; i < 3; ++i) {
        opl(0x20 + i, 0x21); opl(0x23 + i, 0x21); opl(0x40 + i, 0x30); opl(0x43 + i, 0); opl(0x60 + i, 0xF3); opl(0x63 + i, 0xF4); opl(0x80 + i, 0x05); opl(0x83 + i, 0x05); opl(0xC0 + i, 0);
    }
}
void hw_vsync() { while (in(0x3DA) & 8) ; while (!(in(0x3DA) & 8)) ; }
void hw_screen(o) u8 o; { on = 0; }
void hw_raw(x, y, c) u8 x; u8 y; u8 c; { static const u8 full[] = { 255, 255, 255, 255, 255, 255, 255, 255 };
    u16 a = (u16)y * 2560 + ((u16)x << 3);
    if (c >= T_SOLID) tile(a, full, pal[c - T_SOLID]); else tile(a, gfx + ((u16)c << 3), 15); }
void hw_color(x, y, c) u8 x; u8 y; u8 c; { hw_raw(x + 10, y + 4, T_SOLID + c); }
u16 hw_pad() {
    u16 v; u8 c, i;
    while (in(0x64) & 1) { c = in(0x60); for (i = 0; i < 9; ++i) if (scan[i] == (c & 127)) { if (c & 128) keys &= ~(1 << i); else keys |= 1 << i; } }
    v = keys;
    mouse(3, bx); if (bx[0] & 1) v |= 512; if (bx[0] & 2) v |= 2048;
    mouse(11, bx); if (bx[1] || bx[2]) moved = 8; if (moved) { --moved; v |= 1024; }
    return v;
}
void hw_voice(v, n) u8 v; u8 n; {
    u16 f;
    if (v == 3) { if (!n) { out(0x61, in(0x61) & 0xFC); return; } f = sp[(n - 1) & 7]; out(0x43, 0xB6); out(0x42, f & 255); out(0x42, f >> 8); out(0x61, in(0x61) | 3); return; }
    opl(0xB0 + v, 0); if (!n) return;
    f = fm[(n - 1) & 7]; opl(0xA0 + v, f & 255); opl(0xB0 + v, 0x30 | f >> 8);
}
/* 32 palle in XOR: otto gruppi da quattro */
void hw_stress(f) u8 f; {
    u8 i, k; u16 a;
    for (i = 0; i < 8; ++i) {
        if (on) for (k = 0; k < 4; ++k) ball(pos[i] + ((u16)k << 4), gfx + T_BALL * 8, pal[i]);
        a = f + ((u16)i << 5); while (a >= 190) a -= 190;
        a = a * 320 + (u8)(f + (i << 4));
        pos[i] = a; for (k = 0; k < 4; ++k) ball(a + ((u16)k << 4), gfx + T_BALL * 8, pal[i]);
    }
    on = 1;
}
