; Cartuccia MSX: intestazione, poi il programma gira senza il BIOS
        .globl _main
        .area _HEADER (ABS)
        .org 0x4000
        .ascii "AB"
        .dw start
        .dw 0, 0, 0, 0, 0, 0
start:  di
        ld sp, #0xF000
        call _main
1$:     jr 1$
