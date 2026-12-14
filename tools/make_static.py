"""Synthesises static.ogg: a soft electric hiss/crackle ("cızz") on a seamless 8 s loop. Played louder the lower the
player's sanity is below half (SanityEffects).
Run: python3 tools/make_static.py   (needs numpy and ffmpeg with libvorbis)
"""
import os, subprocess, wave
import numpy as np

SR = 44100
DUR = 8.0
out = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources/assets/backrooms/sounds/static.ogg")
rng = np.random.default_rng(11)
n = int(SR * DUR)
t = np.arange(n) / SR


def band(x, lo, hi):
    spec = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / SR)
    g = 1 / (1 + (lo / np.maximum(f, 1)) ** 4) / (1 + (f / hi) ** 4)
    return np.fft.irfft(spec * g, len(x))   # FFT filtering: the loop stays seamless


hiss = band(rng.normal(0, 1, n), 1500, 9000)
hiss /= np.max(np.abs(hiss))
# slow uneven swell, like a bad signal (whole cycles over the loop)
swell = 0.7 + 0.2 * np.sin(2 * np.pi * t / DUR * 3) + 0.1 * np.sin(2 * np.pi * t / DUR * 7 + 1)
# crackles: short clicks, denser in bursts
crack = np.zeros(n)
for _ in range(900):
    i = rng.integers(0, n - 200)
    crack[i:i + 60] += rng.normal(0, 1, 60) * np.exp(-np.arange(60) / 8) * rng.uniform(0.3, 1.0)
crack = band(crack, 800, 12000)
crack /= np.max(np.abs(crack)) + 1e-9
sig = hiss * swell * 0.5 + crack * 0.45
sig = sig / np.max(np.abs(sig)) * 0.5
wav = "/tmp/static.wav"
with wave.open(wav, "wb") as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
    w.writeframes((sig * 32767).astype(np.int16).tobytes())
subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4", out], check=True)
print(out)
