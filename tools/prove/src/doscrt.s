! Programma .COM: codice, dati e pila nello stesso segmento
.text
.extern _main
entry start
start:  cld                     ! le variabili a zero le prepara hw_init
        call _main
.globl _out
_out:   mov bx,sp
        mov dx,[bx+2]
        mov ax,[bx+4]
        out dx,al
        ret
.globl _in
_in:    mov bx,sp
        mov dx,[bx+2]
        in al,dx
        xor ah,ah
        ret
! regs: ax bx cx dx prima e dopo; int 10h e 33h
.globl _int10
_int10: mov bx,sp
        mov ax,[bx+2]
        int 0x10
        ret
.globl _mouse                   ! mouse(ax, dove): scrive bx cx dx
_mouse: push bp
        mov bp,sp
        mov ax,[bp+4]
        int 0x33
        push bx
        mov bx,[bp+6]
        pop ax
        mov [bx],ax
        mov [bx+2],cx
        mov [bx+4],dx
        pop bp
        ret
! tile(dove, disegno, colore): otto righe da otto pixel in A000
.globl _tile
_tile:  push bp
        mov bp,sp
        push si
        push di
        push es
        mov ax,#0xA000
        mov es,ax
        mov di,[bp+4]
        mov si,[bp+6]
        mov bl,[bp+8]
        mov dx,#8
t1:     lodsb
        mov ah,al
        mov cx,#8
t2:     xor al,al
        shl ah,#1
        jnc t3
        mov al,bl
t3:     stosb
        loop t2
        add di,#312
        dec dx
        jnz t1
        pop es
        pop di
        pop si
        pop bp
        ret
! ball(dove, disegno, colore): come sopra ma in XOR
.globl _ball
_ball:  push bp
        mov bp,sp
        push si
        push di
        push es
        mov ax,#0xA000
        mov es,ax
        mov di,[bp+4]
        mov si,[bp+6]
        mov bl,[bp+8]
        mov dx,#8
b1:     lodsb
        mov ah,al
        mov cx,#8
b2:     shl ah,#1
        jnc b3
        seg es
        xor [di],bl
b3:     inc di
        loop b2
        add di,#312
        dec dx
        jnz b1
        pop es
        pop di
        pop si
        pop bp
        ret
