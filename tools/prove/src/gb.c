#include "test.h"
#include "gfx.h"
#ifdef COLOR
const char sys_name[] = "GAME BOY COLOR";
#else
const char sys_name[] = "GAME BOY";
#endif
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "B", "A", "SELECT", "START" };
const u8 count = 8; const u16 next = 128; const char next_text[] = "START: NEXT PAGE";
const char *const voices[] = { "PULSE 1", "PULSE 2", "WAVE", "NOISE", "LEFT", "RIGHT" };
const u8 nvoices = 6, nchan = 4, W = 20, H = 18, MW = 32, MH = 32;
#define R(a) (*(volatile u8 *)(a))
static const u16 t[] = { 1548, 1602, 1650, 1673, 1714, 1750, 1783, 1798 };
#ifdef COLOR
static const u16 pals[] = { 0x3464, 0x001F, 0x03E0, 0x7FFF, 0x3464, 0x7C00, 0x03FF, 0x7FFF, 0x3464, 0x7FE0, 0x7C1F, 0x7FFF, 0x3464, 0x4210, 0x4210, 0x7FFF };
static const u8 cp[] = { 0, 0, 1, 1, 2, 2, 0, 3 }, cc[] = { 1, 2, 1, 2, 1, 2, 3, 1 };
#endif
void hw_init(void) {
    u16 i; u8 r, p; u8 *v = (u8 *)0x8000;
    while (R(0xFF44) != 144) ;
    R(0xFF40) = 0;
    for (i = 0; i < T_COUNT * 8; ++i) { *v++ = gfx[i]; *v++ = gfx[i]; }
    v = (u8 *)(0x8000 + T_SOLID * 16);
    for (p = 1; p < 4; ++p) for (r = 0; r < 8; ++r) { *v++ = p & 1 ? 0xFF : 0; *v++ = p & 2 ? 0xFF : 0; }
    R(0xFF47) = 0xE4;
#ifdef COLOR
    R(0xFF68) = 0x80;
    for (i = 0; i < 16; ++i) { R(0xFF69) = pals[i]; R(0xFF69) = pals[i] >> 8; }
#endif
    R(0xFF26) = 0x80; R(0xFF24) = 0x77; R(0xFF25) = 0xFF;
    R(0xFF10) = 0; R(0xFF11) = 0x80; R(0xFF16) = 0x80; R(0xFF1A) = 0;
    for (r = 0; r < 16; ++r) R(0xFF30 + r) = r < 8 ? 0xCC : 0x33;
    R(0xFF40) = 0x91;
}
void hw_screen(u8 on) {
    if (on) { R(0xFF42) = 0; R(0xFF43) = 0; R(0xFF40) = 0x91; return; }
    hw_vsync(); R(0xFF40) = 0;
#ifdef COLOR
    { u16 i; R(0xFF4F) = 1; for (i = 0; i < 1024; ++i) R(0x9800 + i) = 0; R(0xFF4F) = 0; }
#endif
}
void hw_vsync(void) { while (R(0xFF44) == 144) ; while (R(0xFF44) != 144) ; }
void hw_raw(u8 x, u8 y, u8 c) { R(0x9800 + ((u16)y << 5) + x) = c; }
void hw_color(u8 x, u8 y, u8 c) {
#ifdef COLOR
    hw_raw(x, y, T_SOLID + cc[c] - 1);
    R(0xFF4F) = 1; hw_raw(x, y, cp[c]); R(0xFF4F) = 0;
#else
    c &= 3; hw_raw(x, y, c ? T_SOLID + c - 1 : 0);
#endif
}
u16 hw_pad(void) {
    u8 a, b;
    R(0xFF00) = 0x20; a = R(0xFF00); a = ~R(0xFF00);    /* R L U D */
    R(0xFF00) = 0x10; b = R(0xFF00); b = R(0xFF00); b = ~R(0xFF00);   /* A B SEL START */
    R(0xFF00) = 0x30;
    return ((a >> 2) & 1) | ((a >> 2) & 2) | ((a << 1) & 4) | ((a << 3) & 8) | ((b << 3) & 16) | ((b << 5) & 32) | ((b << 4) & 192);
}
void hw_voice(u8 v, u8 n) {
    u16 f = n ? t[(n - 1) & 7] : 0;
    R(0xFF25) = v == 4 ? 0xF0 : v == 5 ? 0x0F : 0xFF;
    if (v == 2) {
        R(0xFF1A) = 0;
        if (!n) return;
        f = 1024 + (f >> 1);
        R(0xFF1A) = 0x80; R(0xFF1C) = 0x20; R(0xFF1D) = f; R(0xFF1E) = 0x80 | (f >> 8);
    } else if (v == 3) { R(0xFF21) = n ? 0xA0 : 0; R(0xFF22) = (9 - n) << 4; R(0xFF23) = 0x80; }
    else if (v == 1) { R(0xFF17) = n ? 0xA0 : 0; R(0xFF18) = f; R(0xFF19) = 0x80 | (f >> 8); }
    else { R(0xFF12) = n ? 0xA0 : 0; R(0xFF13) = f; R(0xFF14) = 0x80 | (f >> 8); }
}
void hw_stress(u8 f) { R(0xFF43) = f; R(0xFF42) = f; }
