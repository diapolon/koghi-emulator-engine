"""ROM di prova in una sola pagina per Neo Geo Pocket, Pokemon mini, Virtual Boy e Intellivision: per questi processori
non c'e' un compilatore C comodo, quindi il programma e' scritto una volta con poche istruzioni astratte (un accumulatore a
16 bit e variabili in memoria) e tradotto per ognuno. asl (macro assembler AS) assembla per i due che conosce, gli altri qui.
Uso: mini.py cartella-lavoro cartella-uscita     (serve gfx.h, da font.py; ASL = percorso di asl, che ha p2bin accanto)"""
import os, re, struct, subprocess, sys
W, O = sys.argv[1:3]
G = [int(x) for x in re.search(r"= \{(.*)\}", open("gfx.h").read())[1].split(",")]
CHECK, VERT, HORZ, BALL, COUNT, SOLID = 64, 65, 66, 75, 76, 80
glyph = lambda t: G[t * 8:t * 8 + 8] if t < COUNT else [0] * 8 if t < SOLID else [255] * 8
SQ = [427, 380, 338, 319, 284, 253, 225, 213]          # periodi delle otto note, da do a do
WS = [367, 327, 291, 275, 245, 218, 194, 183]

class Base:
    """Comune a tutti: etichette e nomi delle variabili."""
    def __init__(s): s.vars = {}; s.n = 0; s.data = []
    def v(s, name): return s.vars.setdefault(name, s.ram + s.step * len(s.vars))
    def new(s): s.n += 1; return f"L{s.n}"
    def loop(s, var, n, body):
        s.ldi(0); s.st(var); top = s.new(); s.label(top); body(); s.ld(var); s.addi(1); s.st(var); s.jne(n, top)
    def full(s): pass                    # indirizzo della mappa preso da una tabella a 16 bit
    def copy(s, table, to, n):           # n elementi della tabella in memoria video
        s.ldi(to); s.st("to")
        def body(): s.ld("i"); s.table(table); s.poke("to"); s.ld("to"); s.addi(s.unit); s.st("to")
        s.loop("i", n, body)

class Asl(Base):
    def __init__(s): super().__init__(); s.t = []
    def e(s, *l): s.t += ["        " + x for x in l]
    def label(s, l): s.t.append(l + ":")
    def words(s, name, w): s.data.append(name + ":\n" + "\n".join(f"        {s.dw} " + ",".join(map(str, w[i:i + 12])) for i in range(0, len(w), 12)))
    def build(s, head, tail, name):
        src = "\n".join(head + s.t + s.data + tail) + "\n        end\n"
        open(f"{W}/{name}.asm", "w").write(src); a = os.environ.get("ASL", "asl")
        subprocess.run([a, "-q", "-o", f"{W}/{name}.p", f"{W}/{name}.asm"], check=True)
        return f"{W}/{name}.p", os.path.join(os.path.dirname(a), "p2bin")

class Ngp(Asl):
    dw = "dw"
    ram, step, unit = 0x4000, 2, 2
    def ldi(s, n): s.e(f"ld wa,{n & 65535}")
    def ld(s, v): s.e(f"ld wa,({s.v(v)})")
    def st(s, v): s.e(f"ld ({s.v(v)}),wa")
    def add(s, v): s.e(f"add wa,({s.v(v)})")
    def addi(s, n): s.e(f"add wa,{n & 65535}")
    def andi(s, n): s.e(f"and wa,{n}")
    def shr(s, n): s.e(f"srl {n},wa")
    def table(s, l): s.e("add wa,wa", "extz xwa", f"ld xhl,{l}", "add xhl,xwa", "ld wa,(xhl)")
    def poke(s, v): s.e("ld xhl,0", f"ld hl,({s.v(v)})", "ld (xhl),wa")
    def in8(s, a): s.e("ld wa,0", f"ld a,({a})")
    def out8(s, a): s.e(f"ld ({a}),a")
    def out16(s, a): s.e(f"ld ({a}),wa")
    def jmp(s, l): s.e(f"jp {l}")
    def jne(s, n, l): s.e(f"cp wa,{n}", f"jp nz,{l}")
    def jeq(s, n, l): s.e(f"cp wa,{n}", f"jp z,{l}")

