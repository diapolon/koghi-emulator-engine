# Licenze

| Componente | Licenza | Sorgente |
|---|---|---|
| Koghi Emulator Engine | MIT | questo repository |
| FCEUmm | GPL-2.0-or-later | https://github.com/libretro/libretro-fceumm/tree/e0f3086a8104f8fbbe49a2615b10401504a9533f |
| Gambatte | GPL-2.0 | https://github.com/libretro/gambatte-libretro/tree/77f2567d718b8973d02caa2daa8dce4953faf811 |
| mGBA | MPL-2.0 | https://github.com/libretro/mgba/tree/7a12d6d4b9acb14c0ae62c9166b6a2f3d08007f6 |
| Beetle PCE Fast | GPL-2.0-or-later | https://github.com/libretro/beetle-pce-fast-libretro/tree/2de1ce1c3f237b161c126c54ba407990bb86d1e9 |
| PCSX ReARMed | GPL-2.0-or-later | https://github.com/libretro/pcsx_rearmed/tree/7b0e8f8fadfbce3d170d195b9d9eecaabfa08c8e |
| Snes9x | solo uso non commerciale | https://github.com/libretro/snes9x/tree/fae2fea08f74180759ef540ee94259213f503480 |
| Genesis Plus GX | solo uso non commerciale | https://github.com/libretro/Genesis-Plus-GX/tree/b9c2316441978d4015ba30e9a95d9b0e6f8ee981 |
| FinalBurn Neo | solo uso non commerciale | https://github.com/libretro/FBNeo/tree/d15071abf14191eebb4a5d7c7147398edcf237c8 |
| MAME 2003-Plus | solo uso non commerciale | https://github.com/libretro/mame2003-plus-libretro/tree/d41198a39d3325cbab613a21e8226f6c94b90059 |
| Beetle VB | GPL-2.0-or-later | https://github.com/libretro/beetle-vb-libretro/tree/d5ae54c8e23b |
| Beetle NeoPop | GPL-2.0-or-later | https://github.com/libretro/beetle-ngp-libretro/tree/a50d5ac288a8 |
| Beetle WonderSwan | GPL-2.0-or-later | https://github.com/libretro/beetle-wswan-libretro/tree/4b01295838ea |
| PokeMini | GPL-3.0-or-later | https://github.com/libretro/PokeMini/tree/132111b76343 |
| Stella 2014 | GPL-2.0 | https://github.com/libretro/stella2014-libretro/tree/7d1361e407e6 |
| ProSystem | GPL-2.0-or-later | https://github.com/libretro/prosystem-libretro/tree/8a88014287c7 |
| Handy | zlib | https://github.com/libretro/libretro-handy/tree/bc55d462f0b2 |
| Gearcoleco | GPL-3.0-or-later | https://github.com/drhelius/Gearcoleco/tree/2805e70fd56c |
| FreeIntv | GPL-2.0-or-later | https://github.com/libretro/FreeIntv/tree/ef3e0fe322be |
| Fuse | GPL-3.0 | https://github.com/libretro/fuse-libretro/tree/e997e2bc32c8 |
| ROM ZX Spectrum (in Fuse) | © Amstrad, distribuzione permessa | https://github.com/libretro/fuse-libretro/tree/e997e2bc32c8 |
| blueMSX | GPL-2.0-or-later | https://github.com/libretro/blueMSX-libretro/tree/e3086eb5d36d |
| C-BIOS | BSD-2-Clause | https://cbios.sourceforge.net |
| VICE | GPL-2.0-or-later | https://github.com/libretro/vice-libretro/tree/76cde0b2cc4e |
| Open ROMs (Commodore 64) | LGPL-3.0-or-later, MIT | https://github.com/MEGA65/open-roms/tree/ad178dbe4d48cd6a317737a8e0e7e662f7e33d32 |
| PUAE | GPL-2.0-or-later | https://github.com/libretro/libretro-uae/tree/cf9ae8b26fdb9a8c81f49cb4cc2345df9e758c53 |
| AROS Kickstart (in PUAE) | AROS Public License 1.1 | https://github.com/aros-development-team/AROS |
| HRTmon (in PUAE) | GPL-2.0-or-later | https://aminet.net/package/dev/debug/HRTmon |
| DOSBox Pure | GPL-3.0-or-later nel complesso | https://github.com/libretro/dosbox-pure/tree/e39497e7c2a32c67c26e6598dd14f6d58c384bfd |
| ScummVM | GPL-3.0-or-later | https://github.com/scummvm/scummvm/tree/7d2709da5136866589f7602f5f5a7b17de03420e |
| Roland_SC-55.sf2 (in ScummVM) | GPL-3.0-or-later | https://github.com/scummvm/scummvm/tree/7d2709da5136866589f7602f5f5a7b17de03420e |
| SDL2 | zlib | https://github.com/libsdl-org/SDL/tree/release-2.30.11 |
| SDL_ttf | zlib | https://github.com/libsdl-org/SDL_ttf/tree/release-2.24.0 |
| SDL_image | zlib | https://github.com/libsdl-org/SDL_image/tree/release-2.8.4 |
| FreeType | FTL | https://freetype.org |
| Kotlin | Apache-2.0 | https://github.com/JetBrains/kotlin |
| Nunito | OFL-1.1 | https://fonts.google.com/specimen/Nunito |

