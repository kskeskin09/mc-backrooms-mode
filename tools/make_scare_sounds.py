"""Synthesises the scare / chase sounds (Kerem's plan, 2026-12-17) -> src/main/resources/assets/backrooms/sounds/*.ogg
  train_announce    - Level 4: chime, then a broken, crackling PA voice: "Attention. The train is coming." (twice)
                      (the voice is ffmpeg's flite speech synthesiser, then ruined: horn speaker, dropouts, stutter, static)
  train_pass        - Level 4: the real train at speed, a seamless loop (roar, wheels, screech, rattle); the client
                      sets its loudness by the distance to the nearest car (Kerem 2026-12-18: louder as it comes)
  train_horn        - Level 4: the train's horn, a deep dissonant blast, twice, with the station's echo
  jumpscare         - a harsh shriek over a hit
  wall_knock        - three knocks on the wall beside you
  running_steps     - Level 0: something running on the wet carpet in the dark
  running_loop      - Level 0: the same as a seamless loop (dark corridor: speed and loudness follow the dark)
  car_alarm         - Level 1: a car alarm far off in the garage (7-8 s, Kerem 2026-12-18)
  watchman_spot     - Level 1: the Watchman's growl (when it sees you, and during the chase)
  lantern_creak     - Level 1: the lantern's handle creaking
  runner_rush       - Level 5: the runner: fast bare feet on the sleepers, rasping breath
  rail_rumble       - Level 5: the ground shakes, the rails ring
  scare_sting       - a short dissonant swell
  footsteps_behind  - slow steps right behind you
  blood_bubbles     - Level 7: thick bubbles in the blood
  hand_grab         - Level 7: the hand bursting out of the blood
Run: python3 tools/make_scare_sounds.py   (needs numpy and ffmpeg with libvorbis and flite)
"""
import os, subprocess, sys, wave
import numpy as np

here = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, here)
from make_level4_sounds import band, chime, reverb, pa_speaker, SR, t_axis  # noqa: E402
from make_level5_sounds import clacks  # noqa: E402

out_dir = os.path.join(here, "..", "src/main/resources/assets/backrooms/sounds")


def save(name, sig, peak=0.85):
    sig = sig / (np.max(np.abs(sig)) + 1e-9) * peak
    wav = os.path.join("/tmp", name + ".wav")
    with wave.open(wav, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes((sig * 32767).astype(np.int16).tobytes())
    out = os.path.join(out_dir, name + ".ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "4", out], check=True)
    print(out, round(len(sig) / SR, 1), "s")


def env(n, attack, release):
    e = np.ones(n)
    a, r = int(attack * SR), int(release * SR)
    if a: e[:a] = np.linspace(0, 1, a)
    if r: e[-r:] *= np.linspace(1, 0, r)
    return e


def place(out, sig, at):
    st = int(at * SR)
    e = min(len(out), st + len(sig))
    if e > st: out[st:e] += sig[:e - st]


def flite(text, voice="kal16"):
    wav = "/tmp/_flite.wav"
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "lavfi", "-i", "flite=text='%s':voice=%s" % (text, voice),
                    "-ar", str(SR), "-ac", "1", wav], check=True)
    with wave.open(wav) as w:
        data = np.frombuffer(w.readframes(w.getnframes()), dtype=np.int16).astype(float) / 32768
    return data


def ruin(voice, rng):
    """A broken PA: dropouts, a stutter, bit-crushed, crackles and bursts of static, pitch wobble."""
    v = voice.copy()
    # pitch wobble (a worn tape / failing amp): resample along a wobbling time axis
    t = np.arange(len(v))
    wob = t + 0.004 * SR * np.sin(2 * np.pi * 0.7 * t / SR) + 0.0015 * SR * np.sin(2 * np.pi * 5.3 * t / SR)
    v = np.interp(np.clip(wob, 0, len(v) - 1), t, v)
    # stutter: the first 0.35 s repeated, cut
    st = int(0.35 * SR)
    v = np.concatenate([v[:st] * 0.9, np.zeros(int(0.05 * SR)), v[:st], v])
    # bit crush and sample-and-hold
    hold = 3
    v = np.repeat(v[::hold], hold)[:len(v)]
    v = np.round(v * 24) / 24
    # dropouts
    for _ in range(5):
        a = rng.integers(0, len(v) - int(0.2 * SR))
        v[a:a + int((0.04 + 0.12 * rng.random()) * SR)] *= 0.05
    v = pa_speaker(v)
    # crackle and static bursts
    n = len(v)
    crack = np.zeros(n)
    for _ in range(int(n / SR * 30)):
        p = rng.integers(0, n - 200)
        crack[p:p + 60] += rng.normal(0, 1, 60) * np.exp(-np.arange(60) / 12) * (0.4 + rng.random())
    for _ in range(3):
        a = rng.integers(0, n - int(0.4 * SR))
        ln = int((0.15 + 0.25 * rng.random()) * SR)
        crack[a:a + ln] += band(rng.normal(0, 1, ln), 800, 6000) * 0.6 * env(ln, 0.01, 0.05)
    hiss = band(rng.normal(0, 1, n), 2000, 7000) * 0.05
    return v + crack * 0.5 + hiss


