"""Growl, double-voiced bellow, trailing breath and the resonance of the vault."""
import numpy as np
from acoustics import RATE, band, env, export, hall, master, rms, seconds

rng = np.random.default_rng(1678)
t = seconds(4.6)


def air(lo, hi):
    x = band(rng.standard_normal(len(t)), lo, hi)
    return x / rms(x)


def throat(pitch, scale, roughness):
    # Irregular vocal folds and period doubling, mixed with turbulent airflow.
    f = pitch * (1 + roughness * (.047*air(3, 21) + .043*air(33, 155)))
    a = 2*np.pi*np.cumsum(f)/RATE
    reed = np.sin(a + .73*np.sin(a) + .47*np.sin(.501*a) + .19*air(160, 1800))
    source = np.tanh(2.8 * (reed + .63*np.sin(.496*a) + .33*air(95, 1550)))
    source *= .74 + .28*np.cos(.248*a) + .12*air(5, 65)
    # Mouth opens at the top of the scream, then closes into a chest growl.
    opened = env(t, 0,0, .35,.12, .57,.95, .88,.78, 1.17,1, 1.63,.18, 1.92,.49, 2.45,0)
    shut = 2*band(source, 128*scale, 340*scale) + 2.4*band(source, 505*scale, 710*scale)
    wide = 2.3*band(source, 345*scale, 625*scale) + 2.1*band(source, 840*scale, 1090*scale)
    rasp = band(source + .15*air(800, 3900), 1450*scale, 2420*scale)
    return (1-opened)*shut + opened*wide + (.56 + .4*opened)*rasp + .5*source


f0 = env(t, 0,44, .23,56, .34,50, .40,82, .54,112, .63,87, .87,101,
         1.12,125, 1.32,93, 1.61,64, 1.74,58, 1.90,81, 2.23,51, 2.61,37, 3.2,32)
swell = env(t, 0,0, .052,.52, .23,.68, .31,.29, .385,1.52, .53,1.26,
            1.1,1.06, 1.38,.83, 1.65,.43, 1.87,.74, 2.25,.39, 2.56,.18, 2.93,0)
hiss = (.34*air(240, 680) + .17*air(1600, 6200)) * env(
    t, 0,0, .18,.58, .34,.16, .43,1, .63,.36, 1.36,.3, 1.73,.08, 2.12,.4, 2.93,0)
cry = throat(f0, 1., 1.) + .71*throat(.73*f0, .76, 1.45)
cry += throat(f0*2.39, 1.72, .72)*env(t, 0,0, .36,0, .52,.39, 1.15,.62, 1.67,0)
# An overtone breaks away from the low voice on the second accent.
whine = env(t, 0,118, .33,154, .46,248, .7,183, .99,232, 1.14,275,
            1.28,236, 1.44,155, 1.68,111, 1.91,143, 2.58,68)
phase = 2*np.pi*np.cumsum(whine * (1 + .014*air(3, 45) + .015*air(25, 115)))/RATE
edge = np.tanh(1.7*np.sin(phase + .58*np.sin(phase) + .45*np.sin(phase*.514)))
edge *= env(t, 0,0, .35,0, .46,.47, .77,.27, 1.13,.53, 1.48,.29, 1.77,.15, 2.47,0)
cry = (.83*np.tanh(cry*.95) + edge) * swell + .61*hiss
rumble = np.sin(2*np.pi*np.cumsum(.55*f0 + 1.6*air(3, 12))/RATE) * .63 * swell
strike = np.maximum(0, t-.365)
impact = (1.3*np.sin(2*np.pi*strike*41 + 14*(1-np.exp(-strike*38))) + .38*air(41, 97))
impact *= np.exp(-5.3*strike)*np.minimum(1, strike*180)
dry = band(cry + rumble + impact, 31, 10400)
wet = hall(dry, 202, 3.05, .047, 75, 4900)
for delay, vol in [(.149, .19), (.356, .13), (.615, .083)]:
    shift = int(RATE*delay)
    wet[shift:] += dry[:-shift]*vol
roar = (dry + .57*wet)*env(t, 0,0, .01,1, 3.72,1, 4.59,0)
export("entity/crown_mother/awakening", master(roar[:, None], .177))
