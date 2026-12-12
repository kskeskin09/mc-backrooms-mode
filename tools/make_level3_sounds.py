"""Synthesises the Level 3 sounds -> src/main/resources/assets/backrooms/sounds/*.ogg
  weeper_cry_N.ogg   - the Weeping weeping: a broken, sobbing, moaning voice (4-5 s), tunnel echo
  weeper_scream.ogg  - the same voice screaming/wailing when it catches someone (3 s, much louder and harsher)
  weeper_step_N.ogg  - its steps: dry twigs cracking, faint and wrong
  power_cut.ogg      - the "pat" of the power cutting out: heavy contactor clunk, a zap, the tubes dying
  power_on.ogg       - the power coming back: thunk, the ballasts buzzing up
Run: python3 tools/make_level3_sounds.py   (needs numpy and ffmpeg with libvorbis)
"""
import os, subprocess, wave
import numpy as np

SR = 44100
here = os.path.dirname(os.path.abspath(__file__))
out_dir = os.path.join(here, "..", "src/main/resources/assets/backrooms/sounds")


def t_axis(sec):
    return np.arange(int(SR * sec)) / SR


def biquad_bp(x, f0, q):
    w0 = 2 * np.pi * f0 / SR
    alpha = np.sin(w0) / (2 * q)
    b0, b1, b2 = alpha, 0.0, -alpha
    a0, a1, a2 = 1 + alpha, -2 * np.cos(w0), 1 - alpha
    b0, b1, b2, a1, a2 = b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0
    y = np.zeros_like(x)
    x1 = x2 = y1 = y2 = 0.0
    for n in range(len(x)):
        xn = x[n]
        yn = b0 * xn + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        y[n] = yn
        x2, x1, y2, y1 = x1, xn, y1, yn
    return y


def lowpass(sig, cutoff, order=4):
    spec = np.fft.rfft(sig)
    f = np.fft.rfftfreq(len(sig), 1 / SR)
    spec *= 1 / (1 + (f / cutoff) ** order)
    return np.fft.irfft(spec, len(sig))


def highpass(sig, cutoff, order=4):
    spec = np.fft.rfft(sig)
    f = np.fft.rfftfreq(len(sig), 1 / SR)
    spec *= 1 / (1 + (cutoff / np.maximum(f, 1e-3)) ** order)
    return np.fft.irfft(spec, len(sig))


def reverb(sig, rng, rt=1.8, wet=0.35, length=2.2, tone=3000):
    """Long concrete tunnel echo."""
    ir_t = t_axis(length)
    ir = rng.normal(0, 1, len(ir_t)) * np.exp(-ir_t * 6.9 / rt)
    ir = lowpass(ir, tone)
    ir[: int(0.012 * SR)] = 0
    ir /= np.sqrt(np.sum(ir ** 2))
    n = len(sig) + len(ir)
    wetsig = np.fft.irfft(np.fft.rfft(sig, n) * np.fft.rfft(ir, n), n)
    out = np.zeros(n)
    out[: len(sig)] += sig
    return out * (1 - wet) + wetsig * wet * 1.6


def voice(f0, amp, rng, formants, breath=0.25, rough=0.0):
    """Glottal pulse train at f0 (array) through vowel formants, with breath noise."""
    phase = 2 * np.pi * np.cumsum(f0) / SR
    src = np.zeros_like(f0)
    for k in range(1, 30):
        mask = (k * f0) < SR / 2 - 500
        src += mask * np.sin(k * phase) / k ** 1.1
    if rough > 0:
        src *= 1 + rough * rng.normal(0, 1, len(src))  # harsh, torn voice
    src += breath * rng.normal(0, 1, len(src))
    out = np.zeros_like(src)
    for f, q, g in formants:
        out += g * biquad_bp(src, f, q)
    return out * amp


def envelope(n, pts):
    xs = [p[0] for p in pts]
    ys = [p[1] for p in pts]
    return np.interp(np.arange(n) / SR, xs, ys)


def normalise(sig, peak):
    return sig / (np.max(np.abs(sig)) + 1e-9) * peak


