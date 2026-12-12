"""Synthesises the Level 2 air-raid siren (seamless 24 s loop) -> siren.ogg.

Two rotors (a minor third apart, like the classic two-tone city sirens) wail up over ~4 s, hold, then slide down
over ~6 s, twice per loop. The frequency curve of each tone is scaled very slightly so every harmonic completes a
whole number of cycles in the loop: it repeats without a click. A little circular "echo off the buildings" and a
gentle low-pass make it sound far away and outdoors.
Run: python3 tools/make_siren.py   (needs numpy and ffmpeg with libvorbis)
"""
import os, subprocess, wave
import numpy as np

SR = 44100
LEN = 24.0
CYCLE = 12.0
n = int(SR * LEN)
t = np.arange(n) / SR

# frequency curve of one wail (Hz): low -> rise -> hold -> fall back down
lo, hi = 170.0, 520.0
c = t % CYCLE
rise = 1 - np.exp(-c / 1.1)
rise /= 1 - np.exp(-4.0 / 1.1)
fall = np.exp(-(c - 6.0) / 2.2)
curve = np.where(c < 4.0, rise, np.where(c < 6.0, 1.0, (fall - np.exp(-6.0 / 2.2)) / (1 - np.exp(-6.0 / 2.2))))
curve = np.clip(curve, 0, 1)
freq = lo + (hi - lo) * curve


def voice(f, harmonics):
    cycles = np.sum(f) / SR
    f = f * (round(cycles) / cycles)  # whole number of cycles in the loop
    phase = 2 * np.pi * np.cumsum(f) / SR
    return sum(a * np.sin(k * phase) for k, a in harmonics)


harm = [(1, 1.0), (2, 0.45), (3, 0.3), (4, 0.16), (5, 0.1), (6, 0.05), (7, 0.03)]
sig = voice(freq, harm) + 0.75 * voice(freq * 1.19, harm)
# the rotor chops the air: a slight rough flutter, louder when it spins fast
flutter = 1 + 0.06 * curve * np.sin(2 * np.pi * 31 * t)
sig *= flutter * (0.55 + 0.45 * curve)

# echoes off the blocks of flats (circular so the loop stays seamless)
for delay, gain in [(0.23, 0.35), (0.61, 0.22), (1.13, 0.14)]:
    sig = sig + gain * np.roll(sig, int(delay * SR))

freqs = np.fft.rfftfreq(n, 1 / SR)
spec = np.fft.rfft(sig)
spec *= 1 / np.sqrt(1 + (freqs / 2200.0) ** 4)
sig = np.fft.irfft(spec, n)

sig = sig / np.abs(sig).max() * 0.85
pcm = (sig * 32767).astype(np.int16)

here = os.path.dirname(os.path.abspath(__file__))
wav = os.path.join(here, "siren.wav")
with wave.open(wav, "wb") as w:
    w.setnchannels(1)
    w.setsampwidth(2)
    w.setframerate(SR)
    w.writeframes(pcm.tobytes())
out = os.path.join(here, "..", "src/main/resources/assets/backrooms/sounds", "siren.ogg")
subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4", out], check=True)
os.remove(wav)
print("wrote", os.path.abspath(out))
