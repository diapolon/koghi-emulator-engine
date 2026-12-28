"""Intestazioni, somme di controllo e disco PlayStation per le ROM di test. Uso: pack.py cartella-lavoro cartella-uscita"""
import sys, struct
if sys.argv[1] == "font78":              # Atari 7800: ogni riga dei caratteri in una pagina, dall'ultima alla prima
    import re
    g = [int(x) for x in re.search(r"= \{(.*)\}", open("gfx.h").read())[1].split(",")]
    open(sys.argv[2], "wb").write(bytes(g[c * 8 + 7 - r] if c < len(g) // 8 else 255 if c >= 80 else 0 for r in range(8) for c in range(256))); sys.exit()
if sys.argv[1] == "ws":                  # programma e dati nella ROM, intestazione in fondo; stampa dove stanno i dati
    d = open(sys.argv[2], "rb").read(); h = struct.unpack("<8I", d[:32]); code = d[h[1] & 255:][:h[2] + h[3]]
    r = bytearray(b"\xff" * 65536 + code.ljust(65536, b"\xff")); r[-16:] = bytes((0xEA, 0, 0, 0, 0xF0, 0, 1, sys.argv[3].endswith("wsc"), 1, 0, 0, 0, 4, 0, 0, 0))
    r[-2:] = struct.pack("<H", sum(r[:-2]) & 0xFFFF); open(sys.argv[3], "wb").write(r); print(h[2], h[3]); sys.exit()
W, O = sys.argv[1:]
rd = lambda n: bytearray(open(f"{W}/{n}.bin", "rb").read())
def save(sub, name, d): open(f"{O}/{sub}/{name}", "wb").write(d)
save("PCE", "Koghi Test.pce", rd("pce"))
r = rd("a78"); h = bytearray(128); h[0] = 1; h[1:10] = b"ATARI7800"; h[17:27] = b"KOGHI TEST"; h[49:53] = struct.pack(">I", len(r)); h[55] = 1; h[100:128] = b"ACTUAL CART DATA STARTS HERE"
save("A7800", "Koghi Test.a78", h + r)
r = rd("snes"); s = sum(r) & 0xFFFF; r[0x7FDC:0x7FE0] = struct.pack("<2H", s ^ 0xFFFF, s); save("SNES", "Koghi Test.sfc", r)
for n, sub, ext, cgb in (("gb", "GB", "gb", 0), ("gbc", "GBC", "gbc", 0x80)):
    r = rd(n); r[0x143] = cgb; x = 0
    for i in range(0x134, 0x14D): x = (x - r[i] - 1) & 255
    r[0x14D] = x; save(sub, "Koghi Test." + ext, r)
for n, sub, reg in (("sms", "SMS", 0x4C), ("gg", "GG", 0x7C)):
    r = rd(n); r[0x7FF0:0x7FF8] = b"TMR SEGA"; r[0x7FFF] = reg
    r[0x7FFA:0x7FFC] = struct.pack("<H", sum(r[:0x7FF0]) & 0xFFFF); save(sub, "Koghi Test." + n, r)
save("MSX", "Koghi Test.rom", rd("msx")[0x4000:0x8000])
d = bytes(rd("zx")[0x8000:0xC000]); h = bytearray(30); h[8:10] = struct.pack("<H", 0xBC00); h[12] = 0x0E; h[29] = 2      # istantanea .z80 versione 3, 128K
e = bytearray(54); e[:2] = struct.pack("<H", 0x8000); e[2] = 4; e[3] = 0x10; assert len(d) == 16384
save("ZX", "Koghi Test.z80", bytes(h) + struct.pack("<H", 54) + bytes(e) + b"".join(struct.pack("<HB", 0xFFFF, p) + (d if p == 5 else bytes(16384)) for p in range(3, 11)))
b = rd("amigaboot").ljust(1024, b"\0"); s = 0                 # dischetto Amiga: somma di controllo del settore di avvio
for w in struct.unpack(">256L", b): s += w; s = (s & 0xFFFFFFFF) + (s >> 32)
b[4:8] = struct.pack(">L", ~s & 0xFFFFFFFF); save("AMIGA", "Koghi Test.adf", (b + rd("amiga")).ljust(901120, b"\0"))
r = rd("md").ljust(131072, b"\0"); r[0x18E:0x190] = struct.pack(">H", sum(struct.unpack(">65280H", r[512:131072])) & 0xFFFF); save("MD", "Koghi Test.md", r)
r = rd("gba").ljust(32768, b"\0"); r[0xBD] = (-(0x19 + sum(r[0xA0:0xBD]))) & 255; save("GBA", "Koghi Test.gba", r)
t = rd("ps"); t = bytes(t.ljust((len(t) + 2047) // 2048 * 2048, b"\0"))
exe = (b"PS-X EXE".ljust(16, b"\0") + struct.pack("<4I", 0x80010000, 0, 0x80010000, len(t)) + bytes(16) + struct.pack("<2I", 0x801FFF00, 0)).ljust(2048, b"\0") + t
def both(v, f): return struct.pack("<" + f, v) + struct.pack(">" + f, v)
def rec(name, lba, size, flags=0):
    b = bytes((0,)) + both(lba, "I") + both(size, "I") + bytes(7) + bytes((flags, 0, 0)) + both(1, "H") + bytes((len(name),)) + name
    b += b"\0" * ((len(b) + 1) % 2); return bytes((len(b) + 1,)) + b
files = [(b"PSX.EXE;1", exe), (b"SYSTEM.CNF;1", b"BOOT = cdrom:\\PSX.EXE;1\r\nTCB = 4\r\nEVENT = 10\r\nSTACK = 801FFF00\r\n")]
sec = {}; lba = 23; d = rec(b"\0", 22, 2048, 2) + rec(b"\1", 22, 2048, 2)
for n, data in files:
    d += rec(n, lba, len(data))
    for i in range(0, len(data), 2048): sec[lba] = data[i:i + 2048]; lba += 1
sec[22] = d; total = max(lba, 200)
pt = b"\1\0" + struct.pack("<I", 22) + b"\1\0\0\0"; sec[18] = pt; sec[20] = b"\1\0" + struct.pack(">I", 22) + b"\0\1\0\0"
pvd = b"\1CD001\1\0" + b"PLAYSTATION".ljust(32) + b"KOGHI TEST".ljust(32) + bytes(8) + both(total, "I") + bytes(32) + both(1, "H") * 2 + both(2048, "H") + both(10, "I") + struct.pack("<2I", 18, 0) + struct.pack(">2I", 20, 0) + rec(b"\0", 22, 2048, 2)
sec[16] = pvd; sec[17] = b"\xffCD001\1"
bcd = lambda v: v // 10 << 4 | v % 10; img = b""
for i in range(total):
    m = i + 150; img += b"\0" + b"\xff" * 10 + b"\0" + bytes((bcd(m // 4500), bcd(m // 75 % 60), bcd(m % 75), 2)) + bytes.fromhex("0000080000000800") + sec.get(i, b"").ljust(2048, b"\0") + bytes(280)
save("PS", "Koghi Test.bin", img)
save("PS", "Koghi Test.cue", b'FILE "Koghi Test.bin" BINARY\r\n  TRACK 01 MODE2/2352\r\n    INDEX 01 00:00:00\r\n')

# ---- scheda arcade: programma, disegni, colori e forme d'onda sono di questo progetto; i nomi dei file sono quelli che la scheda si aspetta
import re, zipfile
gfx = [int(x) for x in re.search(r"= \{(.*)\}", open("gfx.h").read())[1].split(",")]
def lay(px, xoff, yoff, size):  # px(x, y) in verticale -> memoria della scheda, che ha lo schermo coricato
    o = bytearray(size)
    n = len(xoff)
    for ny in range(n):
        for nx in range(n):
            v = px(n - 1 - ny, nx)
            for p in (0, 1):
                if v >> (1 - p) & 1: b = xoff[nx] + yoff[ny] + p * 4; o[b >> 3] |= 0x80 >> (b & 7)
    return o
tiles = bytearray()
for t in range(256):
    def px(x, y, t=t):
        if t < len(gfx) // 8: return 3 if gfx[t * 8 + y] & 0x80 >> x else 0
        return 3 if t >= 80 else 0
    tiles += lay(px, [64, 65, 66, 67, 0, 1, 2, 3], [i * 8 for i in range(8)], 16)
ball = lay(lambda x, y: 3 if (x - 7.5) ** 2 + (y - 7.5) ** 2 < 56 else 0,
           [64, 65, 66, 67, 128, 129, 130, 131, 192, 193, 194, 195, 0, 1, 2, 3], [i * 8 if i < 8 else 256 + (i - 8) * 8 for i in range(16)], 64)
rgb = lambda r, g, b: r | g << 3 | b << 6
pal = [0, rgb(7, 0, 0), rgb(0, 7, 0), rgb(0, 0, 3), rgb(7, 7, 0), rgb(0, 7, 3), rgb(7, 0, 3), rgb(7, 7, 3), rgb(4, 4, 2), rgb(0, 0, 1)]
look = bytearray(256)
for c in range(64): look[c * 4] = 9 if c else 0; look[c * 4 + 3] = c if c < 9 else 7
waves = [[13 if i < 16 else 2 for i in range(32)], [i if i < 16 else 31 - i for i in range(32)], [i // 2 for i in range(32)]] + [[7] * 32] * 5
prg = rd("arc")
files = {"namcopac.6e": prg[:4096], "namcopac.6f": prg[4096:8192], "namcopac.6h": prg[8192:12288], "namcopac.6j": prg[12288:16384],
         "pacman.5e": tiles, "pacman.5f": ball + bytes(4096 - 64), "82s123.7f": bytes(pal).ljust(32, b"\0"), "82s126.4a": look,
         "82s126.1m": bytes(sum(waves, [])), "82s126.3m": bytes(256)}
# FBNeo accetta un file solo con la somma di controllo che conosce: quattro byte in un punto inutilizzato la compensano
import zlib
def fix(d, want, at):
    d = bytearray(d); d[at:at + 4] = bytes(4); base = zlib.crc32(d); rows = []
    for i in range(32):
        e = bytearray(d); e[at + i // 8] |= 1 << i % 8; rows.append((zlib.crc32(e) ^ base, 1 << i))
    need, pick = want ^ base, 0
    for bit in range(32):   # eliminazione di Gauss: quali dei 32 bit accendere
        k = next(i for i, (v, _) in enumerate(rows) if v >> bit & 1); v, m = rows.pop(k)
        rows = [(a ^ v, b ^ m) if a >> bit & 1 else (a, b) for a, b in rows]
        if need >> bit & 1: need ^= v; pick ^= m
    d[at:at + 4] = pick.to_bytes(4, "little"); assert zlib.crc32(d) == want; return d
for n, want, at in (("namcopac.6e", 0xfee263b3, 4092), ("namcopac.6f", 0x39d1fc83, 4092), ("namcopac.6h", 0x02083b03, 4092), ("namcopac.6j", 0x7a36fe55, 4092),
                    ("pacman.5e", 0x0c944964, 4092), ("pacman.5f", 0x958fedf9, 4092), ("82s123.7f", 0x2fc650bd, 28), ("82s126.4a", 0x3eb3a8e4, 252),
                    ("82s126.1m", 0xa9cc86bf, 252), ("82s126.3m", 0x77245b66, 252)):
    assert n[:3] != "nam" or not any(files[n][at:at + 4]) or set(files[n][at:at + 4]) == {255}, "blocco pieno: " + n
    files[n] = fix(files[n], want, at)
for path in ("FBNEO/puckmanb.zip", "MAME/puckman.zip"):
    with zipfile.ZipFile(f"{O}/{path}", "w", zipfile.ZIP_DEFLATED) as z:
        for n, d in files.items(): z.writestr(zipfile.ZipInfo(n, (2026, 1, 1, 0, 0, 0)), bytes(d), zipfile.ZIP_DEFLATED)
