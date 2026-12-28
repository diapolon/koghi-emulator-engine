; ROM di prova per Atari 2600: 128 byte di memoria e nessuna mappa, quindi una pagina sola disegnata riga per riga.
; In alto la freccia del comando premuto, poi le otto fasce di colore, i motivi e la pallina; intanto suona la scala.
VSYNC = $00
VBLANK = $01
WSYNC = $02
NUSIZ0 = $04
COLUP0 = $06
COLUPF = $08
COLUBK = $09
CTRLPF = $0A
PF0 = $0D
PF1 = $0E
PF2 = $0F
RESP0 = $10
RESP1 = $11
AUDC0 = $15
AUDF0 = $17
AUDV0 = $19
GRP0 = $1B
HMP0 = $20
HMOVE = $2A
SWCHA = $280
SWCHB = $282
INTIM = $284
TIM64T = $296
INPT4 = $3C
.zeropage
frame: .res 1
shape: .res 2
note:  .res 1
xpos:  .res 1
.code
start: sei
       cld
       ldx #$FF
       txs
       lda #0
clear: sta $00,x
       dex
       bne clear
       sta VSYNC
loop:  lda #2
       sta VSYNC
       sta VBLANK
       sta WSYNC
       sta WSYNC
       sta WSYNC
       lda #0
       sta VSYNC
       lda #43
       sta TIM64T
       inc frame
; comandi: una figura per ognuno, un cerchio se non c'e' niente di premuto
       ldx #0
       lda SWCHA                ; destra sinistra giu su, 0 = premuto
       asl
       bcc got
       inx
       asl
       bcc got
       inx
       asl
       bcc got
       inx
       asl
       bcc got
       inx
       bit INPT4
       bpl got
       inx
       lda SWCHB
       lsr
       bcc got                  ; Reset
       inx
       lsr
       bcc got                  ; Select
       inx
got:   stx note
       txa
       asl
       asl
       asl
       clc
       adc #<shapes
       sta shape
       lda #>shapes
       adc #0
       sta shape+1
; suono: la nota del comando, altrimenti la scala con una pausa
       lda note
       cpx #7
       bne play
       lda frame
       lsr
       lsr
       lsr
       lsr
       cmp #8
       bcs quiet
play:  and #7
       tay
       lda notes,y
       sta AUDF0
       lda #12
       sta AUDC0
       lda #10
       .byte $2C
quiet: lda #0
       sta AUDV0
; posizione della figura: al centro
       lda #$0E
       sta COLUP0
       lda #$07                 ; larga quattro volte
       sta NUSIZ0
       sta WSYNC
       ldx #7
pos:   dex
       bne pos
       sta RESP0
       lda #1
       sta CTRLPF               ; sfondo simmetrico
wait:  lda INTIM
       bne wait
       sta WSYNC
       sta VBLANK
; 192 righe: 24 vuote
       ldx #24
r1:    sta WSYNC
       dex
       bne r1
; 32 righe di figura
       ldx #0
r2:    txa
       lsr
       lsr
       tay
       lda (shape),y
       sta WSYNC
       sta GRP0
       inx
       cpx #32
       bne r2
       lda #0
       sta WSYNC
       sta GRP0
       ldx #15
r3:    sta WSYNC
       dex
       bne r3
; otto fasce di otto righe
       ldy #0
r4:    lda colors,y
       ldx #8
r5:    sta WSYNC
       sta COLUBK
       dex
       bne r5
       iny
       cpy #8
       bne r4
       lda #0
       sta WSYNC
       sta COLUBK
       ldx #7
r6:    sta WSYNC
       dex
       bne r6
; motivi: verticale, scacchi, orizzontale
       lda #$0E
       sta COLUPF
       ldx #24
r7:    sta WSYNC
       lda #$AA
       sta PF1
       txa
       and #1
       beq even
       lda #$FF
       .byte $2C
even:  lda #$00
       sta PF2
       dex
       bne r7
       lda #0
       sta WSYNC
       sta PF1
       sta PF2
; barra che si allunga a ogni fotogramma
       lda frame
       lsr
       lsr
       lsr
       and #7
       tay
       ldx #8
r8:    sta WSYNC
       dex
       bne r8
       lda bar,y
       sta PF2
       lda #$1C
       sta COLUPF
       ldx #8
r9:    sta WSYNC
       dex
       bne r9
       lda #0
       sta PF2
       ldx #7
r10:   sta WSYNC
       dex
       bne r10
       lda #2
       sta WSYNC
       sta VBLANK
       ldx #28
r11:   sta WSYNC
       dex
       bne r11
       jmp loop
notes: .byte 19,17,15,14,12,11,10,9
colors: .byte $44,$C8,$86,$1C,$AA,$68,$0E,$08
bar:   .byte $01,$03,$07,$0F,$1F,$3F,$7F,$FF
shapes:
       .byte $18,$1C,$1E,$FF,$FF,$1E,$1C,$18   ; destra
       .byte $18,$38,$78,$FF,$FF,$78,$38,$18   ; sinistra
       .byte $18,$18,$18,$18,$FF,$7E,$3C,$18   ; giu
       .byte $18,$3C,$7E,$FF,$18,$18,$18,$18   ; su
       .byte $FF,$FF,$FF,$FF,$FF,$FF,$FF,$FF   ; fuoco
       .byte $FC,$C6,$C6,$FC,$D8,$CC,$C6,$C6   ; R = Reset
       .byte $7E,$C0,$C0,$7C,$06,$06,$06,$FC   ; S = Select
       .byte $3C,$42,$81,$81,$81,$81,$42,$3C   ; niente
.segment "VECTORS"
       .word start, start, start
