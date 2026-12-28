/* Scheda arcade degli anni 80 con Z80, schermo verticale 224x288 e tre voci a onde: va in FBNeo e in MAME. */
#include "test.h"
const char sys_name[] = "ARCADE";
const char *const names[] = { "UP", "DOWN", "LEFT", "RIGHT", "START", "COIN" };
const u8 count = 6; const u16 next = 16; const char next_text[] = "START: NEXT PAGE";
const char *const voices[] = { "WAVE 1", "WAVE 2", "WAVE 3" };
const u8 nvoices = 3, nchan = 3, W = 28, H = 36, MW = 28, MH = 36;
#define R(a) (*(volatile u8 *)(a))
extern volatile u8 tick;
/* do maggiore: 96000 Hz / 2^20 per unita', senza le ultime quattro cifre binarie */
static const u16 f[] = { 179, 200, 225, 238, 268, 300, 337, 357 };
static u16 at(u8 x, u8 y) {
    if (y < 2) return 0x3DD + (y << 5) - x;
    if (y > 33) return 0x01D + ((y - 34) << 5) - x;
    return 0x3A0 + (y - 2) - ((u16)x << 5);
}
/* Una funzione, non assegnazioni di fila: SDCC 4.2 scrive due registri vicini allo stesso indirizzo. */
static void set(u16 a, u8 v) { R(a) = v; }
static void cell(u8 x, u8 y, u8 t, u8 c) { u16 a = at(x, y); set(0x4000 + a, t); set(0x4400 + a, c); }
void hw_init(void) {
    u16 i;
    for (i = 0; i < 0x400; ++i) { R(0x4000 + i) = 0; R(0x4400 + i) = 7; }
    for (i = 0; i < 16; ++i) { R(0x4FF0 + i) = 0; R(0x5060 + i) = 0; }
    for (i = 0; i < 32; ++i) R(0x5040 + i) = 0;
    set(0x5003, 0); set(0x5001, 1);
    set(0x5045, 0); set(0x504A, 1); set(0x504F, 2);   /* quadra, triangolo, dente di sega */
    R(0x5000) = 1;
    __asm__("ei");
}
void hw_screen(u8 on) { u8 i; if (!on) for (i = 0; i < 16; ++i) R(0x5060 + i) = 0; }
void hw_vsync(void) { tick = 0; while (!tick) ; R(0x50C0) = 0; }
void hw_raw(u8 x, u8 y, u8 t) { cell(x, y, t, 7); R(0x50C0) = 0; }
void hw_color(u8 x, u8 y, u8 c) { cell(x + 4, y + 9, T_SOLID, c + 1); }
u16 hw_pad(void) {
    u8 a = ~R(0x5000), b = ~R(0x5040);
    return (a & 1) | ((a >> 2) & 2) | ((a << 1) & 4) | ((a << 1) & 8) | ((b >> 1) & 16) | (a & 32);
}
void hw_voice(u8 v, u8 n) {
    u8 k; u16 w, a = 0x5051 + v * 5;
    R(0x5055 + v * 5) = n ? 10 : 0;
    if (!n) return;
    w = f[(n - 1) & 7];
    for (k = 0; k < 4; ++k) { R(a + k) = w & 15; w >>= 4; }
}
void hw_stress(u8 n) {
    u8 i, y = n % 34;
    for (i = 0; i < 28; ++i) R(0x4400 + at(i, y + 1)) = 1 + ((n + i) & 7);
    for (i = 0; i < 8; ++i) {
        set(0x4FF0 + i * 2, 0); set(0x4FF1 + i * 2, 1 + i);
        set(0x5060 + i * 2, n * (1 + (i & 3)) + i * 32); set(0x5061 + i * 2, n + i * 30);
    }
}
