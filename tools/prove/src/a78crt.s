; Avvio per Atari 7800
.import _main, __STACK_START__, __STACK_SIZE__, zerobss
.importzp sp
.export __STARTUP__ : absolute = 1
.segment "STARTUP"
start: sei
       cld
       lda #$07
       sta $01                  ; modo 7800
       lda #$7F
       sta $3C
       ldx #$FF
       txs
       lda #<(__STACK_START__ + __STACK_SIZE__)
       sta sp
       lda #>(__STACK_START__ + __STACK_SIZE__)
       sta sp+1
       jsr zerobss
       jsr _main
stop:  jmp stop
nmi:   rti
.segment "FONT"
.incbin "font78.bin"
.segment "VECTORS"
       .byte $FF, $87           ; la cartuccia comincia a $8000, nessuna firma
       .word nmi, start, nmi
