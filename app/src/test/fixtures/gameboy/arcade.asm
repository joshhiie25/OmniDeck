; OmniDeck Arcade. Original LR35902 program for Gearboy, no boot ROM required.
DEF VERTICAL EQU GAME == 0 || GAME == 4
DEF COLLECT EQU GAME == 2 || GAME == 4
SECTION "Vars", WRAM0
px: db
py: db
ex: db
ey: db
score: db
seed: db
jump: db
tick: db

SECTION "Entry", ROM0[$100]
    nop
    jp Start
    ds $150 - @, 0

SECTION "Main", ROM0[$150]
Start:
    di
    ld sp,$dfff
    call WaitV
    xor a
    ldh [$ff40],a
    ldh [$ff42],a
    ldh [$ff43],a
    ld hl,$fe00
    ld b,160
.clear:
    ld [hli],a
    dec b
    jr nz,.clear
    ld hl,Tiles
    ld de,$8000
    ld bc,Field-Tiles
    call Copy
    ld de,$9800
    ld bc,Labels-Field
    call Copy
    ld a,$e4
    ldh [$ff47],a
    ldh [$ff48],a
    ld a,$80
    ldh [$ff68],a
    ldh [$ff6a],a
    ld hl,Colors
    ld b,8
.pal:
    ld a,[hli]
    ldh [$ff69],a
    dec b
    jr nz,.pal
    ld b,8
.obj:
    ld a,[hli]
    ldh [$ff6b],a
    dec b
    jr nz,.obj
    ld a,$80
    ldh [$ff26],a
    ld a,$77
    ldh [$ff24],a
    ld a,$ff
    ldh [$ff25],a
    ld a,$93
    ldh [$ff40],a
    ld hl,Labels
    jr Message
Lost:
    ld a,$21
    call Sound
    ld hl,Labels+16
    jr Message
Win:
    ; The usual draw happens at the start of the next loop. A win
    ; branches out of that loop, so publish the last score in VBlank.
    call WaitV
    call Draw
    ld a,$ed
    call Sound
    ld hl,Labels+32
Message:
    call ShowText
.release:
    call Button
    jr nz,.release
.down:
    call Button
    jr z,.down
    ld hl,Field+32*8+2
    call ShowText
    xor a
    ld [score],a
    ld [tick],a
    ld [jump],a
    ldh a,[$ff04]
    or $23
    ld [seed],a
IF VERTICAL
    ld a,80
    ld [px],a
    ld a,132
ELSE
    ld a,30
    ld [px],a
IF GAME == 1
    ld a,128
ELSE
    ld a,80
ENDC
ENDC
    ld [py],a
    call Spawn
Loop:
    call WaitV
    call Draw
    ld hl,tick
    inc [hl]
IF GAME == 1
    ld a,[jump]
    and a
    jr nz,.flying
    call Button
    jr z,Move
    ld a,40
.flying:
    dec a
    ld [jump],a
    cp 20
    jr c,.descend
    ld hl,py
    dec [hl]
    dec [hl]
    jr Move
.descend:
    ld hl,py
    inc [hl]
    inc [hl]
ELSE
    ld a,$20
    ldh [$ff00],a
    ldh a,[$ff00]
    ldh a,[$ff00]
    cpl
    ld b,a
IF VERTICAL || GAME == 3
    ld hl,px
    bit 1,b
    jr z,.right
    ld a,[hl]
    cp 12
    jr c,.right
    dec [hl]
    dec [hl]
.right:
    bit 0,b
    jr z,.vertical
    ld a,[hl]
    cp 150
    jr nc,.vertical
    inc [hl]
    inc [hl]
.vertical:
ENDC
IF !VERTICAL
    ld hl,py
    bit 2,b
    jr z,.down
    ld a,[hl]
    cp 28
    jr c,.down
    dec [hl]
    dec [hl]
.down:
    bit 3,b
    jr z,Move
    ld a,[hl]
    cp 142
    jr nc,Move
    inc [hl]
    inc [hl]
ENDC
ENDC
Move:
    ld a,[score]
    cp 6
    ld b,2
    jr c,.speed
    inc b
.speed:
IF VERTICAL
    ld a,[ey]
    add b
    ld [ey],a
    cp 160
    jr nc,Miss
ELSE
    ld a,[ex]
    sub b
    ld [ex],a
    cp 4
    jr c,Miss
ENDC
    ld a,[ex]
    ld b,a
    ld a,[px]
    sub b
    add 13
    cp 19
    jp nc,Loop
    ld a,[ey]
    ld b,a
    ld a,[py]
    sub b
    add 13
    cp 19
    jp nc,Loop
IF !COLLECT
    jp Lost
ENDC
Point:
    ld a,$b1
    call Sound
    ld hl,score
    inc [hl]
    ld a,[hl]
    cp 12
    jp z,Win
New:
    call Spawn
    jp Loop
Miss:
IF COLLECT
    jr New
ELSE
    jr Point
ENDC

Spawn:
    ld a,[seed]
    ld b,a
    add a
    add a
    add b
    add 17
    ld [seed],a
IF VERTICAL
    and $7f
    add 16
    ld [ex],a
    ld a,20
ELSE
    ld a,166
    ld [ex],a
IF GAME == 1
    ld a,135
ELSE
    ld a,[seed]
    and $7f
    cp 112
    jr c,.ok
    sub 56
.ok:
    add 28
ENDC
ENDC
    ld [ey],a
    ret

Draw:
    ld hl,$fe00
    ld a,[py]
    ld d,a
    ld a,[px]
    ld e,a
    ld b,HERO
    call Sprite
    ld a,e
    add 8
    ld e,a
    call Sprite
    ld a,d
    add 8
    ld d,a
    ld a,e
    sub 8
    ld e,a
    call Sprite
    ld a,e
    add 8
    ld e,a
    call Sprite
    ld a,[ey]
    ld d,a
    ld a,[ex]
    ld e,a
    call Sprite
    ld a,[score]
    ld b,ZERO
    cp 10
    jr c,.digits
    inc b
    sub 10
.digits:
    add ZERO
    ld [$980f],a
    ld a,b
    ld [$980e],a
    ret
Sprite:
    ld a,d
    ld [hli],a
    ld a,e
    ld [hli],a
    ld a,b
    inc b
    ld [hli],a
    xor a
    ld [hli],a
    ret
Button:
    ld a,$10
    ldh [$ff00],a
    ldh a,[$ff00]
    ldh a,[$ff00]
    cpl
    and 9
    ret
Sound:
    ld b,a
    ld a,$80
    ldh [$ff16],a
    ld a,$a2
    ldh [$ff17],a
    ld a,b
    ldh [$ff18],a
    ld a,$86
    ldh [$ff19],a
    ret
WaitV:
    ldh a,[$ff44]
    cp 144
    jr nc,WaitV
.wait:
    ldh a,[$ff44]
    cp 144
    jr c,.wait
    ret
ShowText:
    call WaitV
    ld de,$9902
    ld bc,16
Copy:
    ld a,[hli]
    ld [de],a
    inc de
    dec bc
    ld a,b
    or c
    jr nz,Copy
    ret
Colors:
IF GAME == 0
    dw $7fe9,$24c2,$4926,$1001, $0000,$7fff,$111f,$0014
ELIF GAME == 2
    dw $73ff,$76e5,$4901,$2021, $0000,$7fff,$0bdf,$20c3
ELSE
    dw $439f,$336c,$19e4,$10c2, $0000,$7fff,$0bdf,$10a4
ENDC
Tiles: INCBIN "tiles.bin"
Field: INCBIN "field.bin"
Labels: INCBIN "labels.bin"
