"""Synthesises the Level 4 sounds -> src/main/resources/assets/backrooms/sounds/*.ogg
  station_announce_N.ogg - a far-off station PA: three-note chime, then a muffled announcement nobody can make out
                           (a speech-like voice through a cheap horn speaker and a long, empty hall), closing chime
Run: python3 tools/make_level4_sounds.py   (needs numpy and ffmpeg with libvorbis)
"""
import os, subprocess, sys, wave
import numpy as np

SR = 44100
here = os.path.dirname(os.path.abspath(__file__))
out_dir = os.path.join(here, "..", "src/main/resources/assets/backrooms/sounds")

# vowel formants (F1, F2, F3) of an adult male voice
VOWELS = [(730, 1090, 2440), (530, 1840, 2480), (270, 2290, 3010), (570, 840, 2410), (300, 870, 2240),
          (660, 1720, 2410), (440, 1020, 2240), (390, 1990, 2550)]


def t_axis(sec):
    return np.arange(int(SR * sec)) / SR


def band(sig, lo, hi, order=4):
    spec = np.fft.rfft(sig)
    f = np.fft.rfftfreq(len(sig), 1 / SR)
    g = 1 / (1 + (lo / np.maximum(f, 1e-3)) ** order) / (1 + (f / hi) ** order)
    return np.fft.irfft(spec * g, len(sig))


def chime_note(freq, dur, rng):
    t = t_axis(dur)
    s = np.zeros_like(t)
    # vibraphone-ish: fundamental, a 4th partial and a faint inharmonic shimmer, soft mallet attack
    for mult, amp, decay in ((1, 1.0, 1.6), (2.0, 0.25, 2.6), (3.98, 0.12, 4.5), (5.4, 0.05, 7)):
        s += amp * np.sin(2 * np.pi * freq * mult * t) * np.exp(-t * decay)
    s *= 1 + 0.08 * np.sin(2 * np.pi * 5.5 * t)   # a slow tremolo
    s *= np.minimum(1, t / 0.006)
    return s


def chime(notes, rng, gap=0.42):
    n = int(SR * (gap * len(notes) + 2.4))
    out = np.zeros(n)
    for i, f in enumerate(notes):
        note = chime_note(f, 2.4, rng)
        st = int(SR * gap * i)
        out[st:st + len(note)] += note
    return out


def formant_gain(freqs, fmts, bw=(90, 110, 170)):
    g = np.full_like(freqs, 0.02)
    for (fc, b, amp) in zip(fmts, bw, (1.0, 0.7, 0.35)):
        g += amp / (1 + ((freqs - fc) / b) ** 2)
    return g


def speech(dur, rng):
    """Speech-like babble: syllables with changing vowels, pitch that rises and falls in phrases, consonant noise."""
    n = int(SR * dur)
    t = np.arange(n) / SR
    # syllables ~4.5/s, grouped in phrases with short pauses
    syl_times, vowels, amps = [], [], []
    tt = 0.05
    while tt < dur - 0.3:
        words = rng.integers(3, 8)
        for _ in range(words):
            syl_times.append(tt)
            vowels.append(VOWELS[rng.integers(len(VOWELS))])
            amps.append(0.6 + 0.4 * rng.random())
            tt += 0.17 + 0.09 * rng.random()
        tt += 0.25 + 0.3 * rng.random()   # a breath between phrases
    syl_times = np.array(syl_times)
    # amplitude: each syllable a soft bump
    env = np.zeros(n)
    for st, a in zip(syl_times, amps):
        i0 = int(st * SR); ln = int(0.17 * SR)
        if i0 >= n: break
        w = np.sin(np.linspace(0, np.pi, ln)) ** 0.7 * a
        env[i0:i0 + ln] = np.maximum(env[i0:i0 + ln], w[:len(env[i0:i0 + ln])])
    # pitch: phrase declination 135 -> 105 Hz, little jumps on stressed syllables
    f0 = 118 + 14 * np.sin(2 * np.pi * 0.35 * t + rng.random() * 6) + 6 * np.sin(2 * np.pi * 2.1 * t)
    phase = 2 * np.pi * np.cumsum(f0) / SR
    src = np.zeros(n)
    for k in range(1, 40):
        src += (k * f0 < SR / 2 - 500) * np.sin(k * phase) / k ** 1.0
    src += 0.15 * rng.normal(0, 1, n)
    # consonants: short noise bursts at syllable starts
    cons = np.zeros(n)
    for st in syl_times:
        if rng.random() < 0.6:
            i0 = int(st * SR); ln = int((0.03 + 0.05 * rng.random()) * SR)
            if i0 + ln < n:
                cons[i0:i0 + ln] += rng.normal(0, 1, ln) * np.hanning(ln) * 0.6
    cons = band(cons, 2500, 7000)
    # time-varying vowel formants by overlap-add
    win, hop = 1024, 256
    hann = np.hanning(win)
    freqs = np.fft.rfftfreq(win, 1 / SR)
    out = np.zeros(n + win)
    for i0 in range(0, n - win, hop):
        tc = (i0 + win / 2) / SR
        k = max(0, np.searchsorted(syl_times, tc) - 1)
        a = vowels[k]
        b = vowels[min(k + 1, len(vowels) - 1)]
        frac = np.clip((tc - syl_times[k]) / 0.2, 0, 1) ** 2   # glide towards the next vowel
        fm = [a[j] + (b[j] - a[j]) * frac for j in range(3)]
        spec = np.fft.rfft(src[i0:i0 + win] * hann) * formant_gain(freqs, fm)
        out[i0:i0 + win] += np.fft.irfft(spec, win) * hann
    voice = out[:n] / 1.5 * env + cons * env
    return voice


