        .section .text.unlikely,"ax"   /* sezione che il linker mette per prima */
        .arm
        b start
        .space 156
        .ascii "KOGHI TEST\0\0"
        .ascii "KT0100"
        .byte 0x96, 0
        .space 12
start:  mov r0, #0x12
        msr cpsr_c, r0
        ldr sp, =0x03007F00
        bl main
1:      b 1b
        .pool
