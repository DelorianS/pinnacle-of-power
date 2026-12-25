"""Pixel skins for CitizenModel. All box coordinates are in the model's two-texel grid."""
from pathlib import Path
from random import Random
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[1]/'src/main/resources/assets/pinnacleofpower/textures/entity'

# skin, shadow, jacket, trim, hide, glass, lining, metal, sash, ink, brass, highlights
colors = {
    'veli_guide': [
        '439ecf 21629c 593332 efb654 462731 88fff2 f7d79a 739ba5 297484 151832 b97636 9ae8f9',
        '497aca 33478d 25254c ffc870 332440 6cfaff f4d6ac 7988ad a64055 16172f bb7132 bdd9ff',
        '4398a5 255578 222f42 f4bd69 2e2737 9bfaff d8e4dc 8b9aa9 2b7984 171f39 b76f45 a1e9f2'],
    'orri_broker': [
        'cebf8c 998060 315047 e2b866 443129 84ebe2 ddd8ba 6d887b 1d302f 1a1923 b18042 f8e9bd',
        'ded7b7 a29a73 48416a fcc777 423133 83eff6 e9cfa9 897876 26233d 201b2c c68153 fdf3d9',
        'adba9d 628077 83422e ffd888 492725 91fbdb e0c4a3 837269 3a2d2d 171723 a47848 dce8be'],
    'kesh_courier': [
        'c07b42 633828 b84926 ffc449 4d3540 83efff f2c884 536072 22455f 161626 b3763a ffe9ae',
        'c89a5e 795438 433667 ffb153 392d43 9fe7ff fce3aa 727593 90496f 151d2a d08842 fff0bd',
        'ae5d3c 652f29 295457 fbbc4c 33263b fdbb5b ecb477 455566 bc4327 241831 af6532 fff0af']
}



