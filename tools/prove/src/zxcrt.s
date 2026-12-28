; ZX Spectrum: parte a 0x8000 dall'istantanea; interruzioni in modo 2 con una tabella propria, la ROM non serve
        .globl _main, _tick, _beep, _speaker
        .area _HEADER (ABS)
        .org 0x8000
        di
        ld sp, #0xBC00
        ld hl, #0xBE00
        ld de, #0xBE01
        ld bc, #256
        ld (hl), #0xBD
        ldir
        ld a, #0xC3
        ld (0xBDBD), a
        ld hl, #irq
        ld (0xBDBE), hl
        ld a, #0xBE
        ld i, a
        im 2
        ei
        call _main
1$:     jr 1$
irq:    push af
        ld a, #1
        ld (_tick), a
        pop af
        ei
        reti
; onda quadra sull'altoparlante fino all'interruzione successiva: _beep giri di attesa per mezza onda
_speaker:
        ld a, (level)
        xor #0x10
        ld (level), a
        out (0xFE), a
        ld a, (_beep)
        ld b, a
2$:     nop
        nop
        nop
        djnz 2$
        ld a, (_tick)
        or a
        jr z, _speaker
        ret
level:  .db 0
