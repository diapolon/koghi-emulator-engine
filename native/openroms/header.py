"""Le ROM libere come sorgente C. Uso: header.py cartella uscita.h"""
import sys
o = "/* open-roms, LGPL-3.0-or-later: vedi native/openroms */\n"
for n in ("kernal_generic", "basic_generic", "chargen_openroms"):
    d = open(f"{sys.argv[1]}/{n}.rom", "rb").read()
    o += f"static unsigned char open_{n.split('_')[0]}[] = {{" + ",".join(map(str, d)) + "};\n"
open(sys.argv[2], "w").write(o)