def reverb(sig, rng, rt=3.2, wet=0.6, length=4.0, tone=2200, pre=0.06):
    """A big empty concrete station: long, dark tail, the dry sound a long way off."""
    ir_t = t_axis(length)
    ir = rng.normal(0, 1, len(ir_t)) * np.exp(-ir_t * 6.9 / rt)
    ir = band(ir, 120, tone)
    ir[: int(pre * SR)] = 0
    ir /= np.sqrt(np.sum(ir ** 2))
    n = len(sig) + len(ir)
    wetsig = np.fft.irfft(np.fft.rfft(sig, n) * np.fft.rfft(ir, n), n)
    out = np.zeros(n)
    out[: len(sig)] += sig
    return out * (1 - wet) + wetsig * wet * 2.2


def pa_speaker(sig):
    """Cheap horn speaker: narrow band, a nasal peak, slightly overdriven."""
    s = band(sig, 450, 2800, order=6)
    s = s / (np.max(np.abs(s)) + 1e-9)
    return np.tanh(2.2 * s) * 0.8


def announcement(seed):
    rng = np.random.default_rng(seed)
    pre = chime([784, 659, 523], rng)                    # G5 E5 C5 (falling)
    pre = band(pre, 300, 4000) * 0.5
    talk = pa_speaker(speech(5.5 + 2.5 * rng.random(), rng))
    post = band(chime([523, 659], rng), 300, 4000) * 0.4  # closing: rising two notes
    gap1, gap2 = int(0.5 * SR), int(0.7 * SR)
    total = len(pre) - int(1.4 * SR) + gap1 + len(talk) + gap2 + len(post)
    dry = np.zeros(total)
    dry[:len(pre)] += pre
    i = len(pre) - int(1.4 * SR) + gap1
    dry[i:i + len(talk)] += talk * 0.85
    i += len(talk) + gap2
    dry[i:i + len(post)] += post
    wet = reverb(dry, rng)
    wet = band(wet, 90, 3200)     # far away: the top end gone
    # drop the silent end of the echo
    loud = np.nonzero(np.abs(wet) > 0.004 * np.max(np.abs(wet)))[0]
    wet = wet[:loud[-1] + 1]
    fade = int(0.4 * SR)
    wet[-fade:] *= np.linspace(1, 0, fade)
    return wet


def save(name, sig, peak=0.8):
    sig = sig / (np.max(np.abs(sig)) + 1e-9) * peak
    wav = os.path.join("/tmp", name + ".wav")
    with wave.open(wav, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((sig * 32767).astype(np.int16).tobytes())
    out = os.path.join(out_dir, name + ".ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4", out], check=True)
    print(out, round(len(sig) / SR, 1), "s")


if __name__ == "__main__":
    for i, seed in enumerate((41, 77, 123), 1):
        save("station_announce_%d" % i, announcement(seed))
