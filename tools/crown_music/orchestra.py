"""Small offline sampler. Velocities are relative to the loudest 60 ms of a take."""
from functools import lru_cache
from pathlib import Path
import re

import numpy as np
import soundfile as sf
from scipy import signal

from acoustics import RATE, band, env, hall, master, seconds

BEAT = 60/128
BARS = 64
# Directory relative to VSCO 2 CE, dynamic layer, pan, lead time and room send.
SECTIONS = {
    "bass":  ("Strings/Solo Contrabass/Spic", 3, .19, .092, .19),
    "bow":   ("Strings/Cello Section/spic", 2, .28, .064, .23),
    "cello": ("Strings/Cello Section/susvib", 3, .22, .090, .29),
    "viola": ("Strings/Viola Section/spic", 2, -.24, .056, .28),
    "spic":  ("Strings/Violin Section/Spic", 2, -.38, .073, .28),
    "vln":   ("Strings/Violin Section/susVib", 2, -.30, .096, .34),
    "trem":  ("Strings/Violin Section/Trem", 2, -.16, .081, .37),
    "horn":  ("Brass/F Horn/sus", 3, -.15, .043, .39),
    "bone":  ("Brass/Tenor Trombone/sus", 3, .16, .040, .31),
    "tuba":  ("Brass/Tuba/sus", 3, .04, .040, .24),
}
DRUMS = {
    "gran": "BDrumNewhit_v7_rr1_Sum", "skin": "BDrumNewhit_v5_rr1_Sum",
    "low": "Timpani/Timpani2_Hit_v4_rr1_Sum", "mid": "Timpani/Timpani3_Hit_v4_rr1_Sum",
    "high": "Timpani/Timpani4_Hit_v4_rr1_Sum", "rim": "Snare2-HitNS_v6_rr1_Sum",
    "snare": "Snare2-HitSN_v7_rr1_Sum", "ghost": "Snare2-HitSN_v5_rr1_Sum",
    "roll": "Snare2-rollSN_v5_rr1_Sum", "bell": "TB_hit_C4_v4_rr1",
    "metal": "Anvil_Hit1_v2_Sum", "crash": "cymbal-crash1_ff_rr1",
    "wash": "susCymb1-hit_f_rr1", "gong": "gongHit_f",
    "swell": "susCymb1-cresc-Median_v1",
}


def pitch(name):
    # The library labels middle C as C3.
    return 24 + 12*int(name[-1]) + "C D EF G A B".index(name[0]) + ("#" in name)


