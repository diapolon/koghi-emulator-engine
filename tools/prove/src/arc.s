        .globl _main
        .globl _tick
        .area _HEADER (ABS)
        .org 0
        di
        im 1
        ld sp, #0x4FE0
        call _main
1$:     jr 1$
        .org 0x38
        push af
        xor a
        ld (0x5000), a
        inc a
        ld (0x5000), a
        ld (_tick), a
        pop af
        ei
        ret
        .org 0x66
        retn
        .area _DATA
_tick:  .ds 1
