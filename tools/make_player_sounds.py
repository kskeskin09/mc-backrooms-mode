"""Synthesises the flashlight switch click and the out-of-breath breathing (stamina refill).

  flashlight_click_on.ogg / flashlight_click_off.ogg : a tactile push switch, press + release
  breath_heavy_{1,2}.ogg, breath_medium_{1,2}.ogg, breath_light_{1,2}.ogg : one breathing cycle (in + out) each,
  heard from inside a gas mask (Kerem): the in-breath drawn hissing and rasping through the filter, the out-breath
  pushed through the rubber valve (a flutter and a click), everything hollow and muffled by the mask; the heavier the
  faster and louder. The client plays one cycle after another while stamina refills.
Run: python3 tools/make_player_sounds.py   (needs numpy and ffmpeg with libvorbis)
"""
import os, subprocess, tempfile, wave
import numpy as np

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/backrooms/sounds')


def write(name, x):
    x = x / max(1e-9, np.max(np.abs(x))) * 0.9
    with tempfile.NamedTemporaryFile(suffix='.wav', delete=False) as f:
        wav = f.name
    with wave.open(wav, 'w') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((x * 32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '5',
                    os.path.join(OUT, name + '.ogg')], check=True)
    os.remove(wav)


def band(noise, lo, hi):
    f = np.fft.rfft(noise)
    fr = np.fft.rfftfreq(len(noise), 1 / SR)
    g = np.exp(-0.5 * ((np.log(np.maximum(fr, 1)) - np.log(np.sqrt(lo * hi))) / (np.log(hi / lo) / 2)) ** 2)
    return np.fft.irfft(f * g, len(noise))


def click(pitch, rng):
    n = int(0.16 * SR)
    t = np.arange(n) / SR
    out = np.zeros(n)

    def tick(at, amp, f0):
        i = int(at * SR)
        m = n - i
        tt = t[:m]
        burst = rng.standard_normal(m) * np.exp(-tt / 0.0008)
        body = np.sin(2 * np.pi * f0 * tt) * np.exp(-tt / 0.006) + 0.5 * np.sin(2 * np.pi * f0 * 2.7 * tt) * np.exp(-tt / 0.003)
        out[i:] += amp * (0.6 * burst + body)

    tick(0.005, 1.0, 2300 * pitch)
    tick(0.075, 0.55, 2900 * pitch)
    return band(out, 600, 9000)


def formant_gain(fr, formants, tilt_hz):
    """Vocal-tract envelope: resonance peaks (F, bandwidth, gain) over a soft low-pass tilt."""
    g = np.zeros_like(fr)
    for f, bw, a in formants:
        g += a / (1 + ((fr - f) / (bw / 2)) ** 2)
    g *= 1 / np.sqrt(1 + (fr / tilt_hz) ** 4)      # no bright hiss above ~4-5 kHz
    g *= 1 - np.exp(-(fr / 160) ** 2)              # no rumble
    return g


def shaped(src, formants_at, tilt_at, frame=2048):
    """Filters a source through a vocal tract that can change over time (Hann overlap-add, 50 %)."""
    n = len(src)
    hop = frame // 2
    win = np.hanning(frame + 1)[:-1]
    pad = np.concatenate([np.zeros(frame), src, np.zeros(frame)])
    out = np.zeros_like(pad)
    fr = np.fft.rfftfreq(frame, 1 / SR)
    for i in range(0, len(pad) - frame, hop):
        u = np.clip((i + hop - frame) / max(1, n), 0, 1)   # position of this frame within the sound, 0..1
        spec = np.fft.rfft(pad[i:i + frame] * win) * formant_gain(fr, formants_at(u), tilt_at(u))
        out[i:i + frame] += np.fft.irfft(spec, frame)
    return out[frame:frame + n]


def smooth_noise(n, rate, rng):
    """Slow random wobble (~rate Hz), mean 0, roughly -1..1."""
    k = max(2, int(n / SR * rate) + 2)
    pts = rng.uniform(-1, 1, k)
    return np.interp(np.linspace(0, k - 1, n), np.arange(k), pts)


def peak(x, f0, bw, gain):
    """Adds a resonance (a peak of the given gain) to a sound."""
    spec = np.fft.rfft(x)
    fr = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(spec * (1 + gain / (1 + ((fr - f0) / (bw / 2)) ** 2)), len(x))


def lowpass(x, fc, order=4):
    spec = np.fft.rfft(x)
    fr = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(spec / np.sqrt(1 + (fr / fc) ** (2 * order)), len(x))


def hollow(x, delay_ms, g):
    """The small closed space of the mask: a short feedback comb."""
    d = max(1, int(delay_ms / 1000 * SR))
    y = np.copy(x)
    for i in range(d, len(y), d):
        j = min(len(y), i + d)
        y[i:j] += g * y[i - d:j - d]
    return y