class Intv(Asl):
    dw = "word"
    ram, step, unit = 0x320, 1, 1
    def ldi(s, n): s.e(f"mvii {n & 65535},r0")
    def ld(s, v): s.e(f"mvi {s.v(v)},r0")
    def st(s, v): s.e(f"mvo r0,{s.v(v)}")
    def add(s, v): s.e(f"add {s.v(v)},r0")
    def addi(s, n): s.e(f"addi {n & 65535},r0")
    def andi(s, n): s.e(f"andi {n},r0")
    def shr(s, n): s.e(*["slr r0,1"] * n)
    def table(s, l): s.e("movr r0,r4", f"addi {l},r4", "mvi@ r4,r0")
    def poke(s, v): s.e(f"mvi {s.v(v)},r4", "mvo@ r0,r4")
    def in8(s, a): s.e(f"mvi {a},r0", "andi 255,r0")
    def out8(s, a): s.e(f"mvo r0,{a}")
    out16 = out8
    def jmp(s, l): s.e(f"b {l}")
    def jne(s, n, l): s.e(f"cmpi {n},r0", f"bneq {l}")
    def jeq(s, n, l): s.e(f"cmpi {n},r0", f"beq {l}")

class Raw(Base):
    """Codice macchina scritto direttamente: due passate per le etichette."""
    def __init__(s): super().__init__(); s.at = {}; s.sure = False; s.b = bytearray()
    def label(s, l): s.at[l] = s.org + len(s.b)
    def where(s, l): return s.at.get(l, s.org)
    def words(s, name, w): s.label(name); s.b += struct.pack(f"<{len(w)}H", *w)

class Pm(Raw):                           # S1C88
    org, ram, step, unit = 0x2200, 0x1800, 2, 1
    def e(s, *x): s.b += bytes(x)
    def w(s, op, n): s.b += bytes(op) + struct.pack("<H", n & 65535)
    def ldi(s, n): s.w([0xC4], n)
    def ld(s, v): s.w([0xB8], s.v(v))
    def st(s, v): s.w([0xBC], s.v(v))
    def add(s, v): s.w([0xB9], s.v(v)); s.e(0xCF, 0x01)
    def addi(s, n): s.w([0xC0], n)
    def andi(s, n): s.e(0x22, n & 255, 0xCE, 0xB0, n >> 8)
    def shr(s, n):
        for _ in range(n): s.e(0xCE, 0x8D, 0xCE, 0x98)
    def table(s, l): s.e(0xCF, 0x00, 0xCF, 0xE4); s.w([0xC1], s.where(l)); s.e(0xCF, 0xC0)
    def poke(s, v): s.w([0xB9], s.v(v)); s.e(0x68)
    def in8(s, a): s.w([0xC5], a); s.e(0x45, 0xB1, 0)
    def out8(s, a): s.w([0xC5], a); s.e(0x68)
    def out16(s, a): s.w([0xBC], a)
    def j(s, op, l): s.w([op], s.where(l) - (s.org + len(s.b) + 3) + 1)
    def jmp(s, l): s.j(0xF3, l)
    def jne(s, n, l): s.w([0xD4], n); s.j(0xEF, l)
    def jeq(s, n, l): s.w([0xD4], n); s.j(0xEE, l)