Ogni core è un file separato (`lib*_libretro.so`), caricato solo per il suo sistema.
Le immagini dei giochi non sono incluse: si scaricano su richiesta dalle miniature libretro e restano dei rispettivi proprietari. I nomi vengono dal database libretro (CC BY-SA 4.0).

Il codice di Koghi Emulator Engine è sotto licenza MIT (`LICENSE`), comprese le parti nate in Mosaik, dello stesso autore. Il **pacchetto completo** segue però anche le licenze dei suoi core: Snes9x, Genesis Plus GX, FinalBurn Neo e MAME 2003-Plus sono solo per uso non commerciale, quindi non si può vendere, né ci si possono mettere pubblicità o richieste di donazioni.

Software di sistema contenuto nel pacchetto: ROM dello ZX Spectrum (© Amstrad, che ne permette la distribuzione ma non la vendita; le varianti Timex e +3e sono descritte nello stesso testo), C-BIOS per MSX, Open ROMs per Commodore 64, AROS per Amiga. Non ci sono BIOS originali di MSX, Commodore, Amiga o console, e i file di WHDLoad sono stati tolti da PUAE.

Di ScummVM ci sono i motori scelti dai suoi autori per i dispositivi piu' lenti (`lite_engines.list`).

Le ROM di prova in `assets-src/Test` sono scritte per questo progetto (sorgenti in `tools/prove`). Quelle NES e PC Engine contengono parti della libreria di cc65 (zlib), quelle Game Boy, Master System e Game Gear parti della libreria di SDCC (GPL-2.0 con eccezione per i programmi compilati). Quella Lynx contiene il caricatore di cc65 (zlib) e quella Commodore 64 parti della sua libreria. I file in `assets-src/Test/Bios` non sono BIOS delle console: sono piccoli programmi di avvio scritti qui, usati solo dalle ROM di prova.

Modifiche ai core, tutte in `native/patches`: Beetle NeoPop (salvataggi), MAME 2003-Plus (classifiche senza cartella), Genesis Plus GX (memoria del Sega CD), ScummVM (audio e attese), VICE (ROM libere o dell'utente), PUAE (senza WHDLoad).

I testi completi sono in `assets-src/Licences` e nell'app (Impostazioni → Licenze); li prepara `tools/licences.py`.

`puckman.zip` e `puckmanb.zip` in `assets-src/Test` hanno i nomi e le somme di controllo che gli emulatori si aspettano, ma il contenuto è scritto da `tools/prove`: non c'è codice del gioco originale.

I nomi di console, computer e programmi sono dei rispettivi proprietari e servono solo a dire che cosa viene emulato. Il progetto non è collegato né approvato da loro.
