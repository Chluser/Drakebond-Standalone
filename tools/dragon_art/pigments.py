"""Indexed pixel ramps and face glyphs for Drakebond's nine original hides.

All maps are compiled from local cube coordinates, with no raster input.
Rows on the cheek run from the bridge of the nose toward the back of the skull.
"""
from typing import NamedTuple
from math import hypot, sin, cos, pi, floor, atan2, sqrt
from functools import lru_cache


class Dye(NamedTuple):
    hide: tuple
    wing: tuple
    belly: tuple
    horn: tuple
    gem: tuple
    metal: tuple


def ramp(colors):
    return tuple(tuple(bytes.fromhex(c)) for c in colors.split())


def dye(hide, wing, belly, horn, gem, metal):
    d=Dye(*(ramp(x) for x in (hide,wing,belly,horn,gem,metal)))
    assert tuple(map(len,d))==(7,7,5,5,5,5)
    return d


PALE_GOLD='48272a 996032 d99236 ffc95f fff1b6'
STEEL='16233d 3e5270 718aab b0d4dd e7fffc'
IVORY='442434 895143 bd8863 e6bb87 ffe4b6'
MATERIALS={
    'fire':dye('100e1d 231a2d 382739 524052 745063 9f6861 e0a072',
        '1b101d 40132a 711a24 a62919 da4620 f68119 ffd64b',
        '36172a 662332 a2462a da7334 ffa948', '3b2131 73393d b2613f ee9c52 ffce7a',
        '79201b d7370b ff6709 ffbd17 fff19b',PALE_GOLD),
    'ice':dye('0c204b 23467b 326eb1 609ddb 8ac9f5 c1ecff f3ffff',
        '14428c 1759aa 287fcd 53a9f6 76dcff b3f7ff f3ffff',
        '3056a2 5d96dd 94d2f3 c5f0ff f1fcff','0c448f 1b70c3 55bff6 9cf7ff f9ffff',
        '032855 078cda 19eaff 9afcff ffffff',STEEL),
    'water':dye('041831 063453 085674 0c788c 1aa9ab 5edacd a2efd5',
        '041a3a 002e61 005589 0586aa 14babf 57e8d1 c6fff0',
        '154861 2d8391 61bab5 a8e5cb dbffdc','0c3750 0d6b7b 1aada2 73e1bf c4ffcb',
        '015473 069eac 17f5df 86fff4 f2ffff','292a40 79644e b99555 e7ce83 f7fbd0'),
    'forest':dye('142320 1b3927 2d5029 497333 75a136 a4c847 dff276',
        '10251d 183b28 2f5823 55832a 85af32 bcd942 e4f782',
        '462e21 775033 a57642 cfa35c efcd7a','392124 653a29 91552e c18242 f0b966',
        '4d6717 84911b d6ed12 f4fa77 fff8be','3d2620 7c4727 b16b31 e09945 ffdc7d'),
    'ghost':dye('080e25 141b36 242f55 3a4978 546499 8799bf cad5ec',
        '08182e 132546 234469 306880 42948d 5ac8b1 98ffcd',
        '1e3055 415a80 7692af 9ad3c6 cafeeb','152048 344b77 577496 8bd9cd d9fff5',
        '0a625e 149f8e 2debb2 88ffdc dbfff5','282344 514671 8575ab b1a7d6 e5fff9'),
    'nether':dye('1a0e20 381222 5c142c 8f2335 bf3343 e0544c ff8a63',
        '1b0c1f 3a1027 600e29 8c1632 b82735 e5463a ff835b',
        '140f1f 2b1d30 452338 75394a b95a55',IVORY,
        '620824 c5072b ff1031 ff5742 ffb999','411d23 893c22 c47c28 ffc142 fff1a6'),
    'aether':dye('242446 495381 677dad 92a4d5 bac6ed e3e6f4 fffcf0',
        '2f365f 5a689b 8398c4 a6b7e0 c7d4ee eaeefa fffbf1',
        '665155 9f7061 d5a358 efcb83 fff0bb','6c3e36 a35824 d88316 f8b72a ffec98',
        '97400e e56d06 ffa812 ffdd56 fff7ac','502d36 975425 ce8621 f8b72a fff4ad'),
    'end':dye('0b081c 19112b 291741 3c245e 60398b 975dcd e39af6',
        '0f0923 1d0f36 36145d 531a83 7829b4 a954e5 ed8fff',
        '190f36 33195b 53277e 7740a3 b05acc','220e39 562079 8a36bf c772ef f5baff',
        '5c1377 bd21d5 ec53ff f289fa ffd6ff','302243 584376 9575bf cbb1fb fff5f4'),
    'crown_mother':dye('100e1b 1f1b30 312c44 504660 79657c a48b89 c9ad94',
        '210e22 3b1029 5e1b33 822c3b ab3844 c35045 f38354',
        '33202b 674032 986439 c6904a f2bd64','362130 753829 ab6632 e7ac54 ffe599',
        '8a1e10 d53e13 ff831b ffd35c ffffba',PALE_GOLD),
}
NONE=(0,0,0,0)
WHITE=(255,252,218)


def hashp(x,y,seed=0):
    a=(x*73856093 ^ y*19349663 ^ seed*83492791)&0xffffffff
    a=(a^(a>>16))*0x45d9f3b
    return (a^(a>>16))&0x7fffffff


def tint(rgb,weight):
    return tuple(max(0,min(255,round(x*weight))) for x in rgb)


def lit(rgb,strength=210):
    return rgb,strength


def unpack(pixel):
    return (pixel,0) if len(pixel)==3 else pixel


def clamp(i):
    return max(0,min(6,int(i)))


