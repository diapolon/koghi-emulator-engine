#!/usr/bin/env bash
# Compila le ROM di test. Servono: cc65 sdcc gcc-m68k-linux-gnu gcc-mipsel-linux-gnu gcc-arm-none-eabi bcc, e asl con p2bin (macro assembler AS)
# Uso: ASL=/percorso/asl tools/prove/build.sh     Risultato: assets-src/Test/<sistema>/
set -euo pipefail
cd "$(dirname "$0")/src"
O=$(cd ../../.. && pwd)/assets-src/Test; W=$(mktemp -d); python3 font.py
mkdir -p "$O"/{NES,SNES,GB,GBC,GBA,MD,SMS,GG,PCE,PS,FBNEO,MAME,SG1000,COLECO,A2600,A7800,LYNX,WS,WSC,MSX,ZX,C64,AMIGA,DOS,SCUMMVM,Bios}
cc() { cl65 -O -t none --asm-define $1 -C $2.cfg -o "$3" cc65_none.s main.c $2.c none.lib; }
cc NES nes "$O/NES/Koghi Test.nes"; cc PCE pce "$W/pce.bin"; cc SNES snes "$W/snes.bin"
rm -f ./*.o
gb() { sdasgb -o "$W/crt.rel" gb.s; for f in main gb; do sdcc -msm83 $3 -c $f.c -o "$W/$f.rel"; done
  sdcc -msm83 --no-std-crt0 --code-loc 0x200 --data-loc 0xC000 -o "$W/$2.ihx" "$W/crt.rel" "$W/main.rel" "$W/gb.rel"; makebin -s 32768 "$W/$2.ihx" "$W/$2.bin"; }
gb GB gb ""; gb GBC gbc -DCOLOR
z80() { sdasz80 -o "$W/crt.rel" sms.s; for f in main sms; do sdcc -mz80 $2 -c $f.c -o "$W/$f.rel"; done
  sdcc -mz80 --no-std-crt0 --code-loc 0x100 --data-loc 0xC000 -o "$W/$1.ihx" "$W/crt.rel" "$W/main.rel" "$W/sms.rel"; makebin -s 32768 "$W/$1.ihx" "$W/$1.bin"; }
z80 sms ""; z80 gg -DGG
sdasz80 -o "$W/crt.rel" arc.s; sdcc -mz80 -c main.c -o "$W/main.rel"
sdcc -mz80 --codeseg ARC --constseg ARC -c arc.c -o "$W/arc.rel"   # nel secondo blocco: in ognuno restano byte liberi per pack.py
sdcc -mz80 --no-std-crt0 --code-loc 0x100 --data-loc 0x4C00 -Wl-b_ARC=0x1000 -o "$W/arc.ihx" "$W/crt.rel" "$W/main.rel" "$W/arc.rel"; makebin -s 16384 "$W/arc.ihx" "$W/arc.bin"
F="-Os -ffreestanding -fno-builtin -nostdlib -static -Wl,--build-id=none"
m68k-linux-gnu-gcc -m68000 $F -fno-pic -no-pie -Wl,-Ttext=0,-Tbss=0xFF0000,-Tdata=0xFF8000 -o "$W/md.elf" md.s main.c md.c -lgcc
m68k-linux-gnu-objcopy -O binary -j .text -j .rodata "$W/md.elf" "$W/md.bin"
arm-none-eabi-gcc -mcpu=arm7tdmi $F -Wl,-Ttext=0x08000000,-Tbss=0x03000000,-Tdata=0x03001000 -o "$W/gba.elf" gba.s main.c gba.c -lgcc
arm-none-eabi-objcopy -O binary -j .text -j .rodata "$W/gba.elf" "$W/gba.bin"
mipsel-linux-gnu-gcc -march=r3000 -mabi=32 -mfp32 -msoft-float -G0 -fno-pic -mno-abicalls -no-pie $F -Wl,-Ttext=0x80010000,-e,__start -o "$W/ps.elf" ps.s main.c ps.c
mipsel-linux-gnu-objcopy -O binary -j .text -j .rodata -j .data "$W/ps.elf" "$W/ps.bin"
sdasz80 -o "$W/crt.rel" sms.s; sdcc -mz80 -c main.c -o "$W/main.rel"; sdcc -mz80 -c tms.c -o "$W/tms.rel"
sdcc -mz80 --no-std-crt0 --code-loc 0x100 --data-loc 0xC000 -o "$W/sg.ihx" "$W/crt.rel" "$W/main.rel" "$W/tms.rel"; makebin -s 16384 "$W/sg.ihx" "$O/SG1000/Koghi Test.sg"
sdasz80 -o "$W/crt.rel" coleco.s; sdcc -mz80 -DCOLECO -c tms.c -o "$W/tms.rel"
sdcc -mz80 --no-std-crt0 --code-loc 0x8080 --data-loc 0x7000 -o "$W/col.ihx" "$W/crt.rel" "$W/main.rel" "$W/tms.rel"; makebin -s 49152 "$W/col.ihx" "$W/col.bin"; tail -c +32769 "$W/col.bin" > "$O/COLECO/Koghi Test.col"
sdasz80 -o "$W/bios.rel" colbios.s; sdcc -mz80 --no-std-crt0 -o "$W/bios.ihx" "$W/bios.rel"; makebin -s 8192 "$W/bios.ihx" "$O/Bios/colecovision.rom"
python3 ../pack.py font78 font78.bin; cl65 -O -t none -C a78.cfg -o "$W/a78.bin" a78crt.s main.c a78.c none.lib; rm -f font78.bin ./*.o
cl65 -O -t lynx -o "$O/LYNX/Koghi Test.lnx" main.c lynx.c; rm -f ./*.o
ca65 -o "$W/a26.o" a26.s; ld65 -C a26.cfg -o "$O/A2600/Koghi Test.a26" "$W/a26.o"
# WonderSwan: i dati stanno dopo il programma, quindi si collega due volte per conoscere indirizzo e lunghezza
ws() { local at=0 size=0; for f in main ws; do bcc -0 -ansi -O -Dconst= $2 -c -o "$W/$f.o86" $f.c; done
  for _ in 1 2; do sed "s/DATA_AT/$at/; s/DATA_SIZE/$size/" ws.s > "$W/wscrt.s"; as86 -0 -o "$W/wscrt.o86" "$W/wscrt.s"
    ld86 -i -s -T 0 -D 0x400 -o "$W/$1.out" "$W/wscrt.o86" "$W/main.o86" "$W/ws.o86"; read -r at size < <(python3 ../pack.py ws "$W/$1.out" "$O/${1^^}/Koghi Test.$1"); done; }
ws ws ""; ws wsc -DCOLOR
# computer: cartuccia MSX, istantanea ZX Spectrum 128, programma C64
comp() { sdasz80 -o "$W/crt.rel" $1crt.s; for f in main $1; do sdcc -mz80 -c $f.c -o "$W/$f.rel"; done
  sdcc -mz80 --no-std-crt0 --code-loc $2 --data-loc $3 -o "$W/$1.ihx" "$W/crt.rel" "$W/main.rel" "$W/$1.rel"; makebin -s $4 "$W/$1.ihx" "$W/$1.bin" || true; }
comp msx 0x4040 0xC000 32768; comp zx 0x8080 0xBC00 49152
cl65 -O -t none -c main.c; cl65 -O -t none -c c64.c; cl65 -t c64 -o "$O/C64/Koghi Test.prg" main.o c64.o; rm -f ./*.o
# DOS: programma .COM; Amiga: dischetto con il suo settore di avvio; ScummVM: un piccolo gioco AGI
for f in main dos; do bcc -0 -ansi -O -Dconst= -c -o "$W/$f.o86" $f.c; done
as86 -0 -o "$W/doscrt.o86" doscrt.s; ld86 -d -s -T 0x100 -o "$O/DOS/KOGHI.COM" "$W/doscrt.o86" "$W/main.o86" "$W/dos.o86"; chmod 644 "$O/DOS/KOGHI.COM"
m68k-linux-gnu-gcc -m68000 $F -fno-pic -no-pie -Wl,-N,-e,0x40000,-Ttext=0x40000 -o "$W/amiga.elf" amiga.s main.c amiga.c -lgcc 2> /dev/null
m68k-linux-gnu-objcopy -O binary -R .bss "$W/amiga.elf" "$W/amiga.bin"
m68k-linux-gnu-gcc -m68000 -c -Wa,--defsym,SIZE=$(( ($(stat -c%s "$W/amiga.bin") + 511) / 512 * 512 )) -o "$W/boot.o" amigaboot.s; m68k-linux-gnu-objcopy -O binary -j .text "$W/boot.o" "$W/amigaboot.bin"
python3 ../agi.py "$O/SCUMMVM/Koghi Test"
python3 ../mini.py "$W" "$O"
python3 ../pack.py "$W" "$O"
rm -rf "$W" gfx.h
find "$O" -type f -exec ls -l {} +
