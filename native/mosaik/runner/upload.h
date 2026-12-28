/* Koghi Emulator Engine: invio del fotogramma alla GPU. Incluso da runner.c solo su Android.
   Scrivere solo una parte di una texture che la GPU sta ancora leggendo obbliga il driver a rileggerla e copiarla tutta: sulla
   Mangmi Air X costava 15 ms a fotogramma con l'Amiga. Qui la texture e' grande quanto il fotogramma e ce ne sono tre a rotazione.
   Se l'invio resta lento si passa da 32 a 16 bit per punto, meta' dei dati. */
#define UP_N 3
static struct { SDL_Texture *t; int w, h; Uint32 fmt; } up[UP_N];
static int up_i;
static bool up_16;
static struct { double ms; int n; } up_cost;

static bool tex_upload(const void *data, unsigned w, unsigned h, size_t pitch) {
    if (!w || !h) return false;
    /* senza trasparenza: il byte X di XRGB8888 vale di solito 0 */
    bool wide = pixfmt == RETRO_PIXEL_FORMAT_XRGB8888;
    Uint32 fmt = wide && !up_16 ? SDL_PIXELFORMAT_RGB888 : wide || pixfmt == RETRO_PIXEL_FORMAT_RGB565 ? SDL_PIXELFORMAT_RGB565 : SDL_PIXELFORMAT_RGB555;
    up_i = (up_i + 1) % UP_N;
    if (!up[up_i].t || up[up_i].w != (int)w || up[up_i].h != (int)h || up[up_i].fmt != fmt) {
        SDL_Texture *t = SDL_CreateTexture(UI.ren, fmt, SDL_TEXTUREACCESS_STREAMING, (int)w, (int)h);
        if (!t) { video_error("SDL_CreateTexture"); return false; }
        SDL_SetTextureBlendMode(t, SDL_BLENDMODE_NONE);
        if (up[up_i].t) SDL_DestroyTexture(up[up_i].t);
        up[up_i].t = t; up[up_i].w = (int)w; up[up_i].h = (int)h; up[up_i].fmt = fmt;
        if (!frame_tex) ui_log("video: texture %ux%u %s (disegno %s)", w, h, SDL_GetPixelFormatName(fmt), glsh_loaded() ? "con shader OpenGL ES" : "con SDL_RenderCopyEx");
        up_cost.ms = up_cost.n = 0;
    }
    Uint64 a = SDL_GetPerformanceCounter();
    if (wide && up_16) {
        static Uint16 *buf; static size_t cap;
        if ((size_t)w * h > cap) { Uint16 *b = realloc(buf, (size_t)w * h * 2); if (!b) return false; buf = b; cap = (size_t)w * h; }
        for (unsigned y = 0; y < h; y++) {
            const Uint32 *in = (const Uint32 *)((const Uint8 *)data + y * pitch); Uint16 *out = buf + (size_t)y * w;
            for (unsigned x = 0; x < w; x++) out[x] = (Uint16)((in[x] >> 8 & 0xF800) | (in[x] >> 5 & 0x07E0) | (in[x] >> 3 & 0x001F));
        }
        data = buf; pitch = (size_t)w * 2;
    }
    if (SDL_UpdateTexture(up[up_i].t, NULL, data, (int)pitch) != 0) video_error("SDL_UpdateTexture");
    frame_tex = up[up_i].t; tex_w = (int)w; tex_h = (int)h;
    up_cost.ms += (double)(SDL_GetPerformanceCounter() - a) * 1000 / (double)SDL_GetPerformanceFrequency();
    if (++up_cost.n >= 60) {
        if (wide && !up_16 && up_cost.ms / up_cost.n > 4) { up_16 = true; ui_log("video: invio lento (%.1f ms), si passa a 16 bit", up_cost.ms / up_cost.n); }
        up_cost.ms = up_cost.n = 0;
    }
    return true;
}
