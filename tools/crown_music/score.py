"""Crown of Ash / Пепельная корона. D minor, 4/4, 128 bpm, 64 bars.
Run with the path to the VSCO 2 CE library as the sole argument.
"""
import sys

from acoustics import export
from orchestra import Orchestra

# Bass, upper voices and the note the ostinato leans against. MIDI 60 = C4.
HARMONY = {
    "d": (38, (50, 57, 65), 63),   # D minor
    "e": (39, (51, 58, 67), 65),   # Neapolitan
    "b": (34, (50, 58, 65), 69),
    "g": (31, (50, 58, 67), 65),
    "a": (33, (49, 57, 64), 70),
    "c": (36, (48, 55, 64), 62),
    "f": (41, (53, 57, 60), 64),
    "x": (38, (51, 58, 67), 62),   # Eb/D
    "s": (33, (50, 57, 64), 67),   # A sus4
}
# The eight stanzas are each fifteen seconds.
BARS = ("dxdd bgea", "ddbe dgsa", "dbgc fbea", "ddxe bgsa",
        "bgde bgsa", "dxdg bcea", "dbgc fbea", "ddbe dgsa")
BARS = "".join(BARS).replace(" ", "")

# Each pair gives a pitch and the beats it occupies. A zero is a rest.
CALL = [
    [(50, 2.5), (57, 1), (58, .5)], [(57, 1.5), (53, .5), (50, 2)],
    [(53, 1.5), (50, .5), (46, 1), (50, 1)], [(51, 3), (55, 1)],
    [(57, 1.5), (62, 1), (61, .5), (57, 1)], [(58, 1.5), (55, .5), (50, 2)],
    [(52, 1.5), (50, .5), (45, 1), (50, 1)], [(49, 2.5), (0, .5), (45, 1)],
]
WINGS = [
    [(62, 2), (60, .5), (58, .5), (57, 1)], [(58, 2.5), (53, .5), (50, 1)],
    [(55, 1.5), (58, .5), (62, 1.5), (65, .5)], [(64, 2.5), (60, 1), (55, .5)],
    [(57, 2), (60, 1), (65, 1)], [(62, 1.5), (58, .5), (57, 1), (53, 1)],
    [(55, 1), (51, 1), (50, 1.5), (51, .5)], [(52, 1.5), (49, .5), (45, 2)],
]
ASH = [
    [(65, 3), (62, 1)], [(67, 1.5), (65, .5), (62, 2)],
    [(69, 3), (67, .5), (65, .5)], [(67, 2), (63, 2)],
    [(62, 3), (58, 1)], [(55, 1.5), (58, .5), (62, 1), (65, 1)],
    [(64, 1.5), (62, 1.5), (57, 1)], [(61, 3), (0, 1)],
]


def melody(o, bar, phrase, section, gain, transpose=0, pan=None, offset=0):
    for i, line in enumerate(phrase):
        assert sum(d for _, d in line) == 4
        beat = (bar+i)*4
        for note, dur in line:
            if note:
                level = gain*(1 if dur >= 1.5 else .84 if dur >= 1 else .68)
                o.play(section, beat, note+transpose, dur*.91, level, pan, offset)
            beat += dur


def lead(o):
    # The first three notes emerge behind the roar, then the horns answer.
    melody(o, 0, [[(38, 3), (0, 1)], [(39, 2), (38, 1), (0, 1)],
                  [(38, 1.5), (45, 1), (46, .5), (45, 1)], [(41, 2), (38, 2)]],
           "bone", .43)
    melody(o, 4, [[(50, 2.5), (53, .5), (58, 1)], [(55, 3), (50, 1)],
                  [(51, 1.5), (50, .5), (51, 1), (55, 1)], [(52, 2), (49, 1), (45, 1)]],
           "horn", .49)
    for start, phrase in [(8,CALL), (16,WINGS), (48,WINGS), (56,CALL)]:
        strength = 1.1 if start >= 48 else 1
        melody(o, start, phrase, "horn", .52*strength)
        melody(o, start, phrase, "horn", .27*strength, pan=.19, offset=-9)
        melody(o, start, phrase, "cello", .32, pan=.42)
        if start != 8:
            melody(o, start, phrase, "vln", .29*strength, 12)
        if start >= 48:
            melody(o, start, phrase, "bone", .27, -12)
    melody(o, 24, CALL[:2], "bone", .5, -12)
    melody(o, 26, [[(51,1.5), (55,1), (58,1.5)], [(63,2), (62,1), (58,1)]], "cello", .49)
    melody(o, 28, CALL[4:], "horn", .38)
    melody(o, 32, ASH, "vln", .36)
    melody(o, 32, ASH, "cello", .31, -12)
    melody(o, 40, [[(50,2.5), (57,1), (58,.5)], [(55,2), (51,1), (50,1)],
                   [(50,1.5), (53,.5), (57,1), (62,1)], [(58,2), (55,2)]], "horn", .46)
    melody(o, 44, [[(62,2), (65,1), (62,1)], [(64,1.5), (60,.5), (55,2)],
                   [(58,1), (55,1), (51,1), (50,1)], [(49,3), (0,1)]], "vln", .35, 12)