def kite(u,v,s=1.0):
    return abs(u)+abs(v)*s


def star(u,v,r):
    return min(abs(u),abs(v))<=.54 and max(abs(u),abs(v))<=r or abs(u)+abs(v)<=r*.48


def gem(d,u,v,r):
    k=kite(u,v,.76)
    if k>r+1:return None
    if k>r:return d.hide[0]
    if k>r-1:return d.metal[4 if u+v<=0 else 2]
    if k>=r-2:return d.gem[0]
    return lit(d.gem[4 if u<0 and v<0 else 2 if v>0 else 3],164)


def flower(u,v):
    a,b=abs(u),abs(v)
    if a+b==0:return lit((255,193,35),163)
    if max(a,b)<=1:return (255,234,120) if a*b else (255,248,200)
    if max(a,b)==2 and min(a,b)<2:return (255,255,231) if u+v<0 else (255,238,172)
    if max(a,b)==3 and min(a,b)==0:return (255,254,217)
    return None

# Each 16 x 16 tile is hand placed. Both cheeks use the same local coordinate
# system, including the little point of reflected light on the iris.
# 0..6 hide, a..e belly, t..x horns, + and * accent, A/B/C iris, @ catchlight.
CHEEKS={
'fire':[
'2334332212433211','3544331255431254','1322212443224432','2310000001233211',
'100AABBBA0212111','10ABA0CBA012++43','210AA0BA012*+223','1321000013213432',
'2311343321313342','11433211+3422110','22314421+441+012','1b21343*+111*122',
'bcd210122a012342','acdcb1abccbaa132','aacddbcccbcbba11','1aaabbbaaa1aab21'],
'ice':[
'3446554334565434','4455643445654345','4564435666543566','2445666654335665',
'1110000012346543','10AA@BB012455654','120AAA0125644556','4321001253456554',
'5643223556654435','4456344433456655','3356565145433566','6565454314545355',
'4456666542346543','deed456655235654','cdeeedd565454465','bcccddeedde55434'],
'water':[
'2333334223443332','3433443322111223','2223344544344334','2210001334112233',
'210ACB0123244554','10AC0BA012144543','10BA0AA012345432','210BBB0123443211',
'3432443312321543','45+4521114252433','2322120345245433','2221+15432153212',
'abcc124322132+23','bccdddeccba11231','cddddeedddccba12','bccdddcccbbbbaaa'],
'forest':[
'3424321633243435','3345432542435432','2223443543343324','3544555434212344',
'2110000001434453','210B@0BA01245542','210AA0A0123v3531','231100012342v214',
'3412332113422413','3434214321122454','2212434332135442','3v11235441232431',
'abvv113211v11123','bcccabbvvvabcbc1','ccddccccbbbccaa1','abbcccbaaaa12121'],
'ghost':[
'2233443232123422','3443343112432211','12343215ccd44332','1322bcdecba13344',
'1000000011344322','00A@CCC+00112211','10BCBBB001**+233','11*0000012+3*+23',
'1+34cc3224211*+1','34cdeedcb13432+1','2acd1ccdeeb11232','1bc21b211ceec111',
'acd111112abccca1','cdcb11111b11bcca','ccdbcaa1112111bc','bbccba1a11221112'],
'nether':[
'1213422101112234','2342101134443321','3421023445411321','2123555432110033',
'1100000024111211','00AAAAAA012vvv22','210AB0A0133www11','32210001244v0112',
'13222334543v0112','c115544322111143','bc14211334322541','abb1101344213211',
'cabc210001111122','dbcbcb1123331101','abccccbb11111011','11abbbbbbcaa1111'],
'aether':[
'3345654435665432','4445665544456554','5554wwww55655445','345vxxxwv4445565',
'2111000014556543','210BCCAA12655456','10BA00A014556654','3410001123534566',
'455ww65422356555','3544vwwwv3446654','453354343w456545','5654356543545665',
'ww6554556654v565','vvwwwv4656543v44','ddvvwvvwwv565432','bccdddddvvwvvv32'],
'end':[
'2112412112354121','3433111344431112','1112133441123443','2234565421234332',
'1000000011122111','00AA@AAA01234433','00ABCBAA11344211','2110A0002112+113',
'43212334212+*+12','1224342211+414+1','00223213442+*+11','111011231321+121',
'2111111022111243','bba1110011213432','acbbba1220011121','aacbbbba11111221'],
'crown_mother':[
'122233vwwv332112','23445vxxwwv34423','3454vwwttwwv3445','2334wwwwwwv34423',
'100000000112vww2','10AB@ABBA01453wv','110AA0AA0134443v','3210000112321222',
'v31123vvwvv11234','vwwwvvv21vwwv333','2uuvv11234vuvwv2','34212213441112vw',
'21234342112uvv23','abc12111uwv33331','bbccbbcvvvbba122','abbcbbbaaabbaa11'],
}
for breed,rows in CHEEKS.items():
    assert len(rows)==16 and all(len(r)==16 for r in rows),(breed,[(r,len(r)) for r in rows if len(r)!=16])


def cheek(k,d,x,y):
    ch=CHEEKS[k][y][x]
    if ch.isdigit():return d.hide[int(ch)]
    if ch in 'abcde':return d.belly[ord(ch)-97]
    if ch in 'tuvwx':return d.horn[ord(ch)-116]
    if ch in 'ABC':return lit(d.gem[2+'ABC'.index(ch)],249)
    if ch=='@':return lit(WHITE,255)
    if ch=='*':return lit(d.gem[3],221)
    if ch=='+':return lit(d.gem[2],160)
    raise ValueError(ch)