def gas_mask(x_in, x_out, t, ti, gap, te, rng):
    n = len(t)
    # in: through the filter canister, a narrow hiss with a dry rasp in it
    rasp = 1 + 0.35 * np.sign(np.sin(2 * np.pi * rng.uniform(38, 48) * t)) * (0.5 + 0.5 * smooth_noise(n, 6, rng))
    xi = lowpass(x_in * rasp, 2400)
    xi = peak(xi, 1100, 300, 5.0)
    xi = peak(xi, 2100, 400, 3.0)
    # out: through the rubber exhale valve, a flutter of the flap at the start of the push, muffled
    u = np.clip((t - ti - gap) / te, 0, 1)
    flap = np.where((t > ti + gap) & (u < 0.45), 0.55 * np.abs(np.sin(2 * np.pi * rng.uniform(26, 34) * t)), 0.0)
    xo = lowpass(x_out * (1 - 0.4 + flap * 1.3), 1500)
    xo = peak(xo, 420, 160, 6.0)
    # the valve's little click as it opens and as it falls shut
    clk = np.zeros(n)
    for at, a in ((ti + gap + 0.012, 1.0), (ti + gap + te * 0.92, 0.6)):
        i = int(at * SR)
        if 0 <= i < n - 400:
            m = 400
            clk[i:i + m] += a * rng.standard_normal(m) * np.exp(-np.arange(m) / (0.0012 * SR))
    clk = lowpass(peak(clk, 900, 300, 4.0), 3000) * 0.5 * np.max(np.abs(xo))
    x = xi * 1.15 + xo + clk
    # all of it inside the rubber and the visor: hollow, boxy, no air above ~3 kHz
    x = hollow(x, 1.7, 0.45)
    x = peak(x, 650, 250, 2.0)
    return lowpass(x, 3000)


def breath(kind, rng):
    """One human breath through a half-open mouth: an airy "hhh" in, a fuller "hhah" out.
    Breath noise is shaped by mouth/throat resonances (formants) instead of a plain band of hiss,
    and the heavy ones get a faint breathy voice on the out-breath, like real panting."""
    # cycle length s (fixed: the client times the next breath on it), inhale share, voice amount, loudness of in vs out
    length, inhale, voice, in_gain = {'heavy': (1.05, 0.40, 0.22, 0.75), 'medium': (1.45, 0.43, 0.08, 0.6),
                                      'light': (2.1, 0.45, 0.0, 0.5)}[kind]
    n = int(length * SR)
    t = np.arange(n) / SR
    ti = inhale * length
    k = rng.uniform(0.94, 1.06)    # slightly different mouth/throat per take
    gap = 0.05

    # envelopes: in-breath swells and stops, out-breath pushes out fast and trails off
    u_in = np.clip(t / ti, 0, 1)
    a_in = np.where(t < ti, np.sin(np.pi * u_in ** 0.8) ** 1.3, 0)
    te = length - ti - gap - 0.02
    u_out = np.clip((t - ti - gap) / te, 0, 1)
    a_out = np.where((t > ti + gap) & (u_out < 1), (1 - np.exp(-u_out / 0.07)) * np.exp(-u_out * 2.2) * (1 - u_out) ** 0.5, 0)
    a_out /= max(1e-9, a_out.max())
    wob = 1 + 0.12 * smooth_noise(n, 9, rng) + 0.06 * smooth_noise(n, 23, rng)   # air never flows perfectly even

    # in: "hhh" with the tongue a bit higher (F2 up), quieter, a little more teeth/lip air
    in_f = lambda u: [(520 * k, 220, 1.0), (1750 * k, 300, 0.75), (2650 * k, 380, 0.45), (3700 * k, 500, 0.22)]
    x_in = shaped(rng.standard_normal(n) * a_in * wob, in_f, lambda u: 4200) * in_gain
    # out: open "hhah", F1 rises as the jaw drops at the start of the push
    out_f = lambda u: [((560 + 140 * min(1, u * 4)) * k, 180, 1.0), (1250 * k, 220, 0.8),
                       (2500 * k, 320, 0.4), (3450 * k, 420, 0.18)]
    x_out = shaped(rng.standard_normal(n) * a_out * wob, out_f, lambda u: 3600 - 1200 * u)

    if voice > 0:
        # faint, breathy vocal fold buzz under the out-breath (soft "huh"), falling pitch, a little jitter
        f0 = rng.uniform(125, 150) * (1 - 0.12 * u_out) * (1 + 0.01 * smooth_noise(n, 30, rng))
        ph = 2 * np.pi * np.cumsum(f0) / SR
        glot = sum(np.sin(h * ph) / h ** 1.6 for h in range(1, 25))
        glot *= 1 + 0.6 * rng.standard_normal(n) * 0.3       # breathy, not a clean tone
        a_v = a_out * np.exp(-u_out * 3.0)                   # voice only at the start of the push
        x_out += voice * shaped(glot * a_v, out_f, lambda u: 3000) * 3.0
        # tiny catch of voice at the very top of a heavy in-breath
        x_in += voice * 0.25 * shaped(glot * a_in * np.clip((u_in - 0.6) / 0.4, 0, 1) ** 2, in_f, lambda u: 3000) * 3.0

    x = gas_mask(x_in, x_out, t, ti, gap, te, rng)
    fade = int(0.01 * SR)
    x[:fade] *= np.linspace(0, 1, fade)
    x[-fade:] *= np.linspace(1, 0, fade)
    return x


rng = np.random.default_rng(7)
write('flashlight_click_on', click(1.0, rng))
write('flashlight_click_off', click(0.85, rng))
for kind in ('heavy', 'medium', 'light'):
    for i in (1, 2):
        write('breath_%s_%d' % (kind, i), breath(kind, rng))
print('ok')
