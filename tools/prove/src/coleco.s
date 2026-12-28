        .globl _main
        .area _HEADER (ABS)
        .org 0x8000
        .db 0x55, 0xAA                  ; niente schermata del titolo
        .dw 0, 0, 0, 0
        .dw start
        .rept 7                         ; ripartenze e interruzione, 3 byte ciascuna
        reti
        nop
        .endm
        retn                            ; ritorno verticale
        nop
start:  di
        im 1
        ld sp, #0x73F0
        call _main
1$:     jr 1$
