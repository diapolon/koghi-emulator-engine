"""Icone degli emulatori: sagome generiche e una sigla, niente marchi. Uso: python3 tools/icons.py Nunito.ttf"""
import sys, os
from PIL import Image, ImageDraw, ImageFont
S = [('Nes', 'Nintendo NES', 'NES', 'c23b32', 'cart'), ('Snes', 'Super Nintendo', 'SNES', '6b5ca5', 'cart'), ('Gb', 'Game Boy', 'GB', '6e7f3a', 'hand'), ('Gbc', 'Game Boy Color', 'GBC', '2f8f6b', 'hand'), ('Gba', 'Game Boy Advance', 'GBA', '4450b0', 'wide'), ('Md', 'Mega Drive', 'MD', '2b5c9e', 'cart'), ('Sms', 'Master System', 'SMS', 'a8324a', 'cart'), ('Gg', 'Game Gear', 'GG', '3a7c94', 'wide'), ('Pce', 'PC Engine', 'PCE', 'c9702b', 'card'), ('Ps', 'PlayStation', 'PS1', '5a6472', 'disc'), ('Fbneo', 'FinalBurn Neo', 'FBN', 'd0932b', 'arcade'), ('Mame', 'MAME 2003+', 'MAME', '7a4a9c', 'arcade'), ('Vb', 'Virtual Boy', 'VB', '8c2230', 'wide'), ('Pokemini', 'Pokémon mini', 'PM', '5f8a3c', 'hand'), ('Sg1000', 'SG-1000', 'SG', '4a6a8a', 'cart'), ('Segacd', 'Sega CD', 'SCD', '264a80', 'disc'), ('Pcecd', 'PC Engine CD', 'PCD', 'a85a20', 'disc'), ('Ngp', 'Neo Geo Pocket', 'NGP', '3d6fa8', 'wide'), ('Ws', 'WonderSwan', 'WS', '6a7078', 'wide'), ('Wsc', 'WonderSwan Color', 'WSC', '2f8a9c', 'wide'), ('A2600', 'Atari 2600', '2600', '8a5a34', 'cart'), ('A7800', 'Atari 7800', '7800', '9c4a3a', 'cart'), ('Lynx', 'Atari Lynx', 'LYNX', 'b07a2a', 'wide'), ('Coleco', 'ColecoVision', 'COL', '3f4a5c', 'cart'), ('Intv', 'Intellivision', 'INT', '7a5a2c', 'cart'), ('C64', 'Commodore 64', 'C64', '6a5aa8', 'keys'), ('Zx', 'ZX Spectrum', 'ZX', '3a3f48', 'keys'), ('Msx', 'MSX', 'MSX', '2a6e8c', 'keys'), ('Amiga', 'Amiga', 'AMI', '9a4b3c', 'keys'), ('Dos', 'DOS', 'DOS', '35507a', 'keys'), ('Scummvm', 'ScummVM', 'SVM', '4e7a3a', 'keys'), ('Engine', '', 'K', 'f2b84b', 'cart')]
R = os.path.join(os.path.dirname(__file__), "../app/src/main/res")
N = 432; K = 4
for d in ("mipmap-xxxhdpi", "mipmap-anydpi-v26"): os.makedirs(f"{R}/{d}", exist_ok=True)
colors = ""
for name, _, short, col, kind in S:
    n = name.lower()
    m = Image.new("L", (N * K, N * K)); d = ImageDraw.Draw(m); c = N * K / 2; q = lambda v: v * K
    box = lambda w, h, r, y=0: d.rounded_rectangle((c - q(w) / 2, c - q(h) / 2 + q(y), c + q(w) / 2, c + q(h) / 2 + q(y)), q(r), fill=70)
    if kind == "cart":
        box(190, 200, 18)
        for i in range(5): d.rectangle((c - q(62) + i * q(27), c + q(78), c - q(48) + i * q(27), c + q(101)), fill=0)
    elif kind == "hand": box(150, 226, 20)
    elif kind == "wide": box(232, 138, 46)
    elif kind == "arcade":
        d.polygon([(c + q(x), c + q(y)) for x, y in ((-78, -118), (78, -118), (78, 0), (100, 34), (100, 118), (-100, 118), (-100, 34), (-78, 0))], fill=70)
    elif kind == "keys":
        box(240, 150, 16)
        for y in range(3):
            for x in range(8): d.rounded_rectangle((c - q(106) + x * q(27), c + q(-56) + y * q(40), c - q(84) + x * q(27), c + q(-24) + y * q(40)), q(5), fill=30)
    elif kind == "card": box(160, 206, 12)
    else:
        d.ellipse((c - q(112), c - q(112), c + q(112), c + q(112)), fill=70)
    size = {1: 150, 2: 118, 3: 88, 4: 70}[len(short)]
    f = ImageFont.truetype(sys.argv[1], q(size)); f.set_variation_by_axes([900])
    t = Image.new("L", m.size); ImageDraw.Draw(t).text((c, c), short, font=f, fill=255, anchor="mm")
    m.paste(255, (0, 0), t)
    out = Image.new("RGBA", (N, N), "white" if n != "engine" else "#1a1405"); out.putalpha(m.resize((N, N), Image.LANCZOS))
    out.save(f"{R}/mipmap-xxxhdpi/fg_{n}.png", optimize=True)
    colors += f'    <color name="c_{n}">#{col}</color>\n'
    open(f"{R}/mipmap-anydpi-v26/ic_{n}.xml", "w").write(f'''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/c_{n}" />
    <foreground android:drawable="@mipmap/fg_{n}" />
</adaptive-icon>
''')
open(f"{R}/values/icons.xml", "w").write(f'<?xml version="1.0" encoding="utf-8"?>\n<resources>\n{colors}</resources>\n')
