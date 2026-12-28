"""Testi delle licenze dentro l'app (assets-src/Licences) e tabella di LICENSES.md, dai sorgenti scaricati in native/src.
Uso: python3 tools/licences.py     Va rifatto quando si aggiunge o si aggiorna un componente."""
import os, re, hashlib, shutil
os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
S, X, O = "native/src/", "licences-src/", "assets-src/Licences/"
L = "https://github.com/libretro/"
pins = {m[1]: (m[2].replace("$L/", L).replace("$S/", "https://github.com/libsdl-org/"), m[3]) for m in re.finditer(r"^get (\S+) (\S+) (\S+)", open("native/build.sh").read(), re.M)}
NC = "solo uso non commerciale"
T = [  # nome, licenza, testo, cartella in native/src o indirizzo
    ("Koghi Emulator Engine", "MIT", "LICENSE", "questo repository"),
    ("FCEUmm", "GPL-2.0-or-later", S + "fceumm/Copying", "fceumm"), ("Gambatte", "GPL-2.0", S + "gambatte/COPYING", "gambatte"), ("mGBA", "MPL-2.0", S + "mgba/LICENSE", "mgba"),
    ("Beetle PCE Fast", "GPL-2.0-or-later", S + "mednafen_pce_fast/COPYING", "mednafen_pce_fast"), ("PCSX ReARMed", "GPL-2.0-or-later", S + "pcsx_rearmed/COPYING", "pcsx_rearmed"),
    ("Snes9x", NC, S + "snes9x/LICENSE", "snes9x"), ("Genesis Plus GX", NC, S + "genesis_plus_gx/LICENSE.txt", "genesis_plus_gx"),
    ("FinalBurn Neo", NC, S + "fbneo/src/license.txt", "fbneo"), ("MAME 2003-Plus", NC, S + "mame2003_plus/LICENSE.md", "mame2003_plus"),
    ("Beetle VB", "GPL-2.0-or-later", S + "mednafen_vb/COPYING", "mednafen_vb"), ("Beetle NeoPop", "GPL-2.0-or-later", S + "mednafen_ngp/COPYING", "mednafen_ngp"),
    ("Beetle WonderSwan", "GPL-2.0-or-later", S + "mednafen_wswan/COPYING", "mednafen_wswan"), ("PokeMini", "GPL-3.0-or-later", S + "pokemini/LICENSE", "pokemini"),
    ("Stella 2014", "GPL-2.0", S + "stella2014/stella/license.txt", "stella2014"), ("ProSystem", "GPL-2.0-or-later", S + "prosystem/License.txt", "prosystem"),
    ("Handy", "zlib", S + "handy/lynx/license.txt", "handy"), ("Gearcoleco", "GPL-3.0-or-later", S + "gearcoleco/LICENSE", "gearcoleco"), ("FreeIntv", "GPL-2.0-or-later", S + "freeintv/LICENSE", "freeintv"),
    ("Fuse", "GPL-3.0", S + "fuse/LICENSE", "fuse"), ("ROM ZX Spectrum (in Fuse)", "© Amstrad, distribuzione permessa", S + "fuse/fuse/roms/README.copyright", "fuse"),
    ("blueMSX", "GPL-2.0-or-later", S + "bluemsx/license.txt", "bluemsx"), ("C-BIOS", "BSD-2-Clause", "assets-src/Cores/bluemsx/Machines/MSX - C-BIOS/cbios.txt", "https://cbios.sourceforge.net"),
    ("VICE", "GPL-2.0-or-later", S + "vice_x64/COPYING", "vice_x64"), ("Open ROMs (Commodore 64)", "LGPL-3.0-or-later, MIT", "native/openroms/LICENSE", "https://github.com/MEGA65/open-roms/tree/ad178dbe4d48cd6a317737a8e0e7e662f7e33d32"),
    ("PUAE", "GPL-2.0-or-later", S + "puae/COPYING", "puae"), ("AROS Kickstart (in PUAE)", "AROS Public License 1.1", X + "aros.txt", "https://github.com/aros-development-team/AROS"),
    ("HRTmon (in PUAE)", "GPL-2.0-or-later", X + "GPL-2.0.txt", "https://aminet.net/package/dev/debug/HRTmon"),
    ("DOSBox Pure", "GPL-3.0-or-later nel complesso", X + "GPL-3.0.txt", "dosbox_pure"), ("ScummVM", "GPL-3.0-or-later", S + "scummvm/COPYING", "scummvm"),
    ("Roland_SC-55.sf2 (in ScummVM)", "GPL-3.0-or-later", X + "soundfont.txt", "scummvm"),
    ("SDL2", "zlib", S + "sdl/LICENSE.txt", "sdl"), ("SDL_ttf", "zlib", S + "sdl_ttf/LICENSE.txt", "sdl_ttf"), ("SDL_image", "zlib", S + "sdl_image/LICENSE.txt", "sdl_image"),
    ("FreeType", "FTL", X + "freetype-ftl.txt", "https://freetype.org"), ("Kotlin", "Apache-2.0", X + "apache-2.0.txt", "https://github.com/JetBrains/kotlin"),
    ("Nunito", "OFL-1.1", X + "nunito-ofl.txt", "https://fonts.google.com/specimen/Nunito"),
    ("GPL 2, testo", "", X + "GPL-2.0.txt", ""), ("GPL 3, testo", "", X + "GPL-3.0.txt", ""), ("LGPL 3, testo", "", X + "LGPL-3.0.txt", ""),
]
def link(s):
    if s not in pins: return s
    u, c = pins[s]; return f"{u}/tree/{c}"
