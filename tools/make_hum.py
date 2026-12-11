"""Synthesises the fluorescent light hum (seamless 12 s loop) -> fluorescent_hum.ogg.

Fluorescent tubes on magnetic ballasts hum at twice the mains frequency (100/120 Hz)
with strong odd/even harmonics, plus a thin high "buzz" and a bit of electrical hiss.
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
base = 120.0
for k, a in [(1, 1.0), (2, 0.55), (3, 0.42), (4, 0.18), (5, 0.16), (6, 0.07), (7, 0.06), (9, 0.03)]:
    sig += tone(base * k, a, rng.uniform(0, 2 * np.pi))

# slow, irregular "breathing" of the ballast
lfo = 1 + 0.06 * np.sin(2 * np.pi * (1 / LEN) * 2 * t) + 0.03 * np.sin(2 * np.pi * (1 / LEN) * 7 * t + 1.3)
sig *= lfo

# high buzz: harmonics in the 2-4 kHz range, amplitude flutters
buzz = sum(tone(base * k, 0.012 / (1 + (k - 20) * 0.1)) for k in range(18, 34, 2))
flutter = 1 + 0.5 * np.sin(2 * np.pi * (1 / LEN) * 19 * t)
sig += buzz * flutter

# hiss: filtered noise, made loop-able by circular processing in the frequency domain
noise = rng.normal(0, 1, n)
spec = np.fft.rfft(noise)
freqs = np.fft.rfftfreq(n, 1 / SR)
spec *= np.where((freqs > 1500) & (freqs < 9000), 1.0, 0.0)
hiss = np.fft.irfft(spec, n)
hiss /= np.abs(hiss).max()
sig += 0.02 * hiss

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
