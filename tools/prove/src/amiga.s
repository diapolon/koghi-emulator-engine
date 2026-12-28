        .section .text.unlikely,"ax"
        lea __bss_start,%a0
        lea _end,%a1
1:      clr.l (%a0)+
        cmp.l %a1,%a0
        blt 1b
        jsr main
2:      bra 2b
