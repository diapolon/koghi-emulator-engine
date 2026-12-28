        .section .text.unlikely,"ax"   /* sezione che il linker mette per prima */
        .long 0x00FFFFF0, start
        .rept 62
        .long hang
        .endr
        .ascii "SEGA MEGA DRIVE "
        .ascii "KOGHI 2026.DEC  "
        .ascii "KOGHI TEST                                      "
        .ascii "KOGHI TEST                                      "
        .ascii "GM 00000000-00"
        .word 0
        .ascii "J               "
        .long 0, 0x1FFFF, 0xFF0000, 0xFFFFFF
        .space 64, 32
        .ascii "JUE             "
start:  move.w #0x2700, %sr
        jsr main
hang:   bra hang