# Additional ranges: complexion, shade, highlight. Clothing varies independently of skin.
pigments = {
    'veli_guide': ['b06598 7a3863 f5bcde','73b076 387259 bce98e','d87552 953741 ffd196'],
    'orri_broker': ['9e809f 634664 ffcddd','b36d58 7d3842 ffb180','729eb4 405974 c3eef1'],
    'kesh_courier': ['87728c 514762 dbc0e5','93986b 605838 fbe7aa','cfba9e 8f6a50 fff0d8'],
    'ithorian_botanist': ['c29c57 815732 f9da88','978a50 61562d ebd791','af7956 6c432e f5bc86',
                          'd2b588 966241 ffe4a0','99816b 644738 e5bc83','b76740 773623 f59f62'],
    'seln_surveyor': ['c7ae87 835e50 fce3bd','a5bb85 5e7841 f3fbb8','d58e5a 964e34 ffd488',
                      'a688a3 674a72 edcddd','8ba6ad 445574 caece8','e0bf81 9c6c48 ffefc1'],
    'veyr_navigator': ['c97f57 934539 f7d091','8a9eaf 464568 b9dbe5','8eaf92 416968 d7e6a9',
                       '87749b 513359 d8aadd','ca9b6a 84433c ffdd96','bd797a 793a52 ffc6b0'],
    'rodian_mechanic': ['79a854 375f39 c7df79','519973 205847 95e5b2','aaba56 637435 eaf499',
                        '6aab92 356860 a5f2ce','759e41 415436 d2dc7e','619cb0 374673 a4e6e7'],
    'duros_pilot': ['489da7 27517a 94e0d7','5a81bf 2a406d ade3ff','549788 284b57 99dfc5',
                    '758fc2 404b79 c8cfee','417e9d 243962 86cbe2','78aaa9 345868 c9eed5'],
    'aqualish_stevedore': ['795447 402c35 eedab3','634952 322438 f9d99d','915b42 512d30 f3e1be',
                           '55434a 281e31 dec5a5','8c7065 503c3d fff0d7','5d6473 343143 ecd8b4'],
    'human': ['b77955 84503d dca27b','e6ad88 ad715b ffd6af','81503d 562f29 b77a55',
              'c88a62 975840 f5b582','ebb58a ba7055 fbd3b1','9e6248 673d35 d59266'],
    'gungan_resident': ['c7824d 7b3f36 fbd39b','d99e6c 905043 ffe2b6','bc7660 703545 ffc7ad',
                        'aa8251 654131 f3d3a4','c08b62 6d3a36 f9c9a3','af7552 724237 ffd69b']
}
# Jacket, edging, hide, lining, sash.
outfits = [
    '59433b b7975c 36252a cab88e 795e41','30445e ebb556 342b32 e8e1bc 397772',
    '64303c f5c268 372534 d9bda1 9d5540','384e42 f7cd82 29262e c4cbab 5c7549',
    '544269 efb052 282439 e7d9bf 772f51','cebda1 b77e42 473334 ece2c9 70524a'
]
for index, (name, tones) in enumerate(pigments.items()):
    for n, skin in enumerate(tones):
        base, shadow, pale = skin.split()
        jacket, trim, hide, lining, sash = outfits[(index*2+n)%6].split()
        if n == 0 and name == 'rodian_mechanic':
            jacket, sash = 'cc622b', '215460'
        if n == 0 and name == 'duros_pilot':
            jacket, sash = 'd1d4c7', '314464'
        if n == 0 and name == 'aqualish_stevedore':
            jacket, sash = '997042', '572d2b'
        if name == 'gungan_resident':
            jacket, trim, hide, lining, sash = [
                '205359 e6b269 372635 8fb6b4 288a85', '393250 f6c478 442b35 dda989 b6443e',
                '353c53 f5d083 433138 94c5c4 296b79', '562f45 e9b969 3c2932 ead3aa 994459',
                '5e3b33 d79f57 392432 d3b782 278a7c', '304964 f6c567 363144 d8ebde 397ea2'
            ][n].split()
        colors.setdefault(name, []).append(
            f'{base} {shadow} {jacket} {trim} {hide} 93f4fd {lining} 789197 {sash} 161322 b47b41 {pale}')