def strings(o, bar, root, chord, tension):
    b = bar*4
    stanza, index = divmod(bar, 8)
    motion = [.74, .94, 1, 1.04, .36, .91, 1, 1.08][stanza]
    if stanza == 4 and index < 6:
        o.play("cello", b, root+12, 3.9, .18)
        o.play("trem", b, chord[-1]+12, 3.89, .089)
        return
    if bar in (31, 47, 63):
        length = 4 if bar == 31 else 6
    else:
        length = 8
    # Interlocking 3+3+2 strokes. The basses accent the long bows.
    fifth = root+7
    figures = [
        [root, root, fifth, root, root, fifth, root+12, fifth],
        [root, fifth, root+12, fifth, root, root, fifth, root+12],
        [root, root, root, fifth, root, root, root+12, fifth],
        [root, fifth, root, root+12, fifth, root, fifth, root],
    ]
    pattern = figures[(stanza + index//2) % 4]
    for j in range(length):
        t = b+j*.5
        accent = j in (0,3,6)
        level = motion*[1.1, .52, .66, 1, .61, .48, .92, .57][j]
        o.play("bow", t, pattern[j], .42 if accent else .32, .42*level)
        if accent:
            o.play("bass", t, root-12 if root>=40 else root, .52, .33*level)
        if bar >= 2 and (stanza != 4 or accent):
            lo, mid, top = chord
            notes = [lo, mid, lo, top, mid, lo, mid, tension if index%2 else top]
            o.play("viola", t, notes[j], .36, .22*level)
        if stanza in (2,3,5,6,7) and (index >= 2 or stanza != 5):
            n = [chord[1], chord[2], chord[1], chord[0]+12, chord[1], chord[2], tension, chord[1]][j]
            o.play("spic", t, n+12 if n<63 else n, .34, .136*level)
            if (j in (2,5,7) and stanza in (3,5,7)) or (stanza==6 and index>5):
                o.play("spic", t+.25, chord[0]+12, .23, .078*motion)
    if index in (3,6,7) or stanza == 3:
        o.play("trem", b, chord[1]+12, length*.48, .095*motion, .34)


def harmony(o, bar, root, chord):
    b = bar*4
    stanza, i = divmod(bar, 8)
    if bar not in (31, 39, 47, 63):
        o.play("tuba", b, root, 3.55 if i%2==0 else 2.23, .29 if stanza!=4 else .135)
    if stanza in (0, 1, 2, 5, 6, 7):
        o.play("cello", b, chord[0], 3.92, .21)
        o.play("vln", b, chord[2] + (12 if bar in (14,15,54,55) else 0), 3.85,
               .125 if stanza in (0,5) else .19, -.46)
    if stanza in (2,6,7) or bar in (6,7,30,31,45,46,47):
        o.play("bone", b, chord[1]-12, 1.41, .21)
        o.play("bone", b+1.5, chord[0]-12, .78, .16)
    if stanza == 4 or bar in (0,1,6,7,12,13,14,15,28,29,30,31,44,45,46,47) or stanza in (2,6,7):
        v = [.116,.135,.155,.13,.205,.135,.162,.178][stanza]
        o.choir(b, chord, 3.78 if bar not in (31,47,63) else 2.75, v, stanza in (2,6,7))
        if stanza in (4,6,7):
            o.choir(b, [chord[1]+12], 3.78, .111, True)


def drums(o, bar, root):
    b = bar*4
    stanza, i = divmod(bar, 8)
    power = [.82, .97, .98, 1.14, .50, .92, 1.05, 1.08][stanza]
    if stanza == 4 and i < 6:
        if i%2 == 0:
            o.weight(b, root, .74, 2.45)
            o.drum("skin", b, .34, .89, 2.2)
        return
    # The low choir of drums gives way to a half-time march in the bridge.
    grooves = [
        [(0,1), (1.5,.71), (3,.85)],
        [(0,1), (.75,.41), (2,.85), (3.5,.51)],
        [(0,1), (1.5,.78), (2.5,.43), (3.0,.8)],
        [(0,1), (1.5,.73), (2,.81), (3,.6), (3.5,.56)],
        [(0,1), (1,.44), (1.5,.69), (2.75,.48), (3,.78)],
    ]
    groove = grooves[(i + 2*(stanza%3))%5]
    if bar in (0, 1, 31, 47, 63):
        groove = [(0,1), (1.5,.62)]
    if stanza in (2,3,5,6,7) and bar not in (31,47,63):
        # A second player responds from the far side of the hall.
        for dt in ([.5, 1.25, 2.5, 3.75] if i%2 else [.75, 1.75, 2.5, 3.5]):
            o.drum("rim", b+dt, .096*power, .93+.03*dt, .41, -.53, .42)
    for dt, v in groove:
        t = b+dt
        level = v*power
        if dt == 0 or v >= .7:
            o.weight(t, root if root < 40 else root-12, 1.12*level, 1.20 if dt==0 else .8)
            o.drum("gran" if dt==0 else "skin", t, .59*level, .97 if dt==0 else 1.18, 1.42)
        note = 440*2**((root-69)/12)
        o.drum("low", t, .425*level, note/61, .83, -.28)
        o.drum("rim", t+.029, .226*level, .56+v*.083, .66, .32, .42)
        if i%2:
            o.drum("mid", t+.016, .26*level, note*1.5/71, .74, .19)
    if stanza in (1,2,3,5,6,7) and bar not in (31,47,63):
        for dt in ([1,3] if stanza in (3,7) else [2]):
            o.drum("snare", b+dt, .256*power, .79, .84, -.12, .43)
            o.drum("rim", b+dt-.043, .114*power, .95, .47, .24, .33)
        if i%2 == 1:
            for j in range(3):
                o.drum("ghost", b+3.25+j*.25, (.061+j*.035)*power, 1-.08*j, .47, .32)
    if i == 7 or bar in (3,11,19,27,43,51,59):
        count = 8 if i==7 else 4
        for j in range(count):
            dt = 4-(count-j)*.25
            hit = (.105+j/count*.239)*power
            o.drum(["mid","high","low"][j%3], b+dt, hit, 1.25-j*.038, .56, .35-j*.083)
            if bar not in (31, 63):
                o.drum("ghost", b+dt+.022, hit*.59, .93 + .03*(j%2), .4, -.25)


def colours(o):
    for bar in (0, 4, 8, 16, 20, 24, 28, 32, 40, 44, 48, 52, 56, 60):
        b = bar*4
        big = bar%8==0
        o.drum("crash" if big else "wash", b, .16 if big else .11, .83, 4.5, .26, .48)
        if big:
            o.drum("gong", b, .235 if bar!=32 else .18, .696, 5, -.23, .42)
            o.drum("crash", b-.04, .111, .88, 1.85, -.45, .55, reverse=True)
        if bar in (8, 16, 24, 40, 48, 56):
            o.drum("swell", b-7.5, .118, 1.01, 5.2, -.22, .45)
            o.drum("roll", b-3.85, .139, .83, 1.76, .27, .33, reverse=True)
    for bar, dt, semitones in [(0,0,-10), (2,0,-10), (5,0,-5), (7,2,-11), (24,0,-10),
                               (32,0,-10), (33,2,-5), (34,0,-3), (35,0,-9), (38,0,-3),
                               (40,0,-10), (48,0,-10), (56,0,-10), (62,0,-3)]:
        o.drum("bell", bar*4+dt, .155, 2**(semitones/12), 4.38, -.23, .56)
    for bar in (11, 15, 23, 24, 25, 26, 27, 30, 43, 45, 50, 54, 57, 59, 61):
        o.drum("metal", bar*4+1.5, .073, .64, 1.3, .46, .71)


if __name__ == "__main__":
    orchestra = Orchestra(sys.argv[1])
    lead(orchestra)
    for bar, symbol in enumerate(BARS):
        root, chord, tension = HARMONY[symbol]
        strings(orchestra, bar, root, chord, tension)
        harmony(orchestra, bar, root, chord)
        drums(orchestra, bar, root)
    colours(orchestra)
    export("music/crown_of_ash", orchestra.finish())
