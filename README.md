# Koghi Emulator Engine

Motore di emulazione per console Android con gamepad, basato sul runner libretro di
[Mosaik CFW](https://github.com/diapolon/mosaik_cfw). Ogni sistema compare fra le app come una voce a sé:
qualsiasi launcher lo mostra separato, Koghi Game Launcher nella sezione Emulatori.

31 sistemi. La prima volta sono accesi i più comuni, gli altri si accendono da *Impostazioni → Sistemi*.
Qui c'è solo il codice sorgente: l'app si scaricherà dal Play Store.
Android 8 o successivo, arm64; compilata per Android 16. *A libretro emulation engine for Android gamepad consoles; every system shows up as its own app.*

**Giochi e BIOS originali non sono inclusi e non vanno chiesti qui.** Dentro ci sono solo programmi di prova scritti per questo
progetto e ROM di sistema libere (AROS, C-BIOS, Open ROMs) o di cui è permessa la distribuzione (ZX Spectrum).

## Uso

1. Aprire *Koghi Emulator Engine* e scegliere una cartella qualsiasi, per esempio `Koghi` sulla scheda. Se è vuota l'app chiede se
   prepararla e crea `Roms` (con una cartella per sistema, vedi *Sistemi*), `Bios`, `Saves` e `Images`. Se è già pronta la usa com'è.
2. Mettere i giochi in `Roms` e gli eventuali BIOS in `Bios`. Salvataggi e immagini si copiano lì da soli.

Una raccolta che sta altrove si aggiunge da *Altre cartelle dei giochi*. Senza scegliere niente si usa la cartella dell'app,
`Android/media/it.koghisoft.engine`, ma **disinstallandola si perdono i salvataggi**.

L'app non chiede l'accesso a tutti i file. Android non dà un percorso ai file delle cartelle scelte, quindi un gioco si copia dentro
l'app la prima volta che si apre: subito per una cartuccia, qualche secondo per un CD. Le copie dei giochi meno usati si cancellano da
sole oltre i 4 GB. I giochi messi nella cartella dell'app non vengono copiati. L'originale non si modifica mai: se un programma scrive
su un dischetto, la versione modificata va fra i salvataggi.

| Tasto | Negli elenchi | Nel gioco |
|---|---|---|
| A / B | Gioca o riprende / chiude | del gioco |
| X | Ricomincia da capo | del gioco |
| L1 R1 / L2 R2 | Pagina / lettera | del gioco |
| Indietro, oppure Select + Start | | Menu: stati, proporzioni, filtri, comandi |

Sui computer **Select apre la tastiera** (sul telefono il tasto *Tasti*): croce per scegliere, A scrive,
B chiude, X spazio, Y la sposta in alto o in basso, L1 Shift, R1 cancella, Start invio. Funziona anche una tastiera vera.
R1 sul Commodore 64 cambia la porta del joystick: alcuni giochi usano la 1.

Le cartucce MSX vanno con il BIOS libero incluso. Dischi e cassette vogliono quelli originali in `Bios/MSX`:
`MSX2P.rom`, `MSX2PEXT.rom` e, per i dischi, `PANASONICDISK.rom`.

Su Amiga, DOS e ScummVM c'e' il **mouse**: levetta destra (in ScummVM la sinistra o la croce) con L2 e R2 per i pulsanti; sul
telefono il dito sullo schermo, un tocco per il clic, due dita per il destro, due tocchi tenendo il secondo per trascinare.

- **Amiga**: `.adf` e simili in `Roms/AMIGA`. Senza Kickstart parte AROS, con cui molti giochi non vanno. I pacchetti WHDLoad
  (`.lha`) non sono supportati, perché vogliono file di AmigaOS non liberi.
- **DOS**: uno zip o una cartella per gioco in `Roms/DOS`. Il tasto MENU della tastiera apre quello di DOSBox Pure.
- **ScummVM**: una cartella per gioco in `Roms/SCUMMVM`. Non ha gli stati: si salva dal menu del gioco.

Il **Commodore 64** parte con ROM libere, compatibili con molti programmi ma non con tutti. Mettendo in `Bios/C64` quelle
originali (`kernal`, `basic`, `chargen`) usa quelle. I dischi `.d64` vogliono comunque `dos1541`, il programma del lettore.

Uscendo con Home la partita si salva da sola.

## Sistemi

In grassetto i BIOS senza cui il sistema non parte.

| Sistema | Cartella | File | BIOS in `Bios` | Emulatore |
|---|---|---|---|---|
| Amiga | `AMIGA` | .adf .adz .dms .hdf .hdz .m3u .zip | Kickstart, consigliato (`kick34005.A500`, `kick40068.A1200`) | PUAE |
| Atari 2600 | `A2600` | .a26 .bin |  | Stella 2014 |
| Atari 7800 | `A7800` | .a78 .bin |  | ProSystem |
| Atari Lynx | `LYNX` | .lnx .lyx .o |  | Handy |
| ColecoVision | `COLECO` | .col .cv .rom .zip | **`colecovision.rom`** | Gearcoleco |
| Commodore 64 | `C64` | .d64 .t64 .tap .prg .crt .g64 .d81 .zip | `dos1541`, solo per `.d64` e `.g64` | VICE |
| DOS | `DOS` | .zip .dosz .exe .com .bat .iso .chd .cue .img .ima .vhd .m3u .conf |  | DOSBox Pure |
| FinalBurn Neo | `FBNEO` | .zip .7z | `neogeo.zip`, per i giochi Neo Geo | FinalBurn Neo |
| Game Boy | `GB` | .gb .dmg .zip |  | Gambatte |
| Game Boy Advance | `GBA` | .gba .zip | `gba_bios.bin`, facoltativo | mGBA |
| Game Boy Color | `GBC` | .gbc .gb .zip |  | Gambatte |
| Game Gear | `GG` | .gg .zip |  | Genesis Plus GX |
| Intellivision | `INTV` | .int .bin .rom | **`exec.bin`** e **`grom.bin`** | FreeIntv |
| MAME 2003+ | `MAME` | .zip | `neogeo.zip` in `Roms/MAME`, per i giochi Neo Geo | MAME 2003-Plus |
| Master System | `SMS` | .sms .sg .zip |  | Genesis Plus GX |
| MSX | `MSX` | .rom .mx1 .mx2 .dsk .cas .zip | solo per dischi e cassette, vedi sotto | blueMSX |
| Neo Geo Pocket | `NGP` | .ngp .ngc .ngpc .npc .zip |  | Beetle NeoPop |
| Nintendo NES | `NES` | .nes .fds .unf .unif .zip | `disksys.rom`, solo per `.fds` | FCEUmm |
| PC Engine | `PCE` | .pce .zip |  | Beetle PCE Fast |
| PC Engine CD | `PCECD` | .chd .cue .ccd .m3u | **`syscard3.pce`** | Beetle PCE Fast |
| PlayStation | `PS` | .chd .cue .pbp .m3u | `scph5501.bin`, facoltativo | PCSX ReARMed |
| Pokémon mini | `POKEMINI` | .min |  | PokeMini |
| ScummVM | `SCUMMVM` | .scummvm |  | ScummVM |
| Sega CD | `SEGACD` | .chd .cue .iso .m3u | **`bios_CD_U.bin`**, `_E` o `_J` | Genesis Plus GX |
| Sega Mega Drive | `MD` | .md .gen .smd .bin .zip |  | Genesis Plus GX |
| SG-1000 | `SG1000` | .sg .sc .zip |  | Genesis Plus GX |
| Super Nintendo | `SNES` | .sfc .smc .fig .swc .bs .zip |  | Snes9x |
| Virtual Boy | `VB` | .vb .vboy |  | Beetle VB |
| WonderSwan | `WS` | .ws |  | Beetle WonderSwan |
| WonderSwan Color | `WSC` | .wsc |  | Beetle WonderSwan |
| ZX Spectrum | `ZX` | .tzx .tap .z80 .sna .szx .rzx .scl .trd .dsk .zip |  | Fuse |

## Compilare

    NDK=... native/build.sh arm64-v8a                    # scarica i sorgenti alle versioni fissate e li compila
    ANDROID_HOME=... KOTLIN_HOME=... ./build.sh arm64-v8a

I core già in `native/out/` non si ricompilano: dopo aver cambiato una patch va cancellato il file del core.

- `native/mosaik/`: motore e parti comuni di Mosaik (commit di partenza in `COMMIT`); le aggiunte per Android sono sotto `__ANDROID__`
- `native/openroms/`: ROM libere del Commodore 64
- `native/patches/`: modifiche ai core, applicate da `build.sh`
- `native/engine.c`: ciò che serve in più su Android
- `app/`: elenchi e impostazioni; `Shelf.kt` è tutto l'accesso ai file
- `tools/parents.py`: ricava dai sorgenti di FBNeo e MAME gli archivi che servono a ogni gioco (originale di un clone, BIOS)
- `native/mosaik/runner/measure.h`: misure sullo schermo e prova automatica degli emulatori
- `TouchPad.kt`: comandi a schermo, mostrati quando non c'è un gamepad
- `Covers.kt`: scarica le immagini dalle miniature libretro in `Images/<sistema>/<nome della ROM>.png`. Un'immagine messa a mano con lo stesso nome (png, jpg, webp) vale uguale
- `tools/prove/build.sh`: compila le ROM di prova contenute nell'app (`assets-src/Test`), scritte per questo progetto. Si nascondono dalle impostazioni

La chiave di firma non è nel repository: `build.sh` ne crea una locale per le prove, oppure si indica la propria con `KS` e `KS_PASS`. `tools/licences.py` rigenera i testi
delle licenze contenuti nell'app.

## Licenze

Il codice di questo progetto è [MIT](LICENSE). Ogni emulatore conserva la sua licenza: elenco e sorgenti in
[LICENSES.md](LICENSES.md), testi completi nell'app in *Impostazioni → Licenze*.

Snes9x, Genesis Plus GX, FinalBurn Neo e MAME 2003-Plus sono solo per uso non commerciale: **il pacchetto completo non può essere
venduto**, né contenere pubblicità o chiedere donazioni.

[Novità](CHANGELOG.md) · [Privacy](PRIVACY.md) · [Contribuire](CONTRIBUTING.md)
