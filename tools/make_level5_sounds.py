"""Synthesises the Level 5 sounds -> src/main/resources/assets/backrooms/sounds/*.ogg
  ghost_train.ogg        - a train rushing down the tunnel straight at you: rumble, wheels clacking over the rail
                           joints faster and faster, screeching wheels, a two-tone horn and the air pushed ahead of it,
                           rising for 8 s to full blast (the game cuts it off right there, Kerem)
  distant_train_N.ogg    - a train passing somewhere far off in the tunnels: muffled rumble and rail noise that swells
                           and dies away, long tunnel echo
  rail_ambience.ogg      - a seamless loop (Kerem): constant faint rail creaking and train clatter somewhere deep in the
                           tunnels, no direction
Run: python3 tools/make_level5_sounds.py   (needs numpy and ffmpeg with libvorbis)
"""
import os, subprocess, wave
import numpy as np

SR = 44100
here = os.path.dirname(os.path.abspath(__file__))
out_dir = os.path.join(here, "..", "src/main/resources/assets/backrooms/sounds")


def t_axis(sec):
    return np.arange(int(SR * sec)) / SR


def band(sig, lo, hi, order=4):
    spec = np.fft.rfft(sig)
    f = np.fft.rfftfreq(len(sig), 1 / SR)
    g = 1 / (1 + (lo / np.maximum(f, 1e-3)) ** order) / (1 + (f / hi) ** order)
    return np.fft.irfft(spec * g, len(sig))


def reverb(sig, rng, rt=1.6, wet=0.4, length=2.5, tone=3000, pre=0.02):
    ir_t = t_axis(length)
    ir = rng.normal(0, 1, len(ir_t)) * np.exp(-ir_t * 6.9 / rt)
    ir = band(ir, 80, tone)
    ir[: int(pre * SR)] = 0
    ir /= np.sqrt(np.sum(ir ** 2))
    n = len(sig) + len(ir)
    wetsig = np.fft.irfft(np.fft.rfft(sig, n) * np.fft.rfft(ir, n), n)
    out = np.zeros(n)
    out[: len(sig)] += sig
    return out * (1 - wet) + wetsig * wet * 2.0


def clacks(dur, rate, rng, lo=700, hi=4000):
    """Wheel sets hitting rail joints: pairs of clicks (two axles of a bogie) at a rate (pairs/s) changing over time."""
    n = int(SR * dur)
    out = np.zeros(n)
    t = 0.3
    click_t = t_axis(0.06)
    while t < dur:
        r = rate(t / dur)
        for k, gap in enumerate((0.0, 0.12 / max(1.0, r / 2))):
            st = int((t + gap) * SR)
            if st >= n:
                break
            c = rng.normal(0, 1, len(click_t)) * np.exp(-click_t * 90)
            c += 0.8 * np.sin(2 * np.pi * (1150 + 200 * rng.random()) * click_t) * np.exp(-click_t * 40)
            e = min(n, st + len(c))
            out[st:e] += c[: e - st] * (0.8 + 0.4 * rng.random())
        t += 1.0 / r * (0.85 + 0.3 * rng.random())
    return band(out, lo, hi)


def ghost_train():
    rng = np.random.default_rng(55)
    dur = 8.6
    t = t_axis(dur)
    p = np.minimum(1.0, t / 8.0)
    # rumble: deep, rough
    rumble = band(np.cumsum(rng.normal(0, 1, len(t))), 25, 180)
    rumble /= np.max(np.abs(rumble))
    rumble *= 1 + 0.3 * np.sin(2 * np.pi * (3 + 9 * p) * t)
    # clacking, faster and faster
    clack = clacks(dur, lambda u: 1.2 + 9.0 * min(1.0, u * 1.07) ** 1.6, rng)
    clack /= np.max(np.abs(clack))
    # screeching wheels in the second half
    sq_f = 2350 + 120 * np.sin(2 * np.pi * 0.7 * t) + 60 * rng.normal(0, 1, len(t)).cumsum() / np.sqrt(len(t))
    squeal = np.sin(2 * np.pi * np.cumsum(sq_f) / SR) + 0.4 * np.sin(2 * np.pi * np.cumsum(sq_f * 1.51) / SR)
    squeal *= np.clip((p - 0.45) / 0.55, 0, 1) ** 2 * (0.6 + 0.4 * np.sin(2 * np.pi * 5.3 * t))
    # the horn: two tones a minor third apart, from 5.2 s on
    horn = np.zeros_like(t)
    for f0 in (311.0, 370.0):
        for h in range(1, 7):
            horn += np.sin(2 * np.pi * f0 * h * t + rng.random() * 6) / h
    horn = np.tanh(1.8 * horn / 3)
    hstart = 5.2
    horn *= np.clip((t - hstart) / 0.25, 0, 1) * (t > hstart)
    # air pushed ahead of the train
    air = band(rng.normal(0, 1, len(t)), 200, 6000)
    air /= np.max(np.abs(air))
    air *= p ** 4
    mix = 1.0 * rumble + 0.55 * clack + 0.18 * squeal + 0.32 * horn + 0.5 * air
    # far away (muffled) -> right here (bright): open the filter as it comes
    near = band(mix, 30, 9000)
    far = band(mix, 30, 700)
    w = p ** 2
    mix = far * (1 - w) + near * w
    # loudness: from far off in the fog (-18 dB) to full blast
    gain = 10 ** ((-18 + 18 * p ** 1.3) / 20)
    mix *= gain
    out = reverb(mix, rng)
    return out[: int(SR * dur)]


