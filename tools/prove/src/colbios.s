; Al posto del BIOS, solo per la ROM di prova: salta alla cartuccia e basta
        .area _DATA
        .area _HEADER (ABS)
        .org 0
        di
        ld sp, #0x73B9
        ld hl, (0x800A)
        jp (hl)
        .org 0x38
        jp 0x801E
        .org 0x66
        jp 0x8021
