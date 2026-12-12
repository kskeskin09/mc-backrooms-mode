"""Synthesises the flashlight switch click and the out-of-breath breathing (stamina refill).

  flashlight_click_on.ogg / flashlight_click_off.ogg : a tactile push switch, press + release
  breath_heavy_{1,2}.ogg, breath_medium_{1,2}.ogg, breath_light_{1,2}.ogg : one breathing cycle (in + out) each;
  the heavier the faster, louder and rougher. The client plays one cycle after another while stamina refills.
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


def breath(kind, rng):
    # (cycle length s, inhale share, roughness, noise colour) per kind
    length, inhale, rough, lo = {'heavy': (1.05, 0.42, 0.55, 500), 'medium': (1.45, 0.45, 0.25, 600),
                                 'light': (2.1, 0.45, 0.08, 700)}[kind]
    n = int(length * SR)
    t = np.arange(n) / SR
    noise = rng.standard_normal(n)
    ti = inhale * length
    # inhale: higher, airier; exhale: lower "hhh", a bit of voice in the heavy ones
    a_in = np.where(t < ti, np.sin(np.pi * np.clip(t / ti, 0, 1)) ** 1.5, 0)
    te = length - ti - 0.04
    s = np.clip((t - ti - 0.03) / te, 0, 1)
    a_out = np.where(t > ti + 0.03, np.sin(np.pi * s) ** 1.2 * (1 - 0.3 * s), 0)
    x_in = band(noise, 1400, 6000) * a_in * 0.7
    x_out = band(rng.standard_normal(n), lo, 3500) * a_out
    if rough > 0:
        f0 = rng.uniform(105, 130)
        pulse = (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * f0 * t))) * band(rng.standard_normal(n), 200, 1500)
        x_out += rough * pulse * a_out * 0.8
        x_in += rough * 0.3 * band(rng.standard_normal(n), 300, 2000) * a_in
    x = x_in + x_out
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
