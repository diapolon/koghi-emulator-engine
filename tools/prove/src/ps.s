        .section .text.unlikely,"ax"   /* sezione che il linker mette per prima */
        .set noreorder
        .globl __start
__start: la $gp, _gp
        la $t0, __bss_start
        la $t1, _end
1:      sw $zero, 0($t0)
        addiu $t0, $t0, 4
        sltu $t2, $t0, $t1
        bnez $t2, 1b
        nop
        jal main
        nop
2:      b 2b
        nop