def train_announce():
    rng = np.random.default_rng(5)
    pre = band(chime([784, 659, 523], rng), 300, 4000) * 0.45
    words = flite("Attention. The train... is coming. The train is coming.")
    talk = ruin(words, rng)
    total = len(pre) - int(1.4 * SR) + int(0.3 * SR) + len(talk) + int(0.3 * SR)
    dry = np.zeros(total)
    dry[:len(pre)] += pre
    place(dry, talk * 0.9, (len(pre) - 1.4 * SR + 0.3 * SR) / SR)
    wet = reverb(dry, rng, rt=2.6, wet=0.45)
    wet = band(wet, 120, 5000)
    loud = np.nonzero(np.abs(wet) > 0.004 * np.max(np.abs(wet)))[0]
    wet = wet[:loud[-1] + 1]
    wet[-int(0.3 * SR):] *= np.linspace(1, 0, int(0.3 * SR))
    return wet


def loop_crossfade(sig, length, fade):
    """Makes sig[:length] loop seamlessly by blending its start with what follows the end."""
    L, X = int(length * SR), int(fade * SR)
    out = sig[:L].copy()
    w = np.linspace(0, 1, X)
    out[:X] = sig[:X] * np.sqrt(w) + sig[L:L + X] * np.sqrt(1 - w)
    return out


def train_pass():
    rng = np.random.default_rng(8)
    length, fade = 6.0, 1.0
    dur = length + fade
    n = int(SR * dur)
    t = t_axis(dur)
    # deep, heavy rumble of a big train at full speed, breathing a little
    rumble = band(rng.normal(0, 1, n), 22, 110) * (1.0 + 0.25 * np.sin(2 * np.pi * 0.5 * t))
    motor = sum(np.sin(2 * np.pi * f * t + rng.random() * 6) * a for f, a in ((46, 0.5), (92, 0.3), (138, 0.18), (207, 0.1)))
    motor *= 1.0 + 0.3 * band(rng.normal(0, 1, n), 2, 12) / 0.05
    # wheels slamming the rail joints fast: heavy "da-dum da-dum", a low thud under each click
    wheels = clacks(dur, lambda u: 7.5, rng, lo=250, hi=6000) * 2.2
    thud_t = t_axis(0.09)
    thud = np.sin(2 * np.pi * 70 * thud_t) * np.exp(-thud_t * 45)
    th = np.zeros(n)
    at = 0.05
    while at < dur:
        for g in (0.0, 0.065):
            place(th, thud * (0.8 + 0.4 * rng.random()), at + g)
        at += 1 / 7.5 * (0.9 + 0.2 * rng.random())
    # air torn apart, gusting
    air = band(rng.normal(0, 1, n), 400, 7000) * (0.6 + 0.4 * np.abs(band(rng.normal(0, 1, n), 0.5, 3)) / 0.02)
    # steel on steel: an uneasy, wavering screech coming and going
    sweep = 3100 + 260 * np.sin(2 * np.pi * 0.37 * t) + 90 * np.sin(2 * np.pi * 2.3 * t)
    ph = 2 * np.pi * np.cumsum(sweep) / SR
    screech = (np.sin(ph) + 0.5 * np.sin(1.503 * ph)) * (0.5 + 0.5 * np.sin(2 * np.pi * 0.21 * t + 1)) ** 3 * 0.35
    # loose metal rattling
    rattle = np.zeros(n)
    for _ in range(int(dur * 14)):
        ct = t_axis(0.03)
        c = rng.normal(0, 1, len(ct)) * np.exp(-ct * 150)
        place(rattle, c * rng.random(), rng.random() * dur)
    rattle = band(rattle, 1500, 8000) * 0.8
    mix = rumble * 1.6 + motor * 0.9 + wheels + th * 1.3 + air * 0.5 + screech + rattle
    mix = np.tanh(1.6 * mix / (np.max(np.abs(mix)) + 1e-9))
    return loop_crossfade(mix, length, fade)