class Vb(Raw):                           # V810: r10 accumulatore, r11 appoggio
    org, ram, step, unit = 0x07000000, 0x05000000, 4, 2
    def h(s, *x): s.b += struct.pack(f"<{len(x)}H", *[v & 65535 for v in x])
    def f(s, op, r2, r1): s.h(op << 10 | r2 << 5 | r1)
    def i(s, op, r2, r1, n): s.h(op << 10 | r2 << 5 | r1, n)
    def big(s, r, n): lo = n & 65535; s.i(0x2F, r, 0, (n >> 16) + (lo >> 15)); s.i(0x28, r, r, lo)
    def ldi(s, n): s.big(10, n)
    def ld(s, v): s.big(11, s.v(v)); s.i(0x33, 10, 11, 0)
    def st(s, v): s.big(11, s.v(v)); s.i(0x37, 10, 11, 0)
    def add(s, v): s.big(11, s.v(v)); s.i(0x33, 11, 11, 0); s.f(1, 10, 11)
    def addi(s, n): s.i(0x29, 10, 10, n)
    def andi(s, n): s.i(0x2D, 10, 10, n)
    def shr(s, n): s.f(0x15, 10, n)
    def table(s, l): s.f(0x14, 10, 1); s.big(11, s.where(l)); s.f(1, 11, 10); s.i(0x31, 10, 11, 0); s.i(0x2D, 10, 10, 65535)
    def full(s): s.i(0x2F, 10, 10, 2)
    def poke(s, v): s.big(11, s.v(v)); s.i(0x33, 11, 11, 0); s.i(0x35, 10, 11, 0)
    def in8(s, a): s.big(11, a); s.i(0x30, 10, 11, 0); s.i(0x2D, 10, 10, 255)
    def in16(s, a): s.big(11, a); s.i(0x31, 10, 11, 0); s.i(0x2D, 10, 10, 65535)
    def out8(s, a): s.big(11, a); s.i(0x34, 10, 11, 0)
    def out16(s, a): s.big(11, a); s.i(0x35, 10, 11, 0)
    def jmp(s, l): d = s.where(l) - (s.org + len(s.b)); s.h(0x2A << 10 | d >> 16 & 1023, d)
    def test(s, n): s.big(11, n); s.f(3, 10, 11)
    def jne(s, n, l): s.test(n); s.h(0x8000 | 2 << 9 | 6); s.jmp(l)     # se uguale salta oltre
    def jeq(s, n, l): s.test(n); s.h(0x8000 | 10 << 9 | 6); s.jmp(l)

# ---- pagina: titolo, pallina, tasti con il loro segno, colori, motivi
def page(w, h, title, keys, ball, bars, pattern):
    m = [[0] * w for _ in range(h)]
    def text(x, y, t):
        for i, c in enumerate(t): m[y][x + i] = ord(c) - 32
    text(title[0], title[1], title[2])
    for x, y, t in keys: text(x + 1, y, t)
    for x, y, n, t in pattern:
        for i in range(n): m[y][x + i] = t
    return m

def program(c, regs, copies, pad, tile, keys, cell, ball, vsync, sound, extra=lambda: None):
    """cell(x, y) = indirizzo nella mappa; tile(n) = valore da scriverci"""
    n = len(keys)
    for a, val, size in regs: c.ldi(val); (c.out8 if size == 1 else c.out16)(a)
    for t, to, k in copies: c.copy(t, to, k)
    extra()
    for v in ("frame", "last", "old"): c.ldi(0); c.st(v)
    c.label("main"); vsync()
    pad(); c.st("now"); c.st("rest"); c.ldi(0); c.st("note")
    def key():
        c.ld("i"); c.table("marks"); c.full(); c.st("to")
        off, go = c.new(), c.new()
        c.ld("rest"); c.andi(1); c.jeq(0, off)
        c.ld("i"); c.addi(1); c.st("note"); c.ldi(tile(ord(">") - 32)); c.jmp(go)
        c.label(off); c.ldi(tile(0)); c.label(go); c.poke("to")
        c.ld("rest"); c.shr(1); c.st("rest")
    c.loop("i", n, key)
    # senza tasti premuti suona la scala, con pausa
    play, same, hush = c.new(), c.new(), c.new()
    c.ld("note"); c.jne(0, play)
    c.ld("frame"); c.shr(4); c.andi(15); c.addi(1); c.st("note"); c.andi(8); c.jeq(0, play)
    c.ld("note"); c.jeq(8, play); c.ldi(0); c.st("note")
    c.label(play)
    c.ld("note"); c.st("tmp")
    c.jeq(0, hush); c.addi(-1); c.andi(7); c.addi(1); c.st("tmp"); c.label(hush)
    diff = c.new()
    c.ld("last"); c.addi(1); c.st("to")   # confronto fra variabili: last+1 - tmp - 1
    c.ld("tmp"); c.addi(1); c.st("x")
    for k in range(0, 9):                 # nessuna istruzione che confronti due variabili: si passa dalla tabella
        nx = c.new(); c.ld("tmp"); c.jne(k, nx); c.ld("last"); c.jeq(k, same); c.jmp(diff); c.label(nx)
    c.label(diff); c.ld("tmp"); c.st("last"); sound(); c.label(same)
    # pallina: avanti e poi da capo
    bx, by, bl = ball
    c.ld("frame"); c.shr(2); c.andi(bl - 1); c.addi(0); c.table("balls"); c.full(); c.st("to")
    c.ld("old"); wipe = c.new(); c.jeq(0, wipe); c.ldi(tile(0)); c.poke("old"); c.label(wipe)
    c.ldi(tile(BALL)); c.poke("to"); c.ld("to"); c.st("old")
    c.ld("frame"); c.addi(1); c.andi(0x7FFF); c.st("frame"); c.jmp("main")
    c.words("marks", [cell(x, y) & 65535 for x, y, _ in keys]); c.words("balls", [cell(bx + i, by) & 65535 for i in range(bl)])

