"""Synthesises the fluorescent light hum (seamless 12 s loop) -> fluorescent_hum.ogg.

Fluorescent tubes on magnetic ballasts hum at twice the mains frequency (100 Hz on 50 Hz mains)
with strong low harmonics, a little 50 Hz rumble, a thin quiet buzz, a bit of hiss and two short stutters.
Every component uses a whole number of cycles over the loop so it repeats without a click.
Run: python3 tools/make_hum.py   (needs numpy and ffmpeg with libvorbis)
"""
import os, subprocess, wave
import numpy as np

SR = 44100
LEN = 12.0
n = int(SR * LEN)
t = np.arange(n) / SR
rng = np.random.default_rng(7)


def tone(freq, amp, phase=0.0):
    f = round(freq * LEN) / LEN  # snap to an integer number of cycles in the loop
    return amp * np.sin(2 * np.pi * f * t + phase)


sig = np.zeros(n)
# 50 Hz mains (Europe/Turkey) -> the ballast hums at 100 Hz; strong low harmonics give the deep, "full" tone
base = 100.0
sig += tone(50.0, 0.35, 0.4)  # sub rumble from the transformer core
for k, a in [(1, 1.0), (2, 0.75), (3, 0.38), (4, 0.22), (5, 0.12), (6, 0.08), (8, 0.04), (10, 0.02)]:
    sig += tone(base * k, a, rng.uniform(0, 2 * np.pi))

# slow, irregular "breathing" of the ballast
lfo = 1 + 0.07 * np.sin(2 * np.pi * (1 / LEN) * 2 * t) + 0.03 * np.sin(2 * np.pi * (1 / LEN) * 7 * t + 1.3)
sig *= lfo

# thin electrical buzz on top, much quieter than the body of the hum
buzz = sum(tone(base * k, 0.006 / (1 + (k - 20) * 0.1)) for k in range(18, 30, 2))
flutter = 1 + 0.5 * np.sin(2 * np.pi * (1 / LEN) * 19 * t)
sig += buzz * flutter

# hiss: band-limited noise, loop-able because it is built in the frequency domain
noise = rng.normal(0, 1, n)
spec = np.fft.rfft(noise)
freqs = np.fft.rfftfreq(n, 1 / SR)
spec *= np.where((freqs > 800) & (freqs < 5000), 1.0, 0.0)
hiss = np.fft.irfft(spec, n)
hiss /= np.abs(hiss).max()
sig += 0.008 * hiss

# a tired tube: two short stutters per loop (the hum chokes for a moment)
for start, length in ((3.7, 0.09), (8.15, 0.16)):
    i0, i1 = int(start * SR), int((start + length) * SR)
    env = np.ones(i1 - i0)
    env[: (i1 - i0)] = 0.35 + 0.25 * np.abs(np.sin(np.linspace(0, 9 * np.pi, i1 - i0)))
    sig[i0:i1] *= env

# warm it up: gentle low-pass (circular, so the loop stays seamless)
spec = np.fft.rfft(sig)
spec *= 1 / np.sqrt(1 + (freqs / 1800.0) ** 4)
sig = np.fft.irfft(spec, n)

sig = sig / np.abs(sig).max() * 0.7
pcm = (sig * 32767).astype(np.int16)

here = os.path.dirname(os.path.abspath(__file__))
wav = os.path.join(here, "hum.wav")
with wave.open(wav, "wb") as w:
    w.setnchannels(1)
    w.setsampwidth(2)
    w.setframerate(SR)
    w.writeframes(pcm.tobytes())

out_dir = os.path.join(here, "..", "src/main/resources/assets/backrooms/sounds")
os.makedirs(out_dir, exist_ok=True)
out = os.path.join(out_dir, "fluorescent_hum.ogg")
subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4", out], check=True)
os.remove(wav)
print("wrote", os.path.abspath(out))
