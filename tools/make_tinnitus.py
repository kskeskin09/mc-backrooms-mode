"""Synthesises tinnitus.ogg: a thin, high ringing in the ears (two close tones beating slowly, a faint hiss),
a seamless 12 s loop. Played louder the lower the player's sanity (SanityEffects).
Run: python3 tools/make_tinnitus.py   (needs numpy and ffmpeg with libvorbis)
"""
import os, subprocess, wave
import numpy as np

SR = 44100
DUR = 12.0
here = os.path.dirname(os.path.abspath(__file__))
out = os.path.join(here, "..", "src/main/resources/assets/backrooms/sounds/tinnitus.ogg")

n = int(SR * DUR)
t = np.arange(n) / SR
# whole numbers of cycles over the loop so it joins without a click
f1, f2 = 6000.0, 6000.0 + 1 / DUR * 3       # beat 3 times per loop
wob = 1 + 0.004 * np.sin(2 * np.pi * t / DUR * 2)
sig = 0.6 * np.sin(2 * np.pi * f1 * t) + 0.4 * np.sin(2 * np.pi * f2 * t * wob ** 0)
sig += 0.15 * np.sin(2 * np.pi * 8000.0 * t)
sig *= 0.8 + 0.2 * np.sin(2 * np.pi * t / DUR * 2)  # slow swell
rng = np.random.default_rng(5)
hiss = rng.normal(0, 1, n)
spec = np.fft.rfft(hiss)
f = np.fft.rfftfreq(n, 1 / SR)
spec *= np.exp(-((f - 6000) / 900) ** 2)
hiss = np.fft.irfft(spec, n)
sig += 0.08 * hiss / np.max(np.abs(hiss))
sig = sig / np.max(np.abs(sig)) * 0.5
wav = "/tmp/tinnitus.wav"
with wave.open(wav, "wb") as w:
    w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
    w.writeframes((sig * 32767).astype(np.int16).tobytes())
subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4", out], check=True)
print(out)