shutil.rmtree(O, ignore_errors=True); os.makedirs(O)
rows, seen = [], {}
for name, lic, src, where in T:
    d = open(src, "rb").read(); h = hashlib.md5(d).hexdigest()
    if h not in seen: seen[h] = re.sub(r"[^a-z0-9]+", "-", name.lower()).strip("-") + ".txt"; open(O + seen[h], "wb").write(d)
    rows.append(f"{name}\t{lic}\t{seen[h]}\t{link(where)}")
# Le librerie comprese nei core: ogni testo di licenza trovato nei loro sorgenti, una volta sola.
skip = re.compile(r"/(test|tests|visualtest|docs?|platforms/(?!libretro)|devtools|dists|ports|android|wii|gx|vita|switch|3ds|psp|ios)/", re.I)
o = "Notices of the libraries included in the emulator cores. Each text is listed once, with one of the places where it is used.\n"; n = 0
for d, _, fs in sorted(os.walk(S)):
    for f in sorted(fs):
        p = os.path.join(d, f)
        if not re.match(r"(licen[sc]e|copying|copyright|notice)([-._].*)?$", f, re.I) or f.endswith((".c", ".h", ".cpp", ".html", ".py", ".png", ".info", ".lua", ".po")) or skip.search(p[len(S) - 1:]): continue
        b = open(p, "rb").read(); t = b.decode("utf-8", "replace").replace("\r", ""); k = hashlib.md5(re.sub(r"\s+", "", t).encode()).hexdigest()
        if hashlib.md5(b).hexdigest() in seen or k in seen or len(b) > 60000 or re.search(r"GNU (LESSER |LIBRARY )?GENERAL PUBLIC LICENSE\s+Version", t[:900]): continue
        seen[k] = 1; n += 1; o += f"\n{'=' * 60}\n{p[len(S):]}\n{'=' * 60}\n{t}\n"
open(O + "librerie.txt", "w").write(o); rows.append("Librerie dentro i core\t\tlibrerie.txt\t")
open(O + "elenco.tsv", "w").write("\n".join(rows) + "\n")
md = open("LICENSES.md").read(); a = "| Componente | Licenza | Sorgente |\n|---|---|---|\n"; i = md.index(a) + len(a); j = md.index("\n\n", i)
open("LICENSES.md", "w").write(md[:i] + "\n".join(f"| {r.split(chr(9))[0]} | {r.split(chr(9))[1]} | {r.split(chr(9))[3]} |" for r in rows if r.split("\t")[1]) + md[j:])
print(n, "testi di librerie,", len(o) // 1024, "KB;", len(os.listdir(O)), "file")
