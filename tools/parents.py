#!/usr/bin/env python3
"""Per ogni gioco arcade, gli altri archivi che gli servono (originale di un clone, BIOS della scheda), presi dai sorgenti dei core.
Uso: python3 tools/parents.py   ->  assets-src/Dats/<sistema>.parents.tsv"""
import re, pathlib
R = pathlib.Path(__file__).resolve().parent.parent
def save(sys, d):
    (R / f"assets-src/Dats/{sys}.parents.tsv").write_text("".join(f"{k}\t{' '.join(v)}\n" for k, v in sorted(d.items()) if v))
    print(sys, sum(1 for v in d.values() if v))
fb = {}
for f in (R / "native/src/fbneo/src/burn/drv").rglob("*.cpp"):
    for m in re.finditer(r'struct\s+BurnDriver[DX]?\s+\w+\s*=\s*\{\s*"([^"]+)"\s*,\s*(NULL|"[^"]*")\s*,\s*(NULL|"[^"]*")', f.read_text("latin-1")):
        fb[m[1].lower()] = [x.strip('"').lower() for x in m.groups()[1:] if x not in ("NULL", '""')]
save("fbneo", fb)
ma = {}
for f in (R / "native/src/mame2003_plus/src/drivers").glob("*.c"):
    for m in re.finditer(r'^\s*GAME[BCX]*\(\s*[^,]+,\s*(\w+)\s*,\s*(\w+)\s*,', f.read_text("latin-1"), re.M):
        ma[m[1]] = [] if m[2] == "0" else [m[2]]
save("mame", ma)