def twice(make):                         # la seconda passata conosce le etichette
    at = {}
    for _ in range(2): c = make(at); at = c.at
    return c
flat = lambda m: sum(m, [])
rows2 = lambda b, left: sum((3 << (14 - 2 * i if left else 2 * i)) for i in range(8) if b & 0x80 >> i)   # riga a 2 bit per punto

# ---- Neo Geo Pocket Color: 20x19 caselle, mappa di 32x32
def ngp():
    c = Ngp(); keys = [(1, 5, "UP"), (11, 5, "DOWN"), (1, 6, "LEFT"), (11, 6, "RIGHT"), (1, 7, "A"), (11, 7, "B"), (1, 8, "OPTION")]
    m = page(20, 19, (1, 1, "NEO GEO POCKET"), keys, 0, 0, [(2, 14, 5, CHECK), (8, 14, 5, VERT), (14, 14, 4, HORZ)])
    big = [[0] * 32 for _ in range(32)]
    for y in range(19): big[y][:20] = m[y]
    for y in (10, 11, 12):
        for i in range(16): big[y][2 + i] = SOLID | (i // 2 + 1) << 9
    pal = [0, 0, 0, 0xFFF]
    for col in (0x00F, 0x0F0, 0xF00, 0x0FF, 0xFF0, 0xF0F, 0xFFF, 0x888): pal += [0, 0, 0, col]
    regs = [(0x6F, 0x4E, 1), (0x8000, 0, 1), (0x8002, 0, 1), (0x8003, 0, 1), (0x8004, 160, 1), (0x8005, 152, 1), (0x8032, 0, 1), (0x8033, 0, 1), (0x8034, 0, 1), (0x8035, 0, 1),
            (0x8030, 0, 1), (0x8118, 0x80, 1), (0x83E0, 0x300, 2), (0xB9, 0xAA, 1), (0xB8, 0x55, 1)]
    regs += [(p, x, 1) for x in (0x9F, 0xBF, 0xDF, 0xFF) for p in (0xA1, 0xA0)]
    def vsync():
        a, b = c.new(), c.new(); c.label(a); c.in8(0x8010); c.andi(0x40); c.jne(0, a); c.label(b); c.in8(0x8010); c.andi(0x40); c.jeq(0, b)
    def sound():
        quiet, end = c.new(), c.new(); c.ld("last"); c.jeq(0, quiet)
        c.addi(-1); c.st("x"); c.table("lo"); c.out8(0xA1); c.out8(0xA0); c.ld("x"); c.table("hi"); c.out8(0xA1); c.out8(0xA0)
        c.ldi(0x93); c.jmp(end); c.label(quiet); c.ldi(0x9F); c.label(end); c.out8(0xA1); c.out8(0xA0)
    # le palette degli altri strati e gli sfondi vuoti restano come li lascia l'avvio
    program(c, regs, [("tiles", 0xA000, 88 * 8), ("map", 0x9000, 1024), ("blank", 0x9800, 1024), ("pal", 0x8280, len(pal))], lambda: (c.in8(0x6F82), c.andi(127)), lambda t: t, keys,
            lambda x, y: 0x9000 + (y * 32 + x) * 2, (2, 16, 16), vsync, sound)
    c.words("lo", [0x80 | p & 15 for p in WS]); c.words("hi", [p >> 4 for p in WS])
    c.words("tiles", [rows2(b, True) for t in range(88) for b in glyph(t)]); c.words("map", flat(big)); c.words("blank", [0] * 1024); c.words("pal", pal)
    head = ["        cpu 93C141", "        maxmode on", "        supmode on", "        org 200000h", '        db "KOGHI EMULATOR ENGINE TEST  "', "        dd start",
            "        dw 0", "        db 1,10h", '        db "KOGHI TEST  "', "        dd 0,0,0,0", "start:  ei 7", "        ld xsp,6000h"]
    p, tool = c.build(head, [], "ngp"); subprocess.run([tool, "-q", "-r", "0x200000-0x20ffff", "-l", "255", p, f"{W}/ngp.bin"], check=True)
    open(f"{O}/NGP/Koghi Test.ngc", "wb").write(open(f"{W}/ngp.bin", "rb").read())

# ---- Pokemon mini: 12x8 caselle, un solo colore
def pm():
    keys = [(0, 2, "UP"), (5, 2, "DOWN"), (0, 3, "LEFT"), (5, 3, "RIGHT"), (0, 4, "A"), (3, 4, "B"), (6, 4, "C")]
    m = page(12, 16, (0, 0, "POKEMON MINI"), keys, 0, 0, [(0, 6, 4, CHECK), (4, 6, 4, VERT), (8, 6, 4, HORZ), (0, 7, 4, CHECK), (4, 7, 4, SOLID), (8, 7, 4, HORZ)])
    def make(at):
        c = Pm(); c.at = dict(at); base = c.where("tiles")
        c.w([0xCF, 0x6E], 0x2000); c.e(0x9F, 0xC0)          # pila, niente interruzioni
        regs = [(0x2023, 0, 1), (0x2024, 0, 1), (0x2025, 0, 1), (0x2026, 0, 1), (0x2080, 0x0A, 1), (0x2081, 1, 1), (0x2082, base & 255, 1), (0x2083, base >> 8, 1), (0x2084, 0, 1), (0x2085, 0, 1), (0x2086, 0, 1),
                (0x2019, 0x30, 1), (0x201C, 0x08, 1), (0x201D, 0, 1), (0x2070, 0, 1), (0x2071, 0, 1)]
        def vsync(): a = c.new(); c.ldi(0x80); c.out8(0x2027); c.label(a); c.in8(0x2027); c.andi(0x80); c.jeq(0, a)
        def pad():                                   # A B C su giu sinistra destra -> ordine dei nomi
            c.in8(0x2052); c.st("x"); c.shr(3); c.andi(15); c.table("inv4"); c.st("tmp"); c.ld("x"); c.andi(7); c.table("inv3"); c.add("tmp")
        def sound():
            quiet, end = c.new(), c.new(); c.ld("last"); c.jeq(0, quiet)
            c.addi(-1); c.st("x"); c.table("per"); c.out16(0x204A); c.ld("x"); c.table("half"); c.out16(0x204C); c.ldi(0x86); c.out8(0x2048); c.ldi(3); c.jmp(end)
            c.label(quiet); c.ldi(0); c.label(end); c.out8(0x2071)
        program(c, regs, [("map", 0x1360, 192)], pad, lambda t: t, keys, lambda x, y: 0x1360 + y * 12 + x, (2, 1, 8), vsync, sound)
        c.words("inv4", [15 - i for i in range(16)]); c.words("inv3", [(7 - i) << 4 for i in range(8)])
        per = [round(2000000 / f) for f in (261.63, 293.66, 329.63, 349.23, 392, 440, 493.88, 523.25)]
        c.words("per", per); c.words("half", [p // 2 for p in per]); c.words("map", flat(m))
        while (c.org + len(c.b)) & 7: c.b.append(0)
        c.label("tiles")
        for t in range(88): c.b += bytes(sum((b >> (7 - x) & 1) << y for y, b in enumerate(glyph(t))) for x in range(8))
        return c
    c = twice(make); r = bytearray(65536); r[0x2100:0x2102] = b"MN"; r[0x2102:0x2105] = b"\xF3" + struct.pack("<H", 0x2200 - 0x2105 + 1); r[0x2200:0x2200 + len(c.b)] = c.b
    r[0x21AC:0x21B0] = b"KOGH"; r[0x21B0:0x21BC] = b"KOGHI TEST  "; open(f"{O}/POKEMINI/Koghi Test.min", "wb").write(r)

# ---- Virtual Boy: 48x28 caselle, quattro intensita' di rosso, un'immagine per occhio
def vb():
    names = ["A", "B", "R", "L", "RIGHT PAD UP", "RIGHT PAD RIGHT", "RIGHT", "LEFT", "DOWN", "UP", "START", "SELECT", "RIGHT PAD LEFT", "RIGHT PAD DOWN"]   # ordine dei bit
    keys = [(8 if i % 2 == 0 else 26, 5 + i // 2, t) for i, t in enumerate(names)]
    m = page(48, 28, (8, 2, "VIRTUAL BOY"), keys, 0, 0, [(9, 19, 8, CHECK), (19, 19, 8, VERT), (29, 19, 8, HORZ), (9, 20, 8, CHECK), (19, 20, 8, VERT), (29, 20, 8, HORZ)])
    big = [[0] * 64 for _ in range(64)]
    for y in range(28): big[y][:48] = m[y]
    for y in (14, 15, 16):
        for i in range(24): big[y][9 + i] = SOLID | (i // 6) << 14
    R = 0x0005F800; A = 0x01000000
    def make(at):
        c = Vb(); c.at = dict(at)
        regs = [(0x02000024, 1, 1), (0x02000028, 0x80, 1), (R + 0x02, 0, 2), (R + 0x04, 0xE01F, 2), (R + 0x22, 0x302, 2), (R + 0x24, 32, 2), (R + 0x26, 64, 2), (R + 0x28, 32, 2), (R + 0x2A, 0, 2), (R + 0x70, 0, 2),
                (R + 0x60, 0xC0, 2), (R + 0x62, 0x80, 2), (R + 0x64, 0x40, 2), (R + 0x66, 0x00, 2), (R + 0x48, 0, 2), (A + 0x580, 1, 1)]
        regs += [(0x3D800 + 31 * 32 + i * 2, v, 2) for i, v in enumerate([0xC000, 0, 0, 0, 0, 0, 0, 383, 223, 0, 0])] + [(0x3D800 + 30 * 32, 0x40, 2)]
        regs += [(A + i * 4, 63 if i < 16 else 0, 1) for i in range(32)] + [(A + 0x404, 0xFF, 1), (A + 0x410, 0, 1), (A + 0x414, 0, 1), (A + 0x418, 0, 1), (A + 0x580, 0, 1), (R + 0x42, 2, 2)]
        def vsync(): a = c.new(); c.ldi(0x10); c.out16(R + 4); c.label(a); c.in16(R); c.andi(0x10); c.jeq(0, a)
        def pad():
            a = c.new(); c.ldi(0x84); c.out8(0x02000028); c.label(a); c.in8(0x02000028); c.andi(2); c.jne(0, a)
            c.in8(0x02000014); c.f(0x14, 10, 8); c.st("x"); c.in8(0x02000010); c.add("x"); c.shr(2)
        def sound():
            quiet, end = c.new(), c.new(); c.ld("last"); c.jeq(0, quiet)
            c.addi(-1); c.table("per"); c.st("x"); c.out8(A + 0x408); c.ld("x"); c.shr(8); c.out8(A + 0x40C); c.ldi(0xF0); c.out8(A + 0x410); c.ldi(0x80); c.jmp(end)
            c.label(quiet); c.ldi(0); c.label(end); c.out8(A + 0x400)
        # le caselle piene mostrano le quattro intensita': tavolozze 0-3 con il colore 3 sempre meno acceso
        program(c, regs, [("tiles", 0x78000, 88 * 8), ("map", 0x20000, 4096)], pad, lambda t: t, keys, lambda x, y: 0x20000 + (y * 64 + x) * 2, (9, 23, 16), vsync, sound)
        # gli indirizzi della mappa superano i 16 bit: la tabella tiene la parte bassa
        c.words("per", [2048 - round(156250 / f) for f in (261.63, 293.66, 329.63, 349.23, 392, 440, 493.88, 523.25)])
        c.words("tiles", [rows2(b, False) for t in range(88) for b in glyph(t)]); c.words("map", flat(big))
        return c
    c = twice(make); r = bytearray(65536); r[:len(c.b)] = c.b
    r[0xFDE0:0xFDF4] = b"KOGHI TEST          "; r[0xFDF9:0xFDFF] = b"KG0000"
    r[0xFFF0:0xFFFA] = struct.pack("<5H", 0x2F << 10 | 11 << 5, 0x0700, 0x28 << 10 | 11 << 5 | 11, 0, 6 << 10 | 11)   # salta all'inizio della cartuccia
    open(f"{O}/VB/Koghi Test.vb", "wb").write(r)

# ---- Intellivision: 20x12 caselle. exec e grom di questo progetto servono solo alla prova: avviano la cartuccia e contengono i caratteri
def intv():
    c = Intv(); keys = [(1, 3, "UP"), (10, 3, "DOWN"), (1, 4, "LEFT"), (10, 4, "RIGHT"), (1, 5, "L BTN"), (10, 5, "R BTN"), (1, 6, "TOP")]
    m = page(20, 12, (1, 1, "INTELLIVISION"), keys, 0, 0, [(2, 9, 5, CHECK), (8, 9, 5, VERT), (14, 9, 4, HORZ)])
    tile = lambda t: t << 3 | 7; mm = [[tile(t) for t in r] for r in m]
    for i, col in enumerate((2, 2, 5, 5, 1, 1, 6, 6, 3, 3, 4, 4, 7, 7, 0, 0)): mm[8][2 + i] = SOLID << 3 | col
    def vsync(): a = c.new(); c.ldi(0); c.st("tick"); c.label(a); c.ld("tick"); c.jeq(0, a)
    def pad():                                       # codice del comando -> bit dei nomi
        c.in8(0x1FE); c.table("pads")
    def sound():
        quiet, end = c.new(), c.new(); c.ld("last"); c.jeq(0, quiet)
        c.addi(-1); c.table("per"); c.st("x"); c.out8(0x1F0); c.ld("x"); c.shr(8); c.out8(0x1F4); c.ldi(12); c.jmp(end); c.label(quiet); c.ldi(0); c.label(end); c.out8(0x1FB)
    c.ldi(0); c.st("tick"); c.e("eis")
    program(c, [(0x1F8, 0x3E, 1), (0x1FB, 0, 1)], [("map", 0x200, 240)], pad, tile, keys, lambda x, y: 0x200 + y * 20 + x, (2, 11, 16), vsync, sound)
    c.words("per", SQ); c.words("map", flat(mm)); t = []
    for v in range(256):
        s = v ^ 255; side = {0xA0: 64, 0x60: 16, 0xC0: 32}.get(s & 0xE0, 0); t.append((side or 0) | (s >> 2 & 1) | (s & 1) << 1 | (s >> 3 & 1) << 2 | (s >> 1 & 1) << 3)
    c.words("pads", t)
    tick = c.v("tick")
    head = ["        cpu CP-1600", "        org 4096", "        jd boot", "        org 4100", "        mvo r0,799", "        mvii 0,r0", "        mvo r0,32", "        mvi 33,r0",
            "        clrr r0", "        mvo r0,40", "        mvo r0,41", "        mvo r0,42", "        mvo r0,43", "        mvo r0,44", "        mvo r0,48", "        mvo r0,49", "        mvo r0,50",
            "        mvii 1,r0", f"        mvo r0,{tick}", "        mvi 799,r0", "        eis", "        pulr r7", "boot:   mvii 753,r6", "        j 20480", "        org 20480"]
    p, tool = c.build(head, [], "intv")
    for a, b, f in ((0x1000, 0x1FFF, "exec"), (0x5000, 0x5FFF, "cart")):
        subprocess.run([tool, "-q", "-r", f"{a}-{b}", "-l", "0", p, f"{W}/{f}.bin"], check=True)
    swap = lambda n: open(f"{W}/{n}.bin", "rb").read()
    os.makedirs(f"{O}/Bios", exist_ok=True)
    open(f"{O}/Bios/exec.bin", "wb").write(swap("exec")); open(f"{O}/Bios/grom.bin", "wb").write(bytes(sum((glyph(t) for t in range(88)), [])).ljust(2048, b"\0"))
    open(f"{O}/INTV/Koghi Test.int", "wb").write(swap("cart"))

for d in ("NGP", "POKEMINI", "VB", "INTV"): os.makedirs(f"{O}/{d}", exist_ok=True)
for f in (ngp, pm, vb, intv):
    if len(sys.argv) < 4 or f.__name__ in sys.argv[3:]: f()
