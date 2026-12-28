        .globl _main
        .area _HEADER (ABS)
        .org 0
        di
        im 1
        ld sp, #0xDFF0
        call _main
1$:     jr 1$
        .org 0x38
        ei
        ret
        .org 0x66
        retn