def distant(seed):
    rng = np.random.default_rng(seed)
    dur = 13 + 4 * rng.random()
    t = t_axis(dur)
    peak = dur * (0.4 + 0.2 * rng.random())
    env = np.exp(-((t - peak) / (dur * 0.22)) ** 2)
    rumble = band(np.cumsum(rng.normal(0, 1, len(t))), 20, 160)
    rumble /= np.max(np.abs(rumble))
    clack = clacks(dur, lambda u: 5.0 + 2.0 * rng.random(), rng, 300, 1400)
    clack /= np.max(np.abs(clack))
    rail = band(rng.normal(0, 1, len(t)), 500, 1600)          # the rails singing faintly
    rail /= np.max(np.abs(rail))
    mix = (rumble + 0.35 * clack + 0.12 * rail) * env
    if seed % 2 == 1:   # now and then a horn far away
        horn = np.zeros_like(t)
        for f0 in (311.0, 370.0):
            for h in range(1, 5):
                horn += np.sin(2 * np.pi * f0 * h * t) / h
        hs = peak - 2.0
        horn *= ((t > hs) & (t < hs + 1.4)) * 0.2
        mix += band(horn, 100, 900)
    mix = band(mix, 20, 650)
    out = reverb(mix, rng, rt=3.5, wet=0.7, length=4.5, tone=900, pre=0.08)
    fade = int(0.8 * SR)
    out = out[: int(SR * (dur + 2.5))]
    out[-fade:] *= np.linspace(1, 0, fade)
    out[:fade // 4] *= np.linspace(0, 1, fade // 4)
    return out


def rail_ambience():
    """A 40 s seamless loop: far rumble that slowly swells and fades, irregular clatter, the rails ticking and singing."""
    rng = np.random.default_rng(77)
    loop, xf = 40.0, 4.0
    dur = loop + xf
    t = t_axis(dur)
    rumble = band(np.cumsum(rng.normal(0, 1, len(t))), 18, 140)
    rumble /= np.max(np.abs(rumble))
    swell = 0.6 + 0.25 * np.sin(2 * np.pi * t / 13.0 + 1.0) + 0.15 * np.sin(2 * np.pi * t / 7.3)
    rumble *= swell
    # clatter: runs of wheel clacks (a train somewhere) that come and go
    clack = np.zeros_like(t)
    for start, length in ((2.0, 9.0), (17.0, 7.0), (29.0, 11.0)):
        seg = clacks(length, lambda u: 3.5 + 1.5 * rng.random(), rng, 250, 1200)
        seg /= np.max(np.abs(seg)) + 1e-9
        seg *= np.sin(np.pi * np.linspace(0, 1, len(seg))) ** 2
        a = int(start * SR)
        e = min(len(t), a + len(seg))
        clack[a:e] += seg[: e - a]
    # metal ticking and a faint rail hum
    tick = np.zeros_like(t)
    tt = t_axis(0.03)
    for _ in range(60):
        a = int(rng.random() * (len(t) - len(tt)))
        tick[a:a + len(tt)] += rng.normal(0, 1, len(tt)) * np.exp(-tt * 150) * (0.3 + 0.7 * rng.random())
    tick = band(tick, 1500, 5000)
    tick /= np.max(np.abs(tick)) + 1e-9
    sing = band(rng.normal(0, 1, len(t)), 700, 1300)
    sing /= np.max(np.abs(sing))
    sing *= 0.5 + 0.5 * np.sin(2 * np.pi * t / 11.0) ** 2
    mix = rumble + 0.45 * clack + 0.12 * tick + 0.06 * sing
    mix = band(mix, 18, 2500)
    out = reverb(mix, rng, rt=3.0, wet=0.6, length=4.0, tone=1200, pre=0.06)[: len(t)]
    # seamless: crossfade the extra tail into the head
    n, x = int(loop * SR), int(xf * SR)
    w = np.linspace(0, 1, x)
    res = out[:n].copy()
    res[:x] = out[:x] * w + out[n:n + x] * (1 - w)
    return res


def save(name, sig, peak=0.9):
    sig = sig / (np.max(np.abs(sig)) + 1e-9) * peak
    wav = os.path.join("/tmp", name + ".wav")
    with wave.open(wav, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((sig * 32767).astype(np.int16).tobytes())
    out = os.path.join(out_dir, name + ".ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4", out], check=True)
    print(out, round(len(sig) / SR, 1), "s")


if __name__ == "__main__":
    save("ghost_train", ghost_train(), 0.95)
    for i, seed in enumerate((11, 22, 33), 1):
        save("distant_train_%d" % i, distant(seed), 0.8)
    save("rail_ambience", rail_ambience(), 0.8)