def save(name, sig, peak=0.85):
    sig = normalise(sig, peak)
    wav = os.path.join("/tmp", name + ".wav")
    with wave.open(wav, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((np.clip(sig, -1, 1) * 32767).astype(np.int16).tobytes())
    out = os.path.join(out_dir, name + ".ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "5", out], check=True)
    os.remove(wav)


# vowels: "oo" and "uh/aa" (formant freq, Q, gain)
OO = [(380, 6, 1.0), (800, 7, 0.5), (2500, 10, 0.12)]
AH = [(720, 5, 1.0), (1150, 6, 0.6), (2600, 10, 0.18)]


def sob_cry(seed, length=4.6):
    rng = np.random.default_rng(seed)
    t = t_axis(length)
    n = len(t)
    out = np.zeros(n)
    # 4-5 sobbing phrases: a long falling moan, short broken sobs, a last long wail fading out
    phrases = []
    at = 0.05
    while at < length - 0.6:
        dur = rng.uniform(0.35, 0.7) if len(phrases) % 2 else rng.uniform(0.9, 1.5)
        dur = min(dur, length - at - 0.1)
        phrases.append((at, dur))
        at += dur + rng.uniform(0.08, 0.25)
    for k, (start, dur) in enumerate(phrases):
        tt = t_axis(dur)
        m = len(tt)
        u = tt / dur
        base = rng.uniform(290, 360)
        # pitch: rises a little then falls away, a trembling vibrato, little breaks
        f0 = base * (1 + 0.18 * np.sin(np.pi * u) - 0.28 * u ** 1.5)
        f0 *= 1 + 0.025 * np.sin(2 * np.pi * rng.uniform(5.5, 7.0) * tt) + 0.01 * rng.normal(0, 1, m).cumsum() / np.sqrt(m)
        mix = np.clip(u * 1.3, 0, 1)
        v = voice(f0, 1.0, rng, OO, breath=0.35) * (1 - mix[:]) + voice(f0, 1.0, rng, AH, breath=0.35) * mix
        env = np.sin(np.pi * np.clip(u, 0, 1)) ** 0.7
        # sob: the voice catches (quick dips) a few times
        for _ in range(rng.integers(1, 4)):
            c = rng.uniform(0.2, 0.9)
            env *= 1 - 0.85 * np.exp(-((u - c) / 0.025) ** 2)
        i = int(start * SR)
        out[i:i + m] += v * env
        # a shaky in-breath after the phrase
        gasp_t = t_axis(0.22)
        gasp = rng.normal(0, 1, len(gasp_t)) * np.sin(np.pi * gasp_t / 0.22) ** 2
        gasp = biquad_bp(gasp, 1800, 1.5) * 0.25
        j = i + m
        out[j:j + len(gasp)] += gasp[: max(0, min(len(gasp), n - j))]
    out *= envelope(n, [(0, 0.6), (length * 0.3, 1.0), (length - 0.5, 0.8), (length, 0.0)])
    out = lowpass(out, 3800)
    return reverb(out, rng, rt=2.2, wet=0.42)


def scream(seed, length=3.0):
    rng = np.random.default_rng(seed)
    t = t_axis(length)
    n = len(t)
    u = t / length
    # a wailing scream: jumps up, holds with a wide, unsteady vibrato, breaks and drops into a moan
    f0 = 420 + 260 * np.clip(t / 0.25, 0, 1) - 330 * np.clip((u - 0.6) / 0.4, 0, 1) ** 1.3
    f0 *= 1 + 0.05 * np.sin(2 * np.pi * 7.5 * t) + 0.02 * np.sin(2 * np.pi * 2.3 * t)
    hi = voice(f0, 1.0, rng, AH, breath=0.5, rough=0.35)
    lo = voice(f0 * 0.5, 0.6, rng, OO, breath=0.2, rough=0.2)
    sig = hi + lo
    sig = np.tanh(sig / (np.max(np.abs(sig)) + 1e-9) * 2.5)  # torn, distorted
    sig *= envelope(n, [(0, 0), (0.04, 1.0), (length * 0.7, 0.9), (length, 0.0)])
    sig = lowpass(sig, 6000)
    return reverb(sig, rng, rt=2.6, wet=0.38)


def twig(seed):
    rng = np.random.default_rng(seed)
    length = 0.5
    n = int(SR * length)
    out = np.zeros(n)
    # a dry snap: a cluster of sharp crackles, then a few smaller splinters
    at = 0.01
    for k in range(rng.integers(5, 11)):
        cl_t = t_axis(rng.uniform(0.002, 0.008))
        cl = rng.uniform(-1, 1, len(cl_t)) * np.exp(-cl_t / rng.uniform(0.0006, 0.002))
        i = int(at * SR)
        out[i:i + len(cl)] += cl * (1.0 if k < 3 else rng.uniform(0.2, 0.6))
        at += rng.uniform(0.002, 0.03) if k < 4 else rng.uniform(0.02, 0.07)
        if at > length - 0.05:
            break
    out = highpass(out, 900)
    out = biquad_bp(out, rng.uniform(2200, 3400), 1.2) + 0.4 * out
    # a faint low creak underneath, like something heavy shifting
    ct = t_axis(0.25)
    creak = np.sin(2 * np.pi * np.cumsum(90 + 40 * ct) / SR) * (rng.uniform(-1, 1, len(ct)) > 0.7) * np.exp(-ct / 0.08)
    out[: len(creak)] += 0.15 * lowpass(creak, 600)
    return reverb(out, rng, rt=1.2, wet=0.3, length=1.2)


def power_cut():
    rng = np.random.default_rng(71)
    length = 3.0
    t = t_axis(length)
    n = len(t)
    sig = np.zeros(n)
    # contactor: sharp metallic click + heavy body thump
    click = rng.uniform(-1, 1, int(0.01 * SR)) * np.exp(-t_axis(0.01) / 0.0012)
    sig[: len(click)] += 1.0 * click
    thump = np.sin(2 * np.pi * 55 * t) * np.exp(-t / 0.12) + 0.5 * np.sin(2 * np.pi * 110 * t) * np.exp(-t / 0.06)
    sig += 1.2 * thump
    # a short electric zap as the arc breaks
    zt = t_axis(0.12)
    zap = np.sign(np.sin(2 * np.pi * 100 * zt)) * rng.normal(0, 1, len(zt)) * np.exp(-zt / 0.03)
    sig[int(0.005 * SR): int(0.005 * SR) + len(zap)] += 0.35 * highpass(zap, 1500)
    # the hum of the ballasts dying away in a fraction of a second
    ht = t_axis(0.5)
    hum = (np.sin(2 * np.pi * 120 * ht) + 0.4 * np.sin(2 * np.pi * 240 * ht)) * np.exp(-ht / 0.09)
    sig[: len(hum)] += 0.3 * hum
    return reverb(sig, rng, rt=2.4, wet=0.45, length=2.6, tone=2500)


def power_on():
    rng = np.random.default_rng(72)
    length = 2.5
    t = t_axis(length)
    sig = np.zeros(len(t))
    click = rng.uniform(-1, 1, int(0.01 * SR)) * np.exp(-t_axis(0.01) / 0.0012)
    sig[: len(click)] += 0.8 * click
    sig += 0.9 * np.sin(2 * np.pi * 60 * t) * np.exp(-t / 0.1)
    # ballasts buzzing up and settling (the hum loop takes over from there)
    rise = np.clip(t / 0.3, 0, 1) * np.exp(-np.clip(t - 0.4, 0, None) / 0.5)
    buzz = (np.sin(2 * np.pi * 120 * t) + 0.5 * np.sign(np.sin(2 * np.pi * 120 * t)) * 0.3 + 0.2 * np.sin(2 * np.pi * 360 * t))
    sig += 0.35 * buzz * rise
    # a few tubes striking: ticks
    for at in rng.uniform(0.05, 0.4, 5):
        tk = rng.uniform(-1, 1, int(0.004 * SR)) * np.exp(-t_axis(0.004) / 0.0007)
        i = int(at * SR)
        sig[i:i + len(tk)] += 0.4 * tk
    return reverb(sig, rng, rt=2.0, wet=0.35, length=2.0, tone=2500)


if __name__ == "__main__":
    save("weeper_cry_1", sob_cry(11), 0.8)
    save("weeper_cry_2", sob_cry(23, 4.3), 0.8)
    save("weeper_scream", scream(31), 0.98)
    for i in range(1, 5):
        save("weeper_step_%d" % i, twig(40 + i), 0.6)
    save("power_cut", power_cut(), 0.95)
    save("power_on", power_on(), 0.7)
    print("ok")