def paint(name, v, palette):
    rng = Random(name+str(v))
    atlas = Image.new('RGB',(256,192))
    pen = ImageDraw.Draw(atlas)
    ink = [tuple(bytes.fromhex(s)) for s in palette.split()]
    guide, broker = name=='veli_guide', name=='orri_broker'

    if name == "ithorian_botanist":
        ink.append((110,174,78))

    if name == 'human':
        hair = ('30222a','81402c','211d24','48332d','c48a46','b9b1a1')[v]
        ink.extend([(0,0,0),tuple(bytes.fromhex(hair))])

    if name == 'duros_pilot':
        ink.append((211,48,43))
    if name == 'rodian_mechanic':
        ink.append((78,40,75))
    if name == 'aqualish_stevedore':
        ink.append((210,124,38))
    if name == 'gungan_resident':
        ink.append((235,149,36))

    def shade(col, delta):
        return tuple(max(0,min(255,c+delta)) for c in ink[col])

    def rect(x,y,w,h,col,d=0):
        pen.rectangle((x,y,x+w-1,y+h-1),fill=shade(col,d))

    def fabric(x,y,w,h,col):
        for j in range(h):
            for i in range(w):
                shadow = (-10 if j==h-1 else 6 if j==0 else 0)
                if col in (2,4,8):
                    shadow += [4,0,1,-6][i%4]
                if col in (3,7,10):
                    shadow += [16,-4,-12,7][j%4]
                atlas.putpixel((x+i,y+j),shade(col,shadow+rng.randrange(-5,6)))

    def wrap(u,v,w,h,d,col):
        fabric(u,v,2*(d+w),d+h,col)
        for x,n in [(u,d),(u+d,w),(u+d+w,d),(u+2*d+w,w)]:
            rect(x,v+d,1,h,col,-11)
            rect(x+n-1,v+d,1,h,col,-9)
            rect(x+1,v+d,1,h,col,7)
        return u+d,v+d

    for i in range(len(ink)):
        fabric((i%8)*32,i//8*32,32,32,i)
    # Face and cheek planes share a palette with the sculpted nose and animated lids.
    x,y = wrap(0,64,16,16,14,0)
    def mark(u,v,w,h,c,delta=0):
        rect(x+u,y+v,w,h,c,delta)

    for sign in (0,1):
        def side(u,v,w,h,c,delta=0):
            mark(16-u-w if sign else u,v,w,h,c,delta)
        if name == 'human':
            side(0,3,1,5,13)
            side(2,6,4,1,13,-12)
            side(2,8,4,2,11,62)
            side(4,8,2,2,9)
            side(4,9,2,1,7 if v in (1,4) else 4,-15)
            side(2,10,4,1,1,24)
            side(7,11,1,1,1)
            side(1,14,2,2,1,13)
            if v in (0,5):
                side(0,11,1,5,13)
                side(1,13,2,3,13,7)
                side(3,14,5,2,13,12)
            if v in (1,4):
                for u in (1,3,6):
                    side(u,11+u%2,1,1,1,12)
        elif guide:
            side(1,6,5,1,1,-27)
            side(4,7,3,1,1,-28)
            side(1,7,1,1,9)
            side(2,8,5,2,11,9)
            side(2,7,4,1,9)
            side(3,8,3,2,9)
            side(3,9,2,1,3,12)
            side(3,8,1,1,11,54)
            side(5,8,1,2,9)
            side(2,12,1,1,11,-14)
            side(2,10,4,1,1,14)
            side(1,11,1,2,11,-17)
            side(2,12,2,1,11,-17)
            side(4,11,1,1,11,-11)
            side(5,12,1,1,1,-19)
            side(6,14,2,1,1,19)
        elif broker:
            side(1,6,6,4,1,-20)
            side(2,5,4,6,1)
            side(1,7,6,2,9,-9)
            side(2,6,4,4,9,-11)
            side(2,9,3,1,9,24)
            side(3,6,1,2,11,48)
            side(4,7,1,1,11,25)
            side(2,10,4,1,1,-8)
            side(1,11,3,1,1,8)
            side(4,12,1,2,1,-18)
            side(3,14,1,2,1,-10)
            side(6,13,2,3,9,12)
        else:
            side(0,5,8,6,9)
            side(1,4,6,8,4)
            side(1,5,6,6,7)
            side(2,5,4,6,9)
            side(1,6,6,4,9)
            side(2,6,4,4,5,-79)
            side(3,6,3,3,5,-115)
            side(2,6,2,1,11,30)
            side(2,7,1,1,5)
            side(4,9,2,1,5)
            side(1,12,2,1,6)
    if name in ('ithorian_botanist','seln_surveyor','veyr_navigator',
                'rodian_mechanic','duros_pilot','aqualish_stevedore','gungan_resident'):
        # Long organic surfaces use full-width swatches for UVs wider than a standard tile.
        for i, col in enumerate((0,1,11,8)):
            u=i*64
            fabric(u,64,64,32,col)
            for row in range(2,32,5):
                for j in range(64):
                    if (j+row)%13<9:
                        rect(u+j,64+row+(j//4)%2,1,1,col,-15)
                        rect(u+j,64+row+1+(j//4)%2,1,1,col,7)
    elif name == 'human':
        for i in range(16):
            depth = (3, 6-i//3, 3, 3+i//4, 4+abs(8-i)//3, 3)[v]
            mark(i,0,1,depth,13,4*(i%3))
        x,y=wrap(64,64,17,4,15,13)
        for i in range(64):
            rect(64+i,y,1,2+i%3,13,8*(i%4)-8)
    elif guide:
        mark(7,4,2,1,11)
        mark(6,13,4,1,1,-32)
        x,y=wrap(64,64,17,4,15,4)
        rect(64,y+1,64,1,3)
        for i in (1,5,11,15):
            mark(i,0,1,4,10)
            mark(i,2,1,1,3,28)
        x,y=wrap(176,96,8,9,13,0)
        for i in range(4):
            mark(i*2,3-i,2,2,1,14)
        for u,row,n,h in [(208,128,7,13),(208,152,5,11)]:
            x,y=wrap(u,row,n,h,n,0)
            for i in range(4*n):
                rect(u+i,y+2+i%5//2,1,2,1,12)
                rect(u+i,y+5+i%5//2,1,1,11,-18)
    elif broker:
        x,y=wrap(64,64,18,9,16,0)
        for i in (0,1,2,6,9,14,17):
            mark(i,1,1,3+i%4,1,31)
        mark(8,2,2,7,1,24)
        mark(7,0,1,7,11,-5)
        for i in range(2):
            mark(3+i,6+i*2,11-2*i,1,1,23)
        wrap(144,64,15,3,13,0)
    else:
        x,y=wrap(64,64,17,5,15,8)
        rect(64,y+3,64,1,3)
        mark(7,1,3,3,10)
        mark(8,2,1,1,5)
        x,y=wrap(176,96,6,11,4,0)
        mark(1,1,4,8,1)
        mark(2,2,2,5,6,-22)

    x,y=wrap(0,96,16,18,9,2)
    # Jacket lapels, inset shirt, bandolier and rank tabs.
    for j in range(18):
        n=max(2,6-j//3)
        mark(8-n,j,n*2,1,8)
        mark(7-n,j,1,1,10)
        mark(8+n,j,1,1,3)
        if not broker:
            i=14-j*3//4
            mark(i-1,j,3,1,4)
            mark(i,j,1,1,4,23)
            mark(16+9+15-i,j,3,1,4)
        elif j%4==1:
            mark(6,j,4,1,3)
    mark(2,5,4,3,9)
    mark(2,5,2,1,3)
    mark(5,5,1,1,5)
    mark(2,7,3,1,7)
    if not broker:
        mark(7,9,3,3,10)
        mark(8,10,1,1,11)
    if v:
        # Change the weave, closures and side panels as well as the outer silhouette.
        x,y=wrap(0,96,16,18,9,[2,2,8,6,2,2][v])
        for j in range(18):
            if v==1:
                mark(max(0,12-j//2),j,3,1,8)
                mark(max(0,11-j//2),j,1,1,3)
            elif v==2:
                mark(7,j,2,1,4)
                if j%4==1: mark(6,j,4,1,7)
            elif v==3:
                mark(6,j,4,1,8)
                mark(7,j,2,1,3)
            elif v==4:
                for px in range(0,16,4): mark(px,j,1,1,8)
            elif v==5:
                mark(0,j,max(1,16-j),1,8)
                mark(max(0,15-j),j,1,1,10)
        for j in (1,13):
            rect(25,y+j,25,1,3 if v in (1,3,5) else 4)
    x,y=wrap(64,96,16,7,10,4)
    for i in range(0,52,5):
        rect(64+i,y+1,2,5,7 if i%2 else 10)
        rect(64+i,y+2,1,1,3)
    x,y=wrap(128,96,17 if guide else 18,3 if guide else 5,10 if guide else 11,8 if broker else 4)
    rect(128,y+1,54,1,3)
    x,y=wrap(0,128,7,12,7,2 if broker else 4)
    rect(0,y+7,28,2,9)
    mark(1,7,3,1,10)
    x,y=wrap(32,128,7,11,7,4)
    rect(32,y+1,28,1,10)
    mark(1,2,5,6,7 if not broker else 8)
    mark(2,2,3,1,3)
    mark(1,7,1,2,10)
    x,y=wrap(64,128,6,12,6,(0 if guide else 2,8,2,6,0,2)[v])
    rect(64,y+5,24,2,8)
    rect(64,y+6,24,1,3)
    x,y=wrap(96,128,7,5,7,7 if not broker else 2)
    rect(96,y+3,28,1,3)
    mark(2,1,3,1,10)
    mark(3,2,1,1,5)
    x,y=wrap(128,128,16,16,8,4)
    rect(128,y+5,48,2,10)
    for q in (2,11):
        mark(q+24,0,3,16,8)
        mark(q+24,6,3,3,7)
    x,y=wrap(0,160,14 if guide else 16 if broker else 8,10 if guide else 17 if broker else 8,2,2)
    rect(0,y+(8 if guide else 15 if broker else 6),36,1,3)
    for i in range(2,35,6):
        rect(i,y,1,7,8)
    x,y=wrap(64,160,5,7,6,4)
    rect(64,y+2,22,2,10)
    x,y=wrap(96,160,7,4,9,4)
    rect(96,y+3,32,1,9)
    x,y=wrap(160,160,6,10,6,(2 if broker else 4,2,4,6,0,8)[v])
    rect(160,y+2,24,2,8)
    rect(160,y+7,24,1,10)
    mark(1,3,4,3,7)
    mark(2,4,2,1,5)
    if name == 'gungan_resident':
        # Irregular rosettes run down the soft ears. Use separate UVs for each hinged section.
        for u,row,w,h,d in ((192,96,5,10,8),(192,120,4,13,10),(192,148,3,10,8),(224,148,2,5,5)):
            left,top=wrap(u,row,w,h,d,0)
            for side in (u,left+w):
                for j in range(h):
                    rect(side,top+j,1,1,11,-32)
                    rect(side+d-2,top+j,2,1,1,15)
                for j in range(0,h-1,4):
                    spot=side+1+rng.randrange(max(1,d-5))
                    rect(spot,top+j,min(3,d-3),2,1,4)
                    rect(spot+1,top+j,1,1,0,17)
            for j in range(2,h,5):
                rect(left,top+j,w,1,1,16)
        for i in range(50):
            u,row = rng.randrange(1,61),rng.randrange(65,94)
            rect(u,row,2,1,1,15)
            rect(u,row+1,1,1,11,-28)
        # Braided collar with a brass rim, repeated around the back.
        for i in range(58):
            rect(128+i,107+i%5//2,1,2,10,i%3*7)
            rect(128+i,111,1,1,3,5)
    suffix = '_'+str(v) if v else ''
    atlas.save(OUT/f'{name}{suffix}.png')
    if name in ('rodian_mechanic','duros_pilot','aqualish_stevedore','gungan_resident'):
        materials(atlas, ink, name+suffix)


def materials(atlas, ink, stem):
    # Match painted highlights to their closest material, including the tailored UV islands.
    import numpy as np
    rgb = np.asarray(atlas, dtype=np.float32)
    mat = ((rgb[:,:,None,:] - np.array(ink))**2).sum(axis=3).argmin(axis=2)
    spec = np.full((*mat.shape,4), [48,10,0,255], dtype=np.uint8)
    spec[mat==5] = [224,12,0,255]
    spec[mat==7] = [171,230,0,255]
    spec[mat==10] = [183,234,0,255]
    spec[mat==12] = [205,10,0,255]
    Image.fromarray(spec).save(OUT/f'{stem}_s.png')
    relief = rgb.mean(axis=2)
    dy, dx = np.gradient(relief)
    normal = np.stack((128-dx*.38,128+dy*.38,240+relief*.055,255+0*relief),axis=2)
    Image.fromarray(normal.clip(0,255).astype('uint8')).save(OUT/f'{stem}_n.png')


if __name__ == '__main__':
    for name,variants in colors.items():
        for i,palette in enumerate(variants):
            paint(name,i,palette)
