"""Composes the background music loops (needs numpy and ffmpeg): python3 tools/gen_music.py
All tunes are original. Each is 32 bars: theme, second theme, theme again with a new colour, then a rest without melody,
so it takes over a minute to repeat. Notes and reverb that ring past the end wrap round to the start: every loop is seamless."""
import functools, pathlib, subprocess, wave
from concurrent.futures import ProcessPoolExecutor
import numpy as np

SR = 32000
RAW = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/res/raw"
LEVEL = .15  # loudness (rms) shared by all tracks


def midi(n):
    return {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}[n[0]] + n.count("#") + 12 * (int(n[-1]) + 1)

def hz(n): return 440 * 2 ** ((midi(n) - 69) / 12)

def secs(d): return np.arange(int(SR * d)) / SR


# ---- instruments: (frequency, seconds) -> samples ----
@functools.lru_cache(None)
def guitar(f, d):  # Karplus-Strong plucked string: a burst of noise circulating in a delay line that slowly dulls it
    p = int(SR / f); n = int(SR * d * 1.02) + p
    x = np.random.default_rng(int(f)).standard_normal(p + 1)
    for _ in range(3): x = (x + np.roll(x, 1)) / 2  # a soft fingertip, not a pick
    y = np.zeros(n + p); y[:p + 1] = x - x.mean(); keep = .5 ** (1 / (f * .55)) # halves in about half a second
    for i in range(p + 1, n, p):
        e = min(i + p, n); k = np.arange(i, e); y[i:e] = keep * .5 * (y[k - p] + y[k - p - 1])
    t = secs(d) * f * (p + .5)  # resample so it is exactly in tune
    s = np.interp(t, np.arange(len(y)), y) * np.minimum(1, (d - secs(d)) / .08)
    return s / np.abs(s).max()

def kalimba(f, d):
    t = secs(d); return np.sin(2 * np.pi * f * t) * np.exp(-t * 3.2) + .12 * np.sin(2 * np.pi * f * 2 * t) * np.exp(-t * 6) + .10 * np.sin(2 * np.pi * f * 5.4 * t) * np.exp(-t * 30)

def marimba(f, d):
    t = secs(d); return np.sin(2 * np.pi * f * t) * np.exp(-t * 5) + .22 * np.sin(2 * np.pi * f * 3.93 * t) * np.exp(-t * 25)

def epiano(f, d):
    t = secs(d); return np.sin(2 * np.pi * f * t + .8 * np.exp(-t * 3) * np.sin(2 * np.pi * f * t)) * np.exp(-t * 1.4) * np.minimum(1, (d - t) / .1)

def flute(f, d):  # bansuri: slides into the note, vibrato arrives late, a little breath
    t = secs(d); vib = .004 * np.sin(2 * np.pi * 5 * t) * np.clip((t - .25) * 3, 0, 1)
    ph = 2 * np.pi * np.cumsum(f * (1 - .025 * np.exp(-t * 18) + vib)) / SR
    breath = np.convolve(np.random.default_rng(int(f)).standard_normal(len(t)), np.ones(12) / 12, "same")
    env = np.minimum(1, t / .07) * np.minimum(1, (d - t) / .12)
    return env * (np.sin(ph) + .22 * np.sin(2 * ph) + .07 * np.sin(3 * ph) + .10 * breath) * .8

def pad(f, d):
    t = secs(d); env = np.minimum(1, np.minimum(t / 1.2, (d - t) / 1.2))
    return env * sum(np.sin(2 * np.pi * f * x * t + p) for x, p in ((.997, 0), (1, 1), (1.004, 2))) / 3

def bass(f, d):
    t = secs(d); return (np.sin(2 * np.pi * f * t) + .25 * np.sin(4 * np.pi * f * t)) * np.exp(-t * 1.8) * np.minimum(1, (d - t) / .08)

def thump(f0, f1, d, decay, drop=30):  # a pitch-dropping drum: kick, tabla
    t = secs(d); return np.sin(2 * np.pi * np.cumsum(f1 + (f0 - f1) * np.exp(-t * drop)) / SR) * np.exp(-t * decay)

