| Settore di avvio: legge il programma dal disco, ferma il sistema e lo copia al suo posto
        .text
        .ascii "DOS\0"
        .long 0, 880
        move.l %a1,%a5                  | richiesta di trackdisk
        move.l #SIZE,%d0
        moveq #2,%d1
        jsr -198(%a6)                   | AllocMem, memoria chip
        move.l %d0,%a4
        move.l %a5,%a1
        move.w #2,28(%a1)
        move.l #SIZE,36(%a1)
        move.l %a4,40(%a1)
        move.l #1024,44(%a1)
        jsr -456(%a6)                   | DoIO
        lea 0xDFF000,%a0
        move.w #0x7FFF,0x9A(%a0)
        move.w #0x7FFF,0x9C(%a0)
        move.w #0x7FFF,0x96(%a0)
        lea loop(%pc),%a0
        lea 0xC0,%a1                    | posto sicuro per le tre istruzioni che copiano
        move.l (%a0)+,(%a1)+
        move.l (%a0)+,(%a1)+
        move.l %a4,%a0
        lea 0x40000,%a1
        move.l %a1,%a2
        move.w #SIZE/4-1,%d0
        lea 0x3FFF0,%sp
        jmp 0xC0
loop:   move.l (%a0)+,(%a1)+
        dbra %d0,loop
        jmp (%a2)