def train_horn():
    rng = np.random.default_rng(81)
    ht = t_axis(1.9)
    # a deep, out-of-tune chord (low, dissonant): far scarier than a toy whistle
    tone = sum(((ht * f * (1 + 0.004 * np.sin(2 * np.pi * 5.5 * ht)) + rng.random()) % 1 * 2 - 1) for f in (103.0, 146.0, 155.5, 218.0)) / 4
    tone = band(tone, 70, 3000)
    tone = np.tanh(2.5 * tone / (np.max(np.abs(tone)) + 1e-9)) * env(len(ht), 0.06, 0.25)
    dry = np.zeros(int(5.5 * SR))
    place(dry, tone, 0.1)
    place(dry, tone[: int(1.2 * SR)] * env(int(1.2 * SR), 0.0, 0.2), 2.25)
    wet = reverb(dry, rng, rt=2.8, wet=0.5, tone=2500)
    return wet


def jumpscare():
    rng = np.random.default_rng(13)
    dur = 1.1
    t = t_axis(dur)
    f = 420 + 900 * (1 - np.exp(-t * 6))
    phase = 2 * np.pi * np.cumsum(f) / SR
    shriek = sum(((phase * m + d) / np.pi % 2 - 1) for m, d in ((1, 0), (1.06, 1), (1.5, 2), (2.13, 3)))
    shriek = band(shriek, 300, 7000)
    shriek += band(rng.normal(0, 1, len(t)), 1500, 9000) * 1.2
    shriek = np.tanh(3 * shriek / (np.max(np.abs(shriek)) + 1e-9)) * env(len(t), 0.005, 0.35)
    hit = np.sin(2 * np.pi * 55 * t) * np.exp(-t * 7) * 1.5 + band(rng.normal(0, 1, len(t)), 40, 300) * np.exp(-t * 10)
    return shriek * 0.8 + hit


def thump(rng, freq=110, dur=0.25, noise=0.6):
    t = t_axis(dur)
    s = np.sin(2 * np.pi * freq * t * (1 - 0.3 * t)) * np.exp(-t * 30)
    s += band(rng.normal(0, 1, len(t)), 100, 1500) * np.exp(-t * 60) * noise
    return s


def knuckle(rng, strength=1.0):
    """One knuckle knock on a hollow wall (drywall on studs), heard from the other side."""
    t = t_axis(0.35)
    n = len(t)
    # the hit itself: a very short, hard click
    click = band(rng.normal(0, 1, n), 900, 5000) * np.exp(-t * 900)
    # the hollow panel booming: a couple of low modes, a bit off each time, dying fast
    f1, f2, f3 = 105 + 15 * rng.random(), 230 + 30 * rng.random(), 420 + 60 * rng.random()
    body = (np.sin(2 * np.pi * f1 * t) * np.exp(-t * 28) * 1.0
            + np.sin(2 * np.pi * f2 * t + 1.0) * np.exp(-t * 45) * 0.7
            + np.sin(2 * np.pi * f3 * t + 2.0) * np.exp(-t * 70) * 0.35)
    body *= 1 - np.exp(-t * 2500)
    # dull thud of the knuckle meeting it
    thud = band(rng.normal(0, 1, n), 80, 700) * np.exp(-t * 120) * 0.8
    k = (click * 0.5 + body + thud) * strength
    return band(k, 60, 3200)


def wall_knock():
    """Kerem (2026-12-18): like somebody really knocking on the wall next to you: three knuckle knocks, human timing."""
    rng = np.random.default_rng(21)
    out = np.zeros(int(1.6 * SR))
    for at, st in ((0.05, 1.0), (0.31, 0.9), (0.55, 1.05)):
        place(out, knuckle(rng, st), at + 0.015 * rng.random())
    # a small room: a short, close reflection
    return reverb(out, rng, rt=0.35, wet=0.18, length=0.6, tone=3000, pre=0.004)


def steps(rng, count, rate, dur, wet=0.6, freq=90, scuff=0.4):
    out = np.zeros(int(dur * SR))
    for i in range(count):
        at = 0.1 + i / rate * (0.9 + 0.2 * rng.random())
        s = thump(rng, freq + 20 * rng.random(), 0.2, 0.9)
        ln = int(0.12 * SR)
        squelch = band(rng.normal(0, 1, ln), 300, 2500) * np.exp(-np.arange(ln) / SR * 25) * wet
        place(out, s, at)
        place(out, squelch, at + 0.01)
        sl = int(0.18 * SR)
        place(out, band(rng.normal(0, 1, sl), 1500, 6000) * np.exp(-np.arange(sl) / SR * 18) * scuff * 0.3, at + 0.05)
    return out


