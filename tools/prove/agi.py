"""Prova per ScummVM: un piccolo gioco AGI scritto da zero (logica, disegno e musica). Uso: agi.py cartella"""
import sys, os, struct
out = sys.argv[1]; os.makedirs(out, exist_ok=True)
KEY = b"Avis Durgan"
crypt = lambda d: bytes(c ^ KEY[i % 11] for i, c in enumerate(d))
# ---- disegno: cornice, otto colori, tre righe di prova
pic = bytearray()
def line(c, *p): pic.extend((0xF0, c, 0xF6)); [pic.extend(xy) for xy in p]
def fill(c, x, y): pic.extend((0xF0, c, 0xF8, x, y))
line(0, (0, 0), (159, 0), (159, 167), (0, 167), (0, 0)); fill(0, 80, 80)
for i, c in enumerate((4, 2, 1, 14, 3, 5, 15, 7)):
    x = 16 + i * 16
    for k in range(16): line(c, (x + k, 60), (x + k, 99))
for k in range(0, 40, 2): line(15, (60 + k, 110), (60 + k, 130))
line(15, (2, 2), (157, 2), (157, 165), (2, 165), (2, 2)); pic.append(0xFF)
# ---- musica: scala di do sul primo canale, basso sul secondo
def note(ticks, hz, vol):
    f = round(111860 / hz) if hz else 1
    return struct.pack("<H", ticks) + bytes((f >> 4 & 63, 0x80 | f & 15, 0x90 | (15 - vol)))
scale = [262, 294, 330, 349, 392, 440, 494, 523]
v1 = b"".join(note(18, h, 12) for h in scale + scale[::-1]); v2 = b"".join(note(36, h / 2, 9) for h in (262, 330, 392, 523) * 2)
v = [v1, v2, note(1, 0, 0), note(1, 0, 0)]; v = [x + b"\xff\xff" for x in v]
snd = b""; at = 8
for x in v: snd += struct.pack("<H", at); at += len(x)
snd += b"".join(v)
# ---- logica
msgs = [b"SCUMMVM", b"KOGHI TEST", b"SELECT: KEYS   MENU: BACK", b" *"]
first = bytes((0x0C, 40, 0x03, 10, 1, 0x03, 43, 21, 0x03, 44, 1, 0x03, 45, 4, 0x03, 40, 1, 0x18, 40, 0x19, 40, 0x1B, 40, 0x1A, 0x77, 0x62, 1, 0x0C, 41,
               0x6D, 15, 0, 0x67, 3, 16, 1, 0x67, 4, 15, 2, 0x67, 19, 7, 3))
again = bytes((0x0D, 41, 0x63, 1, 41))
# a ogni giro una stellina fa un passo a destra; in fondo si cancella la riga e si ricomincia
move = bytes((0x68, 43, 44, 45, 0x01, 44)); wrap = bytes((0x03, 44, 1, 0x69, 21, 21, 0))
code = b"\xff\xfd\x07" + bytes((40,)) + b"\xff" + struct.pack("<H", len(first)) + first + b"\xff\x07" + bytes((41,)) + b"\xff" + struct.pack("<H", len(again)) + again + move + b"\xff\x01" + bytes((44, 37)) + b"\xff" + struct.pack("<H", len(wrap)) + wrap + b"\0"
text = b""; off = []; base = 2 + 2 * len(msgs)
for m in msgs: off.append(base + len(text)); text += m + b"\0"
logic = struct.pack("<H", len(code)) + code + bytes((len(msgs),)) + struct.pack("<H", base + len(text)) + b"".join(struct.pack("<H", o) for o in off) + crypt(text)
vol = b""; dirs = {}
def add(kind, n, d):
    global vol
    a = len(vol); vol += b"\x12\x34\0" + struct.pack("<H", len(d)) + d
    t = dirs.setdefault(kind, bytearray(b"\xff" * 768)); t[n * 3:n * 3 + 3] = bytes((a >> 16 & 15, a >> 8 & 255, a & 255))
view = bytes((1, 1, 1, 0, 0)) + struct.pack("<H", 7) + bytes((1, 3, 0)) + bytes((1, 1, 0, 0))       # una figura vuota di un punto
for n in range(1): add("LOGDIR", n, logic)
add("PICDIR", 1, bytes(pic)); add("SNDDIR", 1, snd); add("VIEWDIR", 0, view)
obj = struct.pack("<HB", 3, 16) + struct.pack("<HB", 3, 0) + b"?\0"
files = {"VOL.0": vol, "OBJECT": crypt(obj), "WORDS.TOK": b"\0\x34" + b"\0\0" * 25 + b"\0" + bytes((ord("a") ^ 0x7F | 0x80,)) + b"\0\0" + b"\0", **{k: bytes(d) for k, d in dirs.items()}}
for n, d in files.items(): open(f"{out}/{n}", "wb").write(d)
