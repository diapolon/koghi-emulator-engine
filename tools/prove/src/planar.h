/* Riga r, piano p di una figura a 4 bit: testo e figure in colore 7 (bianco), caselle piene nei colori 1-8 */
static u8 plane(u8 tile, u8 r, u8 p) {
    if (tile < T_COUNT) return p < 3 ? gfx[((u16)tile << 3) + r] : 0;
    if (tile < T_SOLID) return 0;
    return ((tile - T_SOLID + 1) >> p) & 1 ? 0xFF : 0;
}
#define TILES (T_SOLID + 8)