def unit(x):
    window = int(.06*RATE)
    y = x[:len(x)//window*window].reshape(-1, window)
    return x / np.sqrt(np.max(np.mean(y*y, axis=1)))


@lru_cache(maxsize=160)
def read(path):
    x, rate = sf.read(path, dtype="float32", always_2d=True)
    assert rate == RATE, path
    return unit(band(x.mean(1), 30, 15900))


def shift(x, factor, length):
    n = min(len(x)-1, int(length*RATE*factor)+2)
    at = np.arange(0, n-1, factor)
    i = at.astype(np.int32)
    return (x[i] + (x[i+1]-x[i])*(at-i)).astype(np.float32)


@lru_cache(maxsize=128)
def voices(note, bright, side):
    # Wordless choir. Each voice has its own pitch drift, vibrato and vocal tract.
    rng = np.random.default_rng(note*331 + 2*bright + side)
    t = seconds(2.8)
    base = 440*2**((note-69)/12)
    out = np.zeros_like(t)
    for i in range(4):
        phase = rng.uniform(0, 2*np.pi)
        vib = np.sin(2*np.pi*t*rng.uniform(4.5, 5.4) + phase)*.0042
        drift = .003*np.sin(8*t + i) - .014*np.exp(-22*t)
        p = np.cumsum(base/RATE*(1 + vib + drift + rng.uniform(-.009, .009)))
        # A breathy glottal source filtered to an open 'ah' or a darker 'oh'.
        voice = signal.sawtooth(2*np.pi*p, width=.86) + .065*rng.standard_normal(len(t))
        formants = [(780, 1070), (475, 825)][not bright]
        resonance = 1.18 if note>=60 else 1
        for f, width, gain in [(formants[0], 95, 1), (formants[1], 127, .74),
                               (2590, 223, .2), (3420, 318, .11)]:
            center = f*resonance*rng.uniform(.935, 1.065)
            out += gain*band(voice, center-width, center+width)
        out += .07*voice
    return unit(band(out, 101, 5100))


class Orchestra:
    def __init__(self, library):
        self.home = Path(library)
        self.rng = np.random.default_rng(6682)
        self.takes = {}
        self.dry = np.zeros((round(RATE*BARS*4*BEAT), 2), dtype="float32")
        self.send = np.zeros_like(self.dry)
        for key, (folder, layer, *_) in SECTIONS.items():
            samples = self.takes[key] = {}
            for file in sorted((self.home/folder).glob("*.wav")):
                m = re.search(r"_([A-G]#?\d)_v"+str(layer), file.stem)
                if m:
                    samples.setdefault(pitch(m[1]), []).append(file)
            if not samples:
                raise FileNotFoundError(folder)

    def mix(self, at, x, gain, pan, send):
        # Wrap both anticipations and releases over the seam.
        n = len(self.dry)
        i = round(at*RATE) % n
        a = np.sqrt((1 - pan)*.5)*gain
        b = np.sqrt((1 + pan)*.5)*gain
        for bus, scale in ((self.dry, 1), (self.send, send)):
            for side, v in enumerate([a, b]):
                mono = x*(scale*v)
                bus[i:i+len(x), side] += mono[:n-i]
                if i+len(x)>n:
                    bus[:i+len(x)-n, side] += mono[n-i:]

    def play(self, section, beat, note, duration, gain, pan=None, cents=0):
        _, _, pos, lead, wet = SECTIONS[section]
        short = section in ("bow", "viola", "bass", "spic")
        samples = self.takes[section]
        key = min(samples, key=lambda n: abs(n-note))
        take = samples[key][int(self.rng.integers(len(samples[key])))]
        rate = 2 ** ((note-key + cents*.01 + self.rng.uniform(-.037,.037))/12)
        body = duration*BEAT + lead
        tail = .093 if short else min(.23, body*.5)
        x = shift(read(take), rate, body + tail)
        t = np.arange(len(x))/RATE
        attack = .009 if short else min(.08, body*.18)
        x *= env(t, 0,0, attack,1, body*.67,1 if short else 1.12, body,.89, body+tail,0)
        x *= np.minimum(1, (t[-1]-t)/tail)
        gain *= {"bone": .78, "horn": .8, "vln": .83, "cello": .86}.get(section, 1)
        self.mix(beat*BEAT-lead + self.rng.normal(0,.009), x, gain*self.rng.uniform(.92,1.08),
                 (pos if pan is None else pan) + self.rng.uniform(-.06,.06), wet)

    def choir(self, beat, notes, length, gain, bright=False):
        for i, note in enumerate(notes):
            for side in range(2):
                at = beat*BEAT - self.rng.uniform(.073,.112)
                t = seconds(length*BEAT + .43)
                end = length*BEAT + .09
                volume = env(t, 0,0, .17,.72, end*.78,1, end,.76, t[-1],0)
                x = voices(note, bright, side)[:len(t)]
                self.mix(at, x*volume, 1.16*gain/(1+.08*i), side*1.14-.57, .53)

    def drum(self, name, beat, gain, rate=1, decay=1.3, pan=0, wet=.23, reverse=False):
        x = shift(read(self.home/"Percussion"/(DRUMS[name]+".wav")),
                  rate, decay)
        t = np.arange(len(x))/RATE
        x *= env(t, 0,0, .001,1, t[-1]*.35,.86, t[-1],0)
        at = beat*BEAT + self.rng.normal(0,.004)
        if reverse:
            at -= t[-1]
            x = x[::-1].copy()
        boost = {"rim": 1.72, "snare": 1.59, "ghost": 1.33, "crash": 1.24, "low": 1.16,
                 "mid": 1.25, "gran": 1.31, "skin": 1.35, "roll": 1.27}.get(name, 1)
        self.mix(at, x, gain*boost, pan, wet)

    def weight(self, beat, note, gain, decay):
        # Tuned low impact with a downward pitch transient and a noisy drum skin.
        t = seconds(decay)
        f = 440*2**((note-69)/12)
        a = 2*np.pi*f*t + 8.5*(1-np.exp(-58*t))
        x = np.tanh(1.47*np.sin(a) + .53*np.sin(2.006*a) + .39*np.sin(3.017*a))
        x += 2.8*band(self.rng.normal(size=len(t)), 150, 3200)*np.exp(-41*t)
        x += .59*np.sin(.52*a)*np.exp(-1.69*t)
        x *= np.exp(-3.55*t/decay)*env(t, 0,0, .006,1, decay*.8,1, decay,0)
        self.mix(beat*BEAT, x, gain*1.18, 0, .12)

    def finish(self):
        for side in (0,1):
            room = .77*self.send[:, side] + .23*self.send[:, 1-side]
            self.dry[:, side] += hall(room, 772+side, 2.85, .022, 128, 6600, True)
        # Prime the master filters with the previous bar to keep phase continuous.
        x = np.concatenate((self.dry[-RATE:], self.dry))
        x = band(x, 32, 16400)
        x -= .26*band(x, 240, 550, 1)
        x += .84*band(x, 3000, 0, 1)
        return master(x[RATE:], .143, loop=True)
