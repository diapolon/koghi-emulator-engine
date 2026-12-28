/* Commodore 64: caratteri propri, SID, joystick nella porta 2 e tastiera letti dal CIA */
#include "test.h"
#include "gfx.h"
const char sys_name[] = "COMMODORE 64";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "FIRE", "SPACE", "RETURN", "KEY A", "SHIFT", "F1" };
const u8 count = 10; const u16 next = 32; const char next_text[] = "SPACE: NEXT PAGE";
const char *const voices[] = { "PULSE", "TRIANGLE", "SAW", "NOISE" };
const u8 nvoices = 4, nchan = 3, W = 40, H = 25, MW = 40, MH = 25;
#define R(a) (*(volatile u8 *)(a))
#define FONT ((u8 *)0x3800)
#define BALL ((u8 *)0x3B00)
static const u16 t[] = { 4455, 5001, 5613, 5947, 6676, 7493, 8410, 8910 };
static const u8 pal[] = { 2, 5, 6, 7, 3, 4, 1, 12 };
static const u8 wave[] = { 0x41, 0x11, 0x21, 0x81 };
static u16 a; static u8 i, k, m;
static u8 *line(u8 y) { return (u8 *)0x0400 + (u16)y * 40; }
void hw_init(void) {
    __asm__("sei");
    for (a = 0; a < (T_SOLID + 1) * 8; ++a) FONT[a] = a < T_COUNT * 8 ? gfx[a] : a < T_SOLID * 8 ? 0 : 255;
    for (a = 0; a < 63; ++a) BALL[a] = 0;
    for (i = 0; i < 8; ++i) BALL[(u8)(i * 3)] = gfx[T_BALL * 8 + i];
    R(0xD018) = 0x1E; R(0xD020) = 0; R(0xD021) = 0; R(0xD016) = 8; R(0xD015) = 0;
    for (i = 0; i < 8; ++i) { R(0x07F8 + i) = 0xEC; R(0xD027 + i) = pal[i]; }
    for (i = 0; i < 25; ++i) R(0xD400 + i) = 0;
    R(0xD403) = 8; R(0xD406) = R(0xD40D) = R(0xD414) = 0xF0; R(0xD418) = 15;
}
void hw_vsync(void) { while (R(0xD011) & 0x80) ; while (!(R(0xD011) & 0x80)) ; }
void hw_screen(u8 on) {
    if (!on) { hw_vsync(); for (a = 0; a < 1000; ++a) ((u8 *)0xD800)[a] = 1; R(0xD015) = 0; R(0xD016) = 8; }
    R(0xD011) = on ? 0x1B : 0x0B;
}
void hw_raw(u8 x, u8 y, u8 c) { line(y)[x] = c; }
void hw_color(u8 x, u8 y, u8 c) { u8 *p = line(y + 4) + x + 10; *p = T_SOLID; p[0xD400] = pal[c]; }
u16 hw_pad(void) {
    u16 v;
    R(0xDC00) = 0xFF; R(0xDC02) = 0; k = ~R(0xDC00) & 31; v = k;
    R(0xDC02) = 0xFF;
    R(0xDC00) = 0x7F; if (!(R(0xDC01) & 0x10)) v |= 32;
    R(0xDC00) = 0xFE; k = R(0xDC01); if (!(k & 2)) v |= 64; if (!(k & 0x10)) v |= 512;
    R(0xDC00) = 0xFD; k = R(0xDC01); if (!(k & 4)) v |= 128; if (!(k & 0x80)) v |= 256;
    return v;
}
void hw_voice(u8 v, u8 n) {
    u8 *p; m = v == 3 ? 2 : v; p = (u8 *)0xD400 + m * 7;
    if (!n) { p[4] = 0; return; }
    a = t[(n - 1) & 7]; if (v == 3) a <<= 2;
    p[0] = a; p[1] = a >> 8; p[4] = wave[v];
}
/* otto sprite e scorrimento orizzontale fine */
void hw_stress(u8 f) {
    R(0xD015) = 0xFF; R(0xD016) = 8 | f & 7;
    for (i = 0; i < 8; ++i) { R(0xD000 + (i << 1)) = 24 + f + (i << 4); R(0xD001 + (i << 1)) = 60 + ((f + (i << 3)) & 127); }
}
