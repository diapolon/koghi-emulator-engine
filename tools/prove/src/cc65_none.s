; Avvio per NES, SNES (in emulazione 6502) e PC Engine
.import _main, __STACK_START__, __STACK_SIZE__, zerobss, copydata
.importzp sp
.export __STARTUP__ : absolute = 1
.segment "STARTUP"
start: sei
.ifdef PCE
       .byte $D4                ; csh: velocita' piena
       cld
       lda #$FF
       .byte $53, $01           ; tam: porte in $0000
       lda #$F8
       .byte $53, $02           ; RAM in $2000
       lda #$01
       .byte $53, $10
       lda #$02
       .byte $53, $20
       lda #$03
       .byte $53, $40
       lda #$07
       sta $1402                ; niente interruzioni
.else
       cld
.endif
       ldx #$FF
       txs
.ifdef NES
       lda #$00
       sta $2000
       sta $2001
       sta $4010
       lda #$40
       sta $4017
       ldy #$03
w1:    bit $2002
       bpl w1
       dey
       bne w1
.endif
       lda #<(__STACK_START__ + __STACK_SIZE__)
       sta sp
       lda #>(__STACK_START__ + __STACK_SIZE__)
       sta sp+1
       jsr zerobss
       jsr copydata
       jsr _main
stop:  jmp stop
nmi:   rti
.segment "HEADER"
.ifdef NES
       .byte "NES", $1A, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0
.endif
.ifdef SNES
       .byte "KOGHI TEST           ", $20, $00, $05, $00, $00, $00, $00
       .word $FFFF, $0000
.endif
.segment "VECTORS"
.ifdef SNES
       .word 0,0,nmi,nmi,nmi,nmi,0,nmi
       .word 0,0,nmi,0,nmi,nmi,start,nmi
.endif
.ifdef NES
       .word nmi, start, nmi
.endif
.ifdef PCE
       .word nmi, nmi, nmi, nmi, start
.endif