def running_steps():
    rng = np.random.default_rng(34)
    dur = 2.8
    s = steps(rng, 18, 7.0, dur)
    t = t_axis(dur)
    s *= np.sin(np.pi * np.clip(t / dur, 0, 1)) ** 0.8   # passes by: comes up and goes
    return reverb(s, rng, rt=0.7, wet=0.3, length=1.0, tone=3000, pre=0.01)


def running_loop():
    """The running as a seamless loop: 12 steps in exactly 1.6 s (7.5 steps/s), no echo tail."""
    rng = np.random.default_rng(35)
    dur = 1.6
    n = int(dur * SR)
    out = np.zeros(n)
    for i in range(12):
        at = i * dur / 12 + 0.006 * rng.random()
        st = int(at * SR)
        s = thump(rng, 90 + 25 * rng.random(), 0.2, 0.9)
        ln = int(0.12 * SR)
        s[:ln] += band(rng.normal(0, 1, ln), 300, 2500) * np.exp(-np.arange(ln) / SR * 25) * 0.6
        idx = (st + np.arange(len(s))) % n   # wraps round: seamless
        np.add.at(out, idx, s * (0.85 + 0.3 * rng.random()))
    return out


def car_alarm():
    """Kerem (2026-12-18): 7-8 s (was ~4). The classic cycle: warble, chirps, warble again."""
    rng = np.random.default_rng(55)
    dur = 7.0
    t = t_axis(dur)
    cyc = (t // 2.4) % 2          # 0 warble, 1 chirps, 2.4 s each
    warble = np.where(cyc == 0, 900 + 350 * np.sign(np.sin(2 * np.pi * 4.0 * t)), 1300 + 400 * np.sin(2 * np.pi * 9 * t))
    phase = 2 * np.pi * np.cumsum(warble) / SR
    s = np.sign(np.sin(phase)) * 0.6 + np.sin(phase * 2) * 0.2
    s = band(s, 500, 3000) * env(len(t), 0.02, 0.15)
    # far off in concrete: dull, lots of echo
    s = reverb(s, rng, rt=2.2, wet=0.75, length=2.5, tone=1800, pre=0.05)
    s = band(s, 300, 2200)
    keep = int(7.8 * SR)
    return s[:keep] * env(keep, 0.0, 0.5)


def watchman_spot():
    """Kerem (2026-12-18): not a music sting, a low, wet, rattling growl from a throat."""
    rng = np.random.default_rng(61)
    dur = 2.0
    t = t_axis(dur)
    f0 = 62 + 10 * np.sin(2 * np.pi * 0.7 * t) + 6 * rng.normal(0, 1, len(t)).cumsum() / SR * 3
    phase = 2 * np.pi * np.cumsum(f0) / SR
    pulses = np.maximum(0, np.sin(phase)) ** 6           # glottal pulses: a creaky, fry-like voice
    rattle = 0.55 + 0.45 * np.sign(np.sin(2 * np.pi * 23 * t + 3 * np.sin(2 * np.pi * 3 * t)))
    breath = band(rng.normal(0, 1, len(t)), 200, 1800) * 0.35
    src = pulses * rattle + breath
    # throat formants (dark vowel)
    v = band(src, 70, 420) * 1.0 + band(src, 500, 900) * 0.45 + band(src, 1900, 2600) * 0.12
    v = np.tanh(2.5 * v / (np.max(np.abs(v)) + 1e-9))
    shape = np.minimum(1, t / 0.25) * np.minimum(1, (dur - t) / 0.5) * (0.8 + 0.2 * np.sin(2 * np.pi * 1.3 * t))
    return reverb(v * shape, rng, rt=1.2, wet=0.3, length=1.5, tone=2500, pre=0.01)


def lantern_creak():
    rng = np.random.default_rng(66)
    dur = 0.7
    t = t_axis(dur)
    f = 600 + 250 * np.sin(2 * np.pi * 1.3 * t) + 60 * rng.normal(0, 1, len(t)).cumsum() / SR * 10
    phase = 2 * np.pi * np.cumsum(f) / SR
    s = np.sign(np.sin(phase)) * (0.5 + 0.5 * (rng.random(len(t)) > 0.6))
    s = band(s, 400, 3500) * env(len(t), 0.05, 0.2)
    return s


def runner_rush():
    rng = np.random.default_rng(71)
    dur = 4.0
    t = t_axis(dur)
    feet = steps(rng, 40, 10.0, dur, wet=0.1, freq=140, scuff=1.0)
    gravel = np.zeros(len(t))
    for _ in range(300):
        at = rng.random() * dur
        ln = int(0.01 * SR)
        place(gravel, band(rng.normal(0, 1, ln), 2000, 8000) * 0.2, at)
    breath_env = np.maximum(0, np.sin(2 * np.pi * 2.6 * t)) ** 2
    breath = band(rng.normal(0, 1, len(t)), 700, 2600) * breath_env * 0.5
    s = feet + gravel + breath
    s *= np.minimum(1, t / 1.0) * np.minimum(1, (dur - t) / 0.6)
    return reverb(s, rng, rt=1.6, wet=0.35, length=2.0, tone=3000, pre=0.02)


def rail_rumble():
    rng = np.random.default_rng(77)
    dur = 4.0
    t = t_axis(dur)
    shape = np.minimum(1, t / 1.0) * np.minimum(1, (dur - t) / 1.5)
    low = band(rng.normal(0, 1, len(t)), 20, 90) * 2.0
    ring = sum(np.sin(2 * np.pi * f * t) * 0.05 for f in (1830, 2410, 3170)) * (1 + np.sin(2 * np.pi * 7 * t))
    return (low + ring) * shape


def scare_sting():
    rng = np.random.default_rng(81)
    dur = 1.4
    t = t_axis(dur)
    s = sum(((2 * np.pi * f * t + i) / np.pi % 2 - 1) for i, f in enumerate((415, 440, 622, 659)))
    s = band(s, 200, 6000)
    shape = np.minimum(1, t / 0.25) * np.exp(-np.maximum(0, t - 0.25) * 3.5)
    return reverb(s * shape, rng, rt=1.2, wet=0.35, length=1.5, tone=4000, pre=0.01)


def footsteps_behind():
    rng = np.random.default_rng(90)
    s = steps(rng, 4, 1.7, 2.8, wet=0.4, freq=80, scuff=0.6)
    return reverb(s, rng, rt=0.6, wet=0.25, length=0.8, tone=3000, pre=0.005)


def blood_bubbles():
    rng = np.random.default_rng(95)
    dur = 3.0
    out = np.zeros(int(dur * SR))
    for _ in range(26):
        at = rng.random() * (dur - 0.3)
        ln = int((0.05 + 0.08 * rng.random()) * SR)
        tt = np.arange(ln) / SR
        f0 = 110 + 140 * rng.random()
        f = f0 * (1 + 3 * tt / tt[-1])
        b = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.sin(np.pi * tt / tt[-1])
        place(out, b * (0.5 + rng.random()), at)
    out = band(out, 60, 1500)
    return reverb(out, rng, rt=1.0, wet=0.3, length=1.2, tone=2000, pre=0.01)


def hand_grab():
    rng = np.random.default_rng(99)
    dur = 1.6
    t = t_axis(dur)
    splash = band(rng.normal(0, 1, len(t)), 200, 4000) * np.exp(-t * 6) * env(len(t), 0.005, 0.1)
    gloop = np.sin(2 * np.pi * np.cumsum(90 + 200 * np.exp(-t * 8)) / SR) * np.exp(-t * 5)
    slap = np.zeros(len(t))
    place(slap, thump(rng, 160, 0.2, 1.5), 0.45)
    return splash + gloop * 0.6 + slap


if __name__ == "__main__":
    save("train_announce", train_announce(), 0.9)
    save("train_pass", train_pass(), 0.95)
    save("train_horn", train_horn(), 0.95)
    save("jumpscare", jumpscare(), 0.95)
    save("wall_knock", wall_knock(), 0.9)
    save("running_steps", running_steps(), 0.85)
    save("running_loop", running_loop(), 0.85)
    save("car_alarm", car_alarm(), 0.85)
    save("watchman_spot", watchman_spot(), 0.9)
    save("lantern_creak", lantern_creak(), 0.6)
    save("runner_rush", runner_rush(), 0.9)
    save("rail_rumble", rail_rumble(), 0.9)
    save("scare_sting", scare_sting(), 0.8)
    save("footsteps_behind", footsteps_behind(), 0.85)
    save("blood_bubbles", blood_bubbles(), 0.8)
    save("hand_grab", hand_grab(), 0.9)
