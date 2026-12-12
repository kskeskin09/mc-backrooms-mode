"""Synthesises the Level 1 sounds (run: python3 tools/make_level1_sounds.py; needs numpy and ffmpeg with libvorbis).
sensor_light_on_N.ogg  - motion sensor light switching on: heavy, loud contactor "klonk" + the tubes striking briefly
sensor_light_off_N.ogg - switching off: the same heavy "klonk", a bit lower and drier
water_drip_N.ogg       - one water drop falling into a puddle somewhere in the garage, with a short concrete echo
"""
import os, subprocess, wave
import numpy as np

SR = 44100
here = os.path.dirname(os.path.abspath(__file__))
out_dir = os.path.join(here, "..", "src/main/resources/assets/backrooms/sounds")


def t_axis(sec):
    return np.arange(int(SR * sec)) / SR


def lowpass(sig, cutoff):
    spec = np.fft.rfft(sig)
    f = np.fft.rfftfreq(len(sig), 1 / SR)
    spec *= 1 / (1 + (f / cutoff) ** 4)
    return np.fft.irfft(spec, len(sig))


def click(rng, freq, length=0.03, sharp=0.0008):
    t = t_axis(length)
    s = rng.uniform(-1, 1, len(t)) * np.exp(-t / sharp)
    s += 0.6 * np.sin(2 * np.pi * freq * t) * np.exp(-t / 0.006)
    return s


def place(buf, sig, at):
    i = int(at * SR)
    buf[i:i + len(sig)] += sig[:len(buf) - i]


def room(sig, rng, rt=1.2, wet=0.3, length=1.4):
    """Short concrete-garage echo."""
    ir_t = t_axis(length)
    ir = rng.normal(0, 1, len(ir_t)) * np.exp(-ir_t * 6.9 / rt)
    ir[:int(SR * 0.012)] = 0
    w = np.convolve(sig, ir)[:len(sig) + len(ir_t) // 2]
    out = np.zeros(len(w))
    out[:len(sig)] += sig
    return out / np.abs(out).max() + wet * w / np.abs(w).max()


def clunk(rng, low, body, ring, decay=0.09):
    """Heavy relay / contactor slamming shut: deep thump, full body, short metal ring."""
    t = t_axis(0.35)
    thump = np.sin(2 * np.pi * low * t * (1 - 0.25 * t / 0.35)) * np.exp(-t / decay)
    b = sum(a * np.sin(2 * np.pi * f * t + rng.uniform(0, 6)) * np.exp(-t / (decay * d))
            for f, a, d in ((body, 0.7, 0.8), (body * 1.53, 0.45, 0.6), (body * 2.31, 0.25, 0.45)))
    metal = sum(np.sin(2 * np.pi * f * t) for f in (ring, ring * 1.41)) * np.exp(-t / 0.03) * 0.18
    hit = np.zeros(len(t))
    n = int(SR * 0.004)
    hit[:n] = rng.uniform(-1, 1, n) * np.exp(-np.arange(n) / (SR * 0.0012))
    sig = 1.0 * thump + b + metal + 0.8 * hit
    return np.tanh(sig * 1.4)


def sensor_on(seed):
    """Light switching ON: a heavy, loud "KLONK" of the contactor and the tubes striking for a moment."""
    rng = np.random.default_rng(seed)
    buf = np.zeros(int(SR * 0.7))
    place(buf, clunk(rng, 95, 420, 1900), 0.0)
    tb = t_axis(0.12)
    buzz = sum((0.8 / k) * np.sin(2 * np.pi * 100 * k * tb + rng.uniform(0, 6)) for k in range(1, 8))
    buzz = np.tanh(buzz * 1.3) * np.minimum(1, tb / 0.008) * np.exp(-tb / 0.04)
    place(buf, buzz * 0.25, 0.06)
    return room(buf, rng)


def sensor_off(seed):
    """Light switching OFF: the same kind of heavy "klonk", a little lower and drier."""
    rng = np.random.default_rng(seed)
    buf = np.zeros(int(SR * 0.5))
    place(buf, clunk(rng, 80, 340, 1500, 0.075), 0.0)
    return room(buf, rng, wet=0.25)


def drip(seed):
    """A single water drop hitting a puddle: tiny impact tick, then the rising "plip" of the air bubble."""
    rng = np.random.default_rng(seed)
    dry = np.zeros(int(SR * 0.25))
    n = int(SR * 0.0015)
    dry[:n] += rng.uniform(-1, 1, n) * np.exp(-np.arange(n) / (SR * 0.0004)) * 0.4
    t = t_axis(0.045)
    f0 = rng.uniform(1300, 1900)
    f = f0 * np.exp(t / 0.03)  # bubble resonance rising quickly
    plip = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-t / rng.uniform(0.009, 0.014)) * np.minimum(1, t / 0.0015)
    place(dry, plip, 0.002)
    sig = room(dry, rng, rt=1.0, wet=0.22, length=1.1)
    return lowpass(sig, 5000)  # a bit dull: far away


def write(name, sig, level):
    sig = sig / np.abs(sig).max() * level
    pcm = (sig * 32767).astype(np.int16)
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
for i in (1, 2):
    write(f"sensor_light_on_{i}", sensor_on(500 + i), 0.8)
    write(f"sensor_light_off_{i}", sensor_off(600 + i), 0.8)
for i in (1, 2, 3, 4):
    write(f"water_drip_{i}", drip(700 + i), 0.7)
