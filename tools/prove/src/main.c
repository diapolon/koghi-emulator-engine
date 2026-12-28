#include "test.h"
static u16 old, acc;
static u8 page, dot, dir, frame, ox, oy, v, n, wait;

static void put(u8 x, u8 y, char c) { hw_raw(x + ox, y + oy, c - 32); }
static void text(u8 x, u8 y, const char *s) { while (*s) { put(x, y, *s); ++s; ++x; } }
static void mark(u8 x, u8 y, const char *s, u8 on) {
    put(x, y, on ? '>' : ' ');
    while (*s) { ++s; ++x; }
    put(x + 1, y, on ? '<' : ' ');
}
static const char *const titles[] = { "1.BUTTONS", "2.SOUND", "3.PICTURE", "4.SPEED" };

static void draw(void) {
    u8 i, x, y;
    hw_screen(0);
    for (y = 0; y < MH; ++y) for (x = 0; x < MW; ++x) hw_raw(x, y, 0);
    text(1, 0, sys_name);
    text(1, 1, titles[page]);
    if (page < 3) text(1, 16, next_text);
    if (page == 0) for (i = 0; i < count; ++i) text(i & 1 ? 12 : 2, 4 + (i >> 1), names[i]);
    if (page == 1) for (i = 0; i < nvoices; ++i) text(3, 4 + i, voices[i]);
    if (page == 2) {
        for (i = 0; i < 16; ++i) for (y = 4; y < 8; ++y) hw_color(2 + i, y, i >> 1);
        for (y = 9; y < 12; ++y) for (i = 0; i < 5; ++i) {
            hw_raw(ox + 2 + i, oy + y, T_CHECK); hw_raw(ox + 8 + i, oy + y, T_VERT); hw_raw(ox + 14 + i - (i == 4), oy + y, T_HORZ);
        }
        /* cornice: si devono vedere tutti e quattro i lati */
        for (x = 1; x < W - 1; ++x) { hw_raw(x, 0, T_TOP); hw_raw(x, H - 1, T_BOTTOM); }
        for (y = 1; y < H - 1; ++y) { hw_raw(0, y, T_LEFT); hw_raw(W - 1, y, T_RIGHT); }
        hw_raw(0, 0, T_CORNER); hw_raw(W - 1, 0, T_CORNER + 1); hw_raw(0, H - 1, T_CORNER + 2); hw_raw(W - 1, H - 1, T_CORNER + 3);
    }
    if (page == 3) {
        for (y = 0; y < MH; ++y) for (x = 0; x < MW; ++x) if (y < oy || y > oy + 1) hw_raw(x, y, 33 + ((x + y * 5) & 31));
        for (i = 0; i < nchan; ++i) hw_voice(i, 1 + (i << 1));
    }
    hw_screen(1);
}

int main(void) {
    u8 i, was;
    u16 now, bit;
    old = 0; acc = 0; page = 0; dot = 1; dir = 0; v = 0; n = 0; wait = 0; frame = 0;
    hw_init();
    ox = (W - 20) >> 1; oy = (H - 17) >> 1;
    draw();
    for (;;) {
        hw_vsync();
        ++frame;
        if (page == 3) hw_stress(frame);
        else if (page < 2) {
            /* poche scritture per fotogramma: su NES e Game Boy il tempo e' contato */
            put(dot, 14, ' ');
            if (dir) { if (--dot == 1) dir = 0; } else if (++dot == 18) dir = 1;
            hw_raw(dot + ox, 14 + oy, T_BALL);
        }
        now = hw_pad();
        acc |= now;
        if (!now && acc) {
            was = acc == next;
            acc = 0;
            if (was) {
                for (i = 0; i < nvoices; ++i) hw_voice(i, 0);
                page = (page + 1) & 3; old = 0; v = 0; n = 0; wait = 30;
                draw();
                continue;
            }
        }
        if (page == 0 && now != old) {
            for (i = 0, bit = 1; i < count; ++i, bit <<= 1) if ((now ^ old) & bit) {
                hw_vsync();
                mark(i & 1 ? 11 : 1, 4 + (i >> 1), names[i], (now & bit) != 0);
                old ^= bit;
                break;
            }
            for (i = 0, bit = 1; i < count; ++i, bit <<= 1) if (old & bit) break;
            hw_voice(0, i < count ? i + 1 : 0);
        }
        if (page == 1) {
            if (wait) { --wait; continue; }
            /* scala, una nota tenuta di un secondo e mezzo, silenzio, canale dopo */
            ++n;
            if (n == 1) { hw_vsync(); mark(2, 4 + v, voices[v], 1); }
            if (n <= 8) { hw_voice(v, n); wait = 11; }
            else if (n == 9) { hw_voice(v, 6); wait = 90; }
            else {
                hw_voice(v, 0);
                mark(2, 4 + v, voices[v], 0);
                n = 0; wait = 20;
                if (++v == nvoices) v = 0;
            }
        }
    }
}
