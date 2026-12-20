"""Shared offline mix tools for the Black Crown. Time in seconds, sample peak 1."""
from pathlib import Path

import numpy as np
from scipy import signal, ndimage
import soundfile as sf

RATE = 44100
OUT = Path(__file__).resolve().parents[2] / "src/main/resources/assets/drakebond/sounds"


def seconds(duration):
    return np.arange(round(duration * RATE)) / RATE


def env(t, *points):
    return np.interp(t, points[::2], points[1::2])


def band(x, lo=0, hi=0, order=2):
    if lo and hi:
        freq, kind = (lo, hi), "bandpass"
    elif lo:
        freq, kind = lo, "highpass"
    else:
        freq, kind = hi, "lowpass"
    sos = signal.butter(order, freq, kind, fs=RATE, output="sos")
    return signal.sosfilt(sos, x, axis=0).astype(np.float32)


def rms(x):
    return np.sqrt(np.mean(x*x) + 1e-14)


def hall(x, seed, decay, predelay, low, high, loop=False):
    """Independent early reflections per side. Fold decay through the downbeat."""
    rng = np.random.default_rng(seed)
    t = seconds(decay * 1.24)
    ir = rng.normal(size=len(t)) * np.minimum(1, t/.063) * np.exp(-6.91*t/decay)
    for lag in (.006, .019, .042, .056, .088, .115):
        ir[int((lag+rng.uniform(-.003, .003))*RATE)] += rng.uniform(-17, 17)
    ir = np.pad(ir/np.linalg.norm(ir), (round(RATE*predelay), 0)).astype(np.float32)
    y = signal.oaconvolve(band(x, low, high), ir)
    if loop:
        y[:len(ir)-1] += y[len(x):]
    return y[:len(x)]


def master(x, target, loop=False):
    """Linked stereo bus, slow level control, 7 ms peak control and soft clipping."""
    mode = "wrap" if loop else "nearest"
    x = x * (target / rms(x))
    power = np.mean(x*x, axis=1)
    local = np.sqrt(ndimage.uniform_filter1d(power, int(RATE*.35), mode=mode).clip(1e-8))
    gain = (target / np.maximum(target, local)) ** .52
    x *= ndimage.uniform_filter1d(gain, int(RATE*.11), mode=mode)[:, None]
    x *= target / rms(x)
    peak = ndimage.maximum_filter1d(np.max(abs(x), axis=1), int(RATE*.018), mode=mode)
    gain = np.minimum(1, .97/np.maximum(.001, peak))
    x *= ndimage.uniform_filter1d(gain, int(RATE*.014), mode=mode)[:, None]
    return .89*np.tanh(1.23*x)


def export(path, x):
    dest = OUT / (path+".ogg")
    dest.parent.mkdir(parents=True, exist_ok=True)
    with sf.SoundFile(dest, "w", RATE, x.shape[1], subtype="VORBIS", compression_level=.33) as stream:
        for start in range(0, len(x), 16384):
            stream.write(x[start:start+16384])
    audio, rate = sf.read(dest, dtype="float32", always_2d=True)
    assert rate == RATE and audio.shape == x.shape and np.max(abs(audio)) < .99
    print(dest.stem, f"{len(audio)/RATE:.2f} s   RMS {20*np.log10(rms(audio)):.1f} dBFS   "
          f"peak {20*np.log10(np.max(abs(audio))):.2f} dBFS   {dest.stat().st_size} bytes")
