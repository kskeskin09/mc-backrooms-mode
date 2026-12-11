"""Synthesises the flickering-tube sounds, one per state change so sound and light stay in sync:
light_flicker_on_N.ogg (tube strikes: tick + short rough 100 Hz buzz) and
light_flicker_off_N.ogg (tube cuts out: dry tick).
Run: python3 tools/make_flicker.py   (needs numpy and ffmpeg with libvorbis)
"""
import os, subprocess, wave
import numpy as np

SR = 44100
here = os.path.dirname(os.path.abspath(__file__))
out_dir = os.path.join(here, "..", "src/main/resources/assets/backrooms/sounds")


def strike(seed):
    """Tube turning ON: sharp tick + short rough buzz (~70-120 ms)."""
    rng = np.random.default_rng(seed)
    length = int(SR * rng.uniform(0.07, 0.12))
    t = np.arange(length) / SR
    buzz = sum((0.9 / k) * np.sin(2 * np.pi * 100 * k * t + rng.uniform(0, 6)) for k in range(1, 14))
    buzz = np.tanh(buzz * 2.2) * 0.5
    crackle = (rng.random(length) < 0.006) * rng.uniform(-1, 1, length)
    env = np.minimum(1, t / 0.003) * np.exp(-t / 0.06)
    sig = (buzz + 0.5 * crackle) * env
    tick = int(SR * 0.004)
    sig[:tick] += rng.uniform(-1, 1, tick) * np.exp(-np.arange(tick) / (SR * 0.0012))
    sig /= np.abs(sig).max()
    return (sig * 0.8 * 32767).astype(np.int16)


def cut(seed):
    """Tube turning OFF: a dry little tick with a tiny tail."""
    rng = np.random.default_rng(seed)
    length = int(SR * 0.03)
    t = np.arange(length) / SR
    sig = rng.uniform(-1, 1, length) * np.exp(-t / 0.0015)
    sig += 0.25 * np.sin(2 * np.pi * 100 * t) * np.exp(-t / 0.008)
    sig /= np.abs(sig).max()
    return (sig * 0.55 * 32767).astype(np.int16)


def write(name, pcm):
    wav = os.path.join(here, name + ".wav")
    with wave.open(wav, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    out = os.path.join(out_dir, name + ".ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "5", out], check=True)
    os.remove(wav)
    print("wrote", out)


os.makedirs(out_dir, exist_ok=True)
for i in (1, 2, 3):
    write(f"light_flicker_on_{i}", strike(200 + i))
for i in (1, 2):
    write(f"light_flicker_off_{i}", cut(300 + i))
