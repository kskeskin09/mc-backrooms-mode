"""Synthesises the flickering-tube buzz-click (3 variants) -> light_flicker_N.ogg.

Each variant is a short stutter of 3-6 bursts: a sharp relay "tick" when the tube strikes,
a rough 100 Hz buzz with harsh upper harmonics while it arcs, and some crackle.
Run: python3 tools/make_flicker.py   (needs numpy and ffmpeg with libvorbis)
"""
import os, subprocess, wave
import numpy as np

SR = 44100
here = os.path.dirname(os.path.abspath(__file__))
out_dir = os.path.join(here, "..", "src/main/resources/assets/backrooms/sounds")


def variant(seed):
    rng = np.random.default_rng(seed)
    total = int(SR * 0.75)
    sig = np.zeros(total)
    pos = int(SR * 0.01)
    for _ in range(rng.integers(3, 7)):
        length = int(SR * rng.uniform(0.03, 0.12))
        if pos + length >= total:
            break
        t = np.arange(length) / SR
        # rough buzz: 100 Hz with odd/even harmonics, slightly clipped
        buzz = sum((0.9 / k) * np.sin(2 * np.pi * 100 * k * t + rng.uniform(0, 6)) for k in range(1, 14))
        buzz = np.tanh(buzz * 2.2) * 0.5
        # crackle: sparse sharp impulses
        crackle = (rng.random(length) < 0.004) * rng.uniform(-1, 1, length)
        env = np.minimum(1, t / 0.004) * np.exp(-t / 0.25)
        burst = (buzz + 0.6 * crackle) * env * rng.uniform(0.6, 1.0)
        # strike tick
        tick_len = int(SR * 0.004)
        burst[:tick_len] += rng.uniform(-1, 1, tick_len) * np.exp(-np.arange(tick_len) / (SR * 0.0012))
        sig[pos:pos + length] += burst
        # release tick when it cuts out
        end = pos + length
        if end + tick_len < total:
            sig[end:end + tick_len] += 0.5 * rng.uniform(-1, 1, tick_len) * np.exp(-np.arange(tick_len) / (SR * 0.001))
        pos = end + int(SR * rng.uniform(0.02, 0.09))
    sig /= max(1e-6, np.abs(sig).max())
    return (sig * 0.8 * 32767).astype(np.int16)


os.makedirs(out_dir, exist_ok=True)
for i in (1, 2, 3):
    wav = os.path.join(here, f"flicker_{i}.wav")
    with wave.open(wav, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(variant(100 + i).tobytes())
    out = os.path.join(out_dir, f"light_flicker_{i}.ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "5", out], check=True)
    os.remove(wav)
    print("wrote", out)
