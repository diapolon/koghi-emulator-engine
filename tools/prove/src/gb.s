        .globl _main
        .area _HEADER (ABS)
        .org 0x100
        nop
        jp 0x150
        .org 0x134
        .ascii "KOGHITEST"
        .org 0x150
        di
        ld sp, #0xDFFF
        call _main
1$:     jr 1$
