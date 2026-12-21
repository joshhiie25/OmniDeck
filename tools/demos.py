"""Six small original Game Boy cartridges. Requires Python >= 3.10 and RGBDS 1.0."""
import math
from pathlib import Path
import random
from subprocess import run
from tempfile import TemporaryDirectory

here = Path(__file__).resolve().parent
assets = here.parent / 'app/src/main/assets'
names = ['NEON DRIFT', 'SOL DE AMBAR', 'MAREA', 'ORBITA', 'BROTE', 'NIMBO']
glyphs = {
 'A':'25755','B':'65656','C':'34443','D':'65556','E':'74647','F':'74644',
 'G':'34553','H':'55755','I':'72227','J':'11152','K':'55655','L':'44447',
 'M':'57755','N':'57775','O':'25552','P':'65644','Q':'25573','R':'65655',
 'S':'34216','T':'72222','U':'55557','V':'55552','W':'55775','X':'55255',
 'Y':'55222','Z':'71247',' ':'00000','0':'75557','1':'26227','2':'71747',
 '3':'71717','4':'55711','5':'74717','6':'74757','7':'71111','8':'75757',
 '9':'75717','/':'11244',':':'02020','!':'22202'
}
sprites = [
 ['00222200','02111120','23333332','32111123','32111123','23333332','32122123','03000030'],
 ['00233000','00313000','22230000','00333000','03330300','00333000','03003000','33003300'],
 ['30000003','32000023','03233230','03211230','00333300','00030000','00300000','00030000'],
 ['00333300','03222230','03211230','03222230','00333300','33222233','00333300','03300330'],
 ['00200020','00022300','00333000','03222300','03212130','03222230','00333300','00300300'],
 ['00003000','03333330','00023000','32223333','03333300','00023000','03333330','00003000']]
hazard = ['00033000','00322300','03211230','32133123','32133123','03211230','00322300','00033000']
gem = ['00020000','00030000','00323000','23212323','00323000','00030000','00020000','00000000']
def tile(rows):
    out = bytearray()
    for row in rows:
        for bit in (0,1):
            out.append(sum(((int(p)>>bit)&1) << (7-i) for i,p in enumerate(row)))
    return out

def design(k, dest):
    rng = random.Random(100+k)
    # Pixel font, status strip, four player tiles and one moving target.
    tiles = [tile(['11111111']*8)]
    for char,rows in glyphs.items():
        pixels = ['00000000'] + ['0'+''.join('33' if int(row)&b else '00' for b in [4,2,1])+'0' for row in rows]+['00000000']*2
        tiles.append(tile(pixels))
    def text(s): return bytes(list(glyphs).index(c)+1 for c in s)
    p = [''.join(c*2 for c in line) for line in sprites[k] for _ in range(2)]
    hero = len(tiles)
    for y in (0,8):
        for x in (0,8):
            tiles.append(tile([r[x:x+8] for r in p[y:y+8]]))
    tiles.append(tile(gem if k in (2,4) else hazard))
    bg = bytearray(18*32)
    bg[1:1+len(names[k])] = text(names[k])
    bg[14:19] = text('00/12')
    # Handheld scenery built from reusable 8x8 background tiles.
    for y in range(1,18):
        for x in range(20):
            rows = [['1']*8 for _ in range(8)]
            if k == 0:
                if x in [0,1,18,19]:
                    rows = [list('20020020' if z%4==1 else '22222222') for z in range(8)]
                elif x in (2,17): rows = [list('20222202')]*8
                elif x in (7,12) and y%3==0: rows = [list('11100111')]*8
            elif k == 1:
                if y >= 16: rows = [list('23333332' if z==0 else '22222222') for z in range(8)]
                elif y > 10+int(math.sin(x*.58)*2): rows = [list('11121111') if z==4 else list('11111111') for z in range(8)]
                elif (x-14)**2+(y-5)**2 < 7: rows = [list('00000000')]*8
            elif k == 2:
                if y < 3: rows = [list('00111000' if z==3 else '00000000') for z in range(8)]
                elif y > 15 and x%3==1: rows = [list('11122111' if z<4 else '11221111') for z in range(8)]
                elif rng.random()<.08: rows[3][2:5]=list('000')
            elif k == 3:
                if rng.random()<.24: rows[4][3]='0'
                if (x-16)**2+(y-14)**2<14: rows = [list('22222222' if z%4==0 else '11111111') for z in range(8)]
            elif k == 4:
                if x in (0,19): rows = [list('12212221')]*8
                if y>=17 or y<3: rows = [list('21222122' if z%3==1 else '22222222') for z in range(8)]
                elif rng.random()<.1: rows[4][2:4]=list('00')
            else:
                if (x+y*2)%13 < 3 and y%4==0: rows = [list('00000000' if z>4 else '11111111') for z in range(8)]
                if y==17: rows = [list('22211222')]*8
            t = tile(rows)
            if t not in tiles: tiles.append(t)
            bg[y*32+x] = tiles.index(t)
    assert len(tiles) <= 256
    (dest/'tiles.bin').write_bytes(b''.join(tiles))
    (dest/'field.bin').write_bytes(bg)
    (dest/'labels.bin').write_bytes(b''.join(text(s.center(16)) for s in
        ['A PARA JUGAR','OTRA VEZ  A','META!  A',' '*16]))
    return hero, text('0')[0]

def build(k):
    with TemporaryDirectory() as d:
        root = Path(d)
        hero, zero = design(k,root)
        rom = assets / ('arcade'+str(k)+('.gbc' if k%2==0 else '.gb'))
        run(['rgbasm','-D',f'GAME={k}','-D',f'HERO={hero}','-D',f'ZERO={zero}',
             '-o','cart.o',str(here/'arcade.asm')],cwd=d,check=True)
        run(['rgblink','-o',str(rom),'cart.o'],cwd=d,check=True)
        run(['rgbfix','-p','0','-f','hg','-t',names[k],*(['-c'] if k%2==0 else []),str(rom)],check=True)
if __name__ == '__main__':
    for i in range(6): build(i)
