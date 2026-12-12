"""Synthesises the Level 1 sounds (run: python3 tools/make_level1_sounds.py; needs numpy and ffmpeg with libvorbis).
sensor_light_on_N.ogg  - motion sensor light switching on: relay click, then a slightly high "tink" of the tube
                         starting and a very short, quiet strike buzz (no hum afterwards)
sensor_light_off_N.ogg - switching off: a softer, lower relay click
water_drip_N.ogg       - one drop of water far away in a concrete garage: tiny "plink" drowned in a long, muffled echo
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


def sensor_on(seed):
    rng = np.random.default_rng(seed)
    buf = np.zeros(int(SR * 0.6))
    place(buf, click(rng, 1400) * 0.9, 0.0)                  # relay
    t = t_axis(0.35)
    f0 = rng.uniform(2500, 2800)
    tink = (np.sin(2 * np.pi * f0 * t) + 0.35 * np.sin(2 * np.pi * f0 * 2.01 * t)) * np.exp(-t / 0.07)
    place(buf, tink * 0.45, 0.05 + rng.uniform(0, 0.02))      # starter ping
    tb = t_axis(0.16)
    buzz = sum((0.8 / k) * np.sin(2 * np.pi * 100 * k * tb + rng.uniform(0, 6)) for k in range(1, 10))
    buzz = np.tanh(buzz * 1.5) * np.minimum(1, tb / 0.01) * np.exp(-tb / 0.05)
    place(buf, buzz * 0.18, 0.08)                             # tube strikes, then silent
    place(buf, click(rng, 2200, 0.02) * 0.35, 0.09)           # tube "tick"
    return buf


def sensor_off(seed):
    rng = np.random.default_rng(seed)
    buf = np.zeros(int(SR * 0.25))
    place(buf, click(rng, 650, 0.05, 0.0012) * 0.8, 0.0)
    t = t_axis(0.12)
    place(buf, np.sin(2 * np.pi * 1900 * t) * np.exp(-t / 0.025) * 0.15, 0.004)
    return buf


def drip(seed):
    rng = np.random.default_rng(seed)
    dry = np.zeros(int(SR * 2.4))
    t = t_axis(0.06)
    f0 = rng.uniform(900, 1400)
    sweep = f0 * (1 + 1.2 * t / 0.06)                          # bubble resonance rising
    plink = np.sin(2 * np.pi * np.cumsum(sweep) / SR) * np.exp(-t / 0.018)
    plink[:40] += rng.uniform(-1, 1, 40) * 0.5                 # impact
    place(dry, plink, 0.0)
    # concrete garage: long, dense echo (exponentially decaying noise), drop sounds far away (mostly echo)
    ir_t = t_axis(2.2)
    ir = rng.normal(0, 1, len(ir_t)) * np.exp(-ir_t * 6.9 / 1.9)
    ir[:int(SR * 0.03)] *= np.linspace(0, 1, int(SR * 0.03))
    wet = np.convolve(dry, ir)[:len(dry)]
    wet /= np.abs(wet).max()
    sig = 0.25 * dry / np.abs(dry).max() + wet
    sig = lowpass(sig, 1500)                                   # muffled by distance
    return sig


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
    write(f"sensor_light_off_{i}", sensor_off(600 + i), 0.6)
for i in (1, 2, 3, 4):
    write(f"water_drip_{i}", drip(700 + i), 0.7)
