/* ROM di prova di Koghi Emulator Engine: un solo programma, una parte per macchina.
   Quattro pagine: tasti, suono (un canale alla volta), immagine, prestazioni. */
typedef unsigned char u8;
typedef unsigned short u16;
extern const char sys_name[];
extern const char *const names[];     /* tasti, nell'ordine dei bit di hw_pad */
extern const u8 count;
extern const u16 next;                /* cosa premere (da solo) per cambiare pagina */
extern const char next_text[];
extern const char *const voices[];    /* canali audio; oltre nchan sono varianti (sinistra, destra) */
extern const u8 nvoices, nchan;
extern const u8 W, H;                 /* schermo visibile, in caselle da 8 pixel */
extern const u8 MW, MH;               /* mappa intera, che lo scorrimento fa girare */
void hw_init(void);
void hw_screen(u8 on);                /* spento si puo' scrivere senza limiti di tempo */
void hw_vsync(void);
void hw_raw(u8 x, u8 y, u8 t);        /* casella della mappa, vedi T_ */
void hw_color(u8 x, u8 y, u8 c);      /* casella piena: rosso verde blu giallo ciano magenta bianco grigio */
u16 hw_pad(void);
void hw_voice(u8 v, u8 n);            /* nota 1..8 = scala di do; 0 = silenzio */
void hw_stress(u8 f);                 /* un fotogramma della pagina prestazioni */
#define T_CHECK 64
#define T_VERT 65
#define T_HORZ 66
#define T_TOP 67
#define T_BOTTOM 68
#define T_LEFT 69
#define T_RIGHT 70
#define T_CORNER 71                   /* alto-sinistra, alto-destra, basso-sinistra, basso-destra */
#define T_BALL 75
#define T_COUNT 76
#define T_SOLID 80                    /* colore 1, 2, ... */