SHAKER = np.convolve(np.random.default_rng(1).standard_normal(int(SR * .1)), np.ones(4) / 4, "same") * np.sin(np.pi * np.minimum(1, secs(.1) / .1)) ** 2
KICK, NA, TIN, GE = thump(110, 50, .3, 13), thump(400, 380, .22, 22), thump(330, 325, .35, 12), thump(140, 82, .45, 7, 9)


class Loop:
    def __init__(self, name, bpm, beats=128):
        self.name, self.beat, self.beats = name, 60 / bpm, beats
        self.n = int(SR * self.beat * beats); self.x = np.zeros((2, self.n)); self.rng = np.random.default_rng(5)

    def add(self, beat, sound, vol, pan=0.0, loose=.008):
        """pan: -1 left .. 1 right. loose: random timing in seconds, so it sounds played rather than programmed."""
        s = sound * np.minimum(1, np.arange(len(sound)) / (SR * .006)) * vol * self.rng.uniform(.85, 1.1)
        at = int(beat * self.beat * SR + self.rng.normal(0, loose) * SR) % self.n
        for ch, g in ((0, 1 - max(0, pan) * .6), (1, 1 + min(0, pan) * .6)):
            k = min(len(s), self.n - at); self.x[ch, at:at + k] += s[:k] * g
            self.x[ch, :len(s) - k] += s[k:] * g

    def tune(self, inst, notes, vol, start, chords, ring=1.0, octave=0, pan=0.0):
        """notes: 'C5:1 E5:.5 -:1' = name:beats, '-' is a rest; 8 bars over [chords]."""
        at = 0.0
        for n in notes.replace("|", " ").split():
            name, d = n.split(":"); d = float(d)
            if name != "-":
                if at % 4 == 0:  # a bar must not open with a note a semitone above one of its chord's
                    bad = [c for c in chords[int(at // 4)].split() if (midi(name) - midi(c)) % 12 == 1]
                    assert not bad, f"{self.name}: bar {at // 4 + 1} opens with {name} against {bad}"
                self.add(start + at, inst(hz(name) * 2 ** octave, d * self.beat * ring + .25), vol, pan)
            at += d
        assert at == 32, f"{self.name}: tune is {at} beats, not 32"

    def save(self, room=.30, bright=2600):
        # a warm room: decaying noise, different left and right, applied to the whole loop so its tail wraps round
        t = secs(2.2); r = np.random.default_rng(9); f = np.fft.rfftfreq(self.n, 1 / SR); out = []
        for ch in range(2):
            ir = r.standard_normal(len(t)) * np.exp(-t * 3.2) * np.minimum(1, t / .02); ir /= np.sqrt((ir ** 2).sum())
            wet = np.fft.rfft(self.x.mean(0)) * np.fft.rfft(ir, self.n) / (1 + (f / 1500) ** 2)
            spec = (np.fft.rfft(self.x[ch]) + room * wet) / (1 + (f / bright) ** 2) * (f / (f + 40))  # soft treble, no rumble
            out.append(np.fft.irfft(spec, self.n))
        x = np.array(out); x *= LEVEL / x.std(); x = np.tanh(x)
        p = RAW / f"{self.name}.tmp.wav"
        with wave.open(str(p), "wb") as w:
            w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes((x.T * 32767).astype("<i2").tobytes())
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", str(p), "-c:a", "libvorbis", "-q:a", "2", str(RAW / f"{self.name}.ogg")], check=True)
        p.unlink(); loud = np.array([b.std() for b in np.array_split(x.mean(0), 16)])
        return f"{self.name}: {self.n / SR:.0f}s, peak {abs(x).max():.2f}, seam {abs(x[:, 0] - x[:, -1]).max():.4f}, quietest/loudest part {loud.min() / loud.max():.2f}, {(RAW / (self.name + '.ogg')).stat().st_size // 1024} KB"


def bars(*sections): return [(i, ch) for i, ch in enumerate(c for s in sections for c in s)]


def classic():  # the game's first tune, now on a kalimba with real chords under it
    L = Loop("music_classic", 84)
    a = ["C3 G3 C4 E4", "G2 G3 B3 D4", "C3 G3 C4 E4", "D3 A3 D4 F4", "A2 A3 C4 E4", "G2 G3 B3 D4", "F2 A3 C4 F4", "G2 G3 B3 D4"]
    b = ["F2 A3 C4 F4", "G2 G3 B3 D4", "E2 G3 B3 E4", "A2 A3 C4 E4", "F2 A3 C4 F4", "G2 G3 B3 D4", "C3 G3 C4 E4", "C3 G3 C4 E4"]
    A = "C5:1 E5:1 A5:1 E5:1 | D5:1 G5:1 A5:1 G5:1 | C5:1 E5:1 G5:1 E5:1 | D5:1 E5:1 A5:1 D5:1 |" * 2
    B = "A5:2 C6:1 A5:1 | G5:2 B5:1 G5:1 | G5:1.5 E5:.5 B4:2 | C5:1 D5:1 E5:2 | F5:2 A5:1 F5:1 | D5:2 G5:1 F5:1 | E5:3 D5:1 | C5:3 -:1"
    for i, ch in bars(a, b, a, b):
        ns = ch.split(); L.add(i * 4, bass(hz(ns[0]), 2.4), .30)
        for n in ns[1:]: L.add(i * 4, pad(hz(n), 4 * L.beat + 1), .10)
        for k, o in enumerate((0, 1, 1.5, 2, 3, 3.5)): L.add(i * 4 + o, guitar(hz(ns[1 + (0, 1, 2, 1, 2, 1)[k]]), 1.8), .13, -.4)
    L.tune(kalimba, A, .34, 0, a, 2); L.tune(kalimba, B, .34, 32, b, 2)
    L.tune(kalimba, A, .28, 64, a, 2, pan=.3); L.tune(flute, A.replace("C5:1 E5:1 A5:1 E5:1", "C5:2 A5:2").replace("D5:1 G5:1 A5:1 G5:1", "D5:2 G5:2").replace("C5:1 E5:1 G5:1 E5:1", "E5:4").replace("D5:1 E5:1 A5:1 D5:1", "D5:3 -:1"), .09, 64, a)
    return L.save()


def happy():  # strolling guitar chords with a marimba tune
    L = Loop("music_happy", 104)
    a = ["C3 G3 C4 E4", "A2 A3 C4 E4", "F2 A3 C4 F4", "G2 G3 B3 D4", "C3 G3 C4 E4", "A2 A3 C4 E4", "F2 A3 C4 F4", "C3 G3 C4 E4"]
    b = ["A2 A3 C4 E4", "E2 G3 B3 E4", "F2 A3 C4 F4", "C3 G3 C4 E4", "D3 A3 D4 F4", "G2 G3 B3 D4", "C3 G3 C4 E4", "C3 G3 C4 E4"]
    s = "G5:.5 E5:.5 C5:.5 E5:.5 G5:1 A5:1 | E5:.5 C5:.5 A4:.5 C5:.5 E5:2 | F5:.5 A5:.5 C6:.5 A5:.5 F5:1 E5:1 | "
    A = s + "D5:.5 E5:.5 F5:.5 D5:.5 G5:1 -:1 | " + s + "G5:.5 F5:.5 E5:.5 D5:.5 C5:1 -:1"
    B = "C6:1 A5:.5 C6:.5 E5:2 | B5:1 G5:.5 B5:.5 E5:2 | A5:.5 G5:.5 F5:.5 A5:.5 C6:2 | G5:1 E5:1 C5:1 -:1 | D5:.5 E5:.5 F5:.5 A5:.5 F5:2 | D5:.5 E5:.5 F5:.5 B5:.5 G5:2 | E5:1 G5:1 E5:1 D5:1 | C5:2 -:2"
    for i, ch in bars(a, b, a, b):
        ns = ch.split(); L.add(i * 4, bass(hz(ns[0]), 1), .34); L.add(i * 4 + 2, bass(hz(ns[1]) / 2, .8), .26)
        for o in (1, 1.5, 2.5, 3, 3.5):
            for k, n in enumerate(ns[1:]): L.add(i * 4 + o + k * .03, guitar(hz(n), .7), .10, -.4)
        if i >= 8:
            for o in range(8): L.add(i * 4 + o / 2, SHAKER, .05 if o % 2 else .025, .5)
    L.tune(marimba, A, .34, 0, a, 2); L.tune(marimba, B, .34, 32, b, 2)
    L.tune(marimba, A, .28, 64, a, 2); L.tune(kalimba, A, .10, 64, a, 2, octave=1, pan=.5)
    return L.save()


def desi():  # bansuri and plucked strings over a drone, soft keherwa tabla; pentatonic like raag Bhupali
    L = Loop("music_desi", 88)
    d = ["C3 G3 C4"] * 8
    A = "C5:1 D5:.5 E5:.5 G5:1 E5:1 | D5:.5 E5:.5 D5:.5 C5:.5 A4:1 C5:1 | E5:1 G5:.5 A5:.5 C6:1 A5:1 | G5:.5 A5:.5 G5:.5 E5:.5 D5:2 | A5:1 G5:.5 E5:.5 G5:1 D5:1 | E5:.5 D5:.5 C5:.5 A4:.5 C5:1 D5:1 | E5:.5 G5:.5 E5:.5 D5:.5 C5:1 A4:1 | C5:3 -:1"
    B = "C6:1.5 A5:.5 G5:2 | A5:.5 G5:.5 E5:1 D5:2 | E5:.5 G5:.5 A5:1 C6:1 D6:1 | C6:3 -:1 | D6:1 C6:.5 A5:.5 G5:1 A5:1 | G5:.5 E5:.5 D5:.5 E5:.5 G5:2 | E5:1 D5:1 C5:1 A4:1 | C5:3 -:1"
    for i in range(32):
        for o, n in ((0, "G3"), (1, "C4"), (2, "C4"), (3, "C3")): L.add(i * 4 + o, guitar(hz(n), 3), .15, -.3)  # tanpura
        for n in ("C3", "G3"): L.add(i * 4, pad(hz(n), 4 * L.beat + 1), .09)
        if i >= 4:
            for o, s, v in ((0, GE, .24), (0, NA, .12), (.5, NA, .06), (1, NA, .12), (1.5, TIN, .10), (2, NA, .12), (2.5, GE, .17), (3, TIN, .12), (3.5, NA, .09)): L.add(i * 4 + o, s, v, .3)
        if i >= 24:  # the resting section: slow falling strings
            for o, n in ((0, "C5"), (.5, "A4"), (1, "G4"), (1.5, "E4")) if i % 2 == 0 else ((0, "D4"), (.5, "E4"), (1, "G4")): L.add(i * 4 + o, guitar(hz(n), 2), .16)
    L.tune(flute, A, .20, 0, d); L.tune(guitar, B, .30, 32, d, 2)
    L.tune(flute, A, .17, 64, d); L.tune(guitar, A, .16, 64, d, 2, pan=.4)
    return L.save()


def chill():  # slow electric piano sevenths with a soft beat
    L = Loop("music_chill", 74)
    a = ["F2 A3 C4 E4", "E2 G3 B3 D4", "D2 F3 A3 C4", "G2 B3 D4 F4", "F2 A3 C4 E4", "E2 G3 B3 D4", "D2 F3 A3 C4", "C3 E3 G3 B3"]
    b = ["A2 G3 C4 E4", "F2 A3 C4 E4", "C3 G3 B3 E4", "G2 G3 B3 D4", "A2 G3 C4 E4", "F2 A3 C4 E4", "D2 F3 A3 C4", "G2 G3 B3 D4"]
    A = "-:1 E5:.5 G5:.5 A5:1.5 G5:.5 | E5:1 D5:.5 B4:.5 D5:2 | -:1 C5:.5 D5:.5 F5:1 E5:1 | D5:3 -:1 | -:1 C5:.5 E5:.5 G5:1.5 A5:.5 | B5:1 G5:1 D5:2 | -:1 A5:.5 G5:.5 F5:1 D5:1 | E5:3 -:1"
    B = "E5:2 D5:1 C5:1 | A4:2 -:1 C5:1 | G5:2 E5:1 D5:1 | D5:3 -:1 | E5:1.5 G5:.5 A5:2 | G5:1 E5:1 C5:2 | F5:1 E5:1 D5:1 C5:1 | B4:3 -:1"
    for i, ch in bars(a, b, a, b):
        ns = ch.split(); L.add(i * 4, bass(hz(ns[0]) * (2 if ns[0] in ("D2", "E2") else 1), 1.8), .30)
        for k, n in enumerate(ns[1:]):
            L.add(i * 4 + k * .05, epiano(hz(n), 3), .15, -.3); L.add(i * 4 + 2.5 + k * .04, epiano(hz(n), 1.4), .08, -.3); L.add(i * 4, pad(hz(n), 4 * L.beat + 1), .07)
        if 4 <= i < 24:
            for o, s, v in ((0, KICK, .22), (2.5, KICK, .16), (1, SHAKER, .06), (3, SHAKER, .06)): L.add(i * 4 + o, s, v, .2)
    L.tune(epiano, A, .20, 0, a, 2); L.tune(kalimba, B, .24, 32, b, 2)
    L.tune(epiano, A, .18, 64, a, 2); L.tune(kalimba, A, .07, 64, a, 2, octave=1, pan=.5)
    return L.save()


def nature():  # fingerpicked guitar, a distant flute and birdsong
    L = Loop("music_nature", 76)
    a = ["G2 G3 B3 D4", "D3 A3 D4 F#4", "E2 G3 B3 E4", "C3 G3 C4 E4", "G2 G3 B3 D4", "D3 A3 D4 F#4", "C3 G3 C4 E4", "G2 G3 B3 D4"]
    b = ["E2 G3 B3 E4", "C3 G3 C4 E4", "G2 G3 B3 D4", "D3 A3 D4 F#4", "E2 G3 B3 E4", "C3 G3 C4 E4", "G2 G3 B3 D4", "D3 A3 D4 F#4"]
    A = "B5:2 A5:1 G5:1 | A5:3 -:1 | G5:2 F#5:1 E5:1 | E5:3 -:1 | D5:1 G5:1 B5:2 | A5:2 F#5:1 D5:1 | E5:1 G5:1 A5:1 G5:1 | G5:3 -:1"
    B = "G5:1 A5:1 B5:2 | C6:1 B5:1 G5:2 | B5:2 A5:1 G5:1 | F#5:3 -:1 | E5:1 F#5:1 G5:2 | E5:1 G5:1 C6:2 | B5:1 A5:1 G5:1 A5:1 | A5:2 -:2"
    for i, ch in bars(a, b, a, b):
        ns = ch.split(); L.add(i * 4, guitar(hz(ns[0]), 3), .26, -.2)
        for k, o in enumerate((.5, 1, 1.5, 2, 2.5, 3, 3.5)): L.add(i * 4 + o, guitar(hz(ns[1 + (0, 1, 2, 1, 0, 2, 1)[k]]), 2), .15, .2)
        for n in ns[1:]: L.add(i * 4, pad(hz(n), 4 * L.beat + 1), .06)
    L.tune(flute, A, .13, 0, a); L.tune(kalimba, B, .22, 32, b, 2); L.tune(flute, A, .10, 64, a); L.tune(kalimba, A, .12, 64, a, 2, pan=.4)
    for k in range(26):  # a few birds, far off to either side
        f, pan, at = L.rng.uniform(2300, 3400), L.rng.uniform(-1, 1), L.rng.uniform(0, 128)
        for c in range(L.rng.integers(2, 5)):
            t = secs(.11); s = np.sin(2 * np.pi * np.cumsum(f * (1 + .18 * np.sin(np.pi * t / .11 + c))) / SR) * np.sin(np.pi * t / .11) ** 2
            L.add(at + c * .22, s, .11, pan)
    return L.save()


if __name__ == "__main__":
    with ProcessPoolExecutor(5) as ex:
        for r in [ex.submit(f) for f in (classic, happy, desi, chill, nature)]: print(r.result())
