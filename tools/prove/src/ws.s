! Avvio per WonderSwan: il programma resta nella ROM, i dati passano nella memoria interna (segmento 0)
.text
.extern _main
entry start
start:  cli
        cld
        mov ax,#0xF000
        mov ds,ax
        xor ax,ax
        mov es,ax
        mov ss,ax
        mov sp,#0x2000
        mov di,#0x0400
        mov cx,#0x0E00
        rep
        stosw
        mov si,#DATA_AT         ! i dati seguono il programma: indirizzo e lunghezza da pack.py
        mov di,#0x0400
        mov cx,#DATA_SIZE
        rep
        movsb
        mov ds,ax
        call _main
stop:   jmp stop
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
