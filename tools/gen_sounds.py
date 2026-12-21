#!/usr/bin/env python3
"""Generates the tiny WAV effects and the music loop in app/src/main/res/raw (stdlib only)."""
import math, random, struct, wave, os

OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "raw")
random.seed(7)

def write(name, samples, rate, bits=16):
    with wave.open(os.path.join(OUT, name + ".wav"), "wb") as w:
        w.setnchannels(1); w.setsampwidth(bits // 8); w.setframerate(rate)
        if bits == 16:
            w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, s)) * 30000)) for s in samples))
        else:
            w.writeframes(bytes(int(128 + max(-1, min(1, s)) * 100) for s in samples))

def tone(freq, dur, rate, decay=6.0, vol=1.0):
    return [vol * math.sin(2 * math.pi * freq * i / rate) * math.exp(-decay * i / (dur * rate)) for i in range(int(dur * rate))]

def silence(dur, rate): return [0.0] * int(dur * rate)

R = 22050
def n(dur): return int(dur * R)
def mix(*tracks):
    out = [0.0] * max(len(t) for t in tracks)
    for t in tracks:
        for i, v in enumerate(t): out[i] += v
    return out
def at(t, start, track):  # place track at `start` seconds inside a buffer of t seconds
    out = [0.0] * n(t); o = n(start)
    for i, v in enumerate(track):
        if o + i < len(out): out[o + i] += v
    return out
def lowpass(x, k):  # one-pole filter, k in 0..1 (smaller = darker)
    y, out = 0.0, []
    for v in x: y += k * (v - y); out.append(y)
    return out
def noise(dur, decay, vol=1.0):
    return [random.uniform(-1, 1) * vol * math.exp(-decay * i / n(dur)) for i in range(n(dur))]
def partials(freq, dur, ratios, decay, vol=1.0):  # struck object: a few inharmonic partials, higher ones die faster
    return [vol * sum(a * math.sin(2 * math.pi * freq * r * i / R) * math.exp(-decay * (1 + r * .6) * i / n(dur)) for r, a in ratios) for i in range(n(dur))]
def norm(x, peak=.9):
    m = max(abs(v) for v in x) or 1
    return [v * peak / m for v in x]
WOOD = [(1, 1), (2.3, .5), (3.9, .25)]
BELL = [(1, 1), (2.76, .45), (5.4, .25), (8.9, .1)]

# roll: a die tumbling on a wooden board, clicks getting closer and quieter, then it settles
roll, t = [], 0.0
for k, gap in enumerate([.07, .06, .05, .045, .04, .05, .09]):
    v = 1 - k * .1
    click = mix(lowpass(noise(.03, 9, v), .5), partials(random.uniform(700, 1100), .05, WOOD, 7, .5 * v))
    roll.append((t, click)); t += gap
roll = norm(mix(*[at(t + .06, s0, c) for s0, c in roll]), .8)
write("roll", roll, R)
# step: a single hollow wood-block tock with a tiny contact click
write("step", norm(mix(partials(820, .09, WOOD, 6), lowpass(noise(.012, 6, .5), .7)), .85), R)
# capture: a whoosh falling in pitch, then a low thud as the token lands back in its yard
whoosh = [random.uniform(-1, 1) * math.sin(math.pi * i / n(.22)) for i in range(n(.22))]
whoosh = [v * .6 for v in lowpass(whoosh, .15)]
sweep = [.5 * math.sin(2 * math.pi * (600 - 380 * i / n(.22)) * i / R) * math.sin(math.pi * i / n(.22)) for i in range(n(.22))]
thud = mix(partials(95, .25, [(1, 1), (1.5, .3)], 5), lowpass(noise(.05, 8, .5), .2))
write("capture", norm(mix(at(.45, 0, mix(whoosh, sweep)), at(.45, .2, thud))), R)
# home: bell chimes climbing C-E-G-C, each ringing on under the next
home = mix(*[at(.8, i * .09, partials(f, .55, BELL, 4, .8)) for i, f in enumerate((523.25, 659.25, 783.99, 1046.5))])
write("home", norm(home), R)
# win: a bright brass-like fanfare (stacked harmonics) with a sparkle of high bells on the last chord
def brass(f, dur, vol=1.0):
    env = lambda i: min(1, i / n(.02)) * math.exp(-1.5 * i / n(dur))
    return [vol * env(i) * sum(math.sin(2 * math.pi * f * h * i / R) / h for h in range(1, 7)) for i in range(n(dur))]
notes = [(0, 523.25, .14), (.15, 659.25, .14), (.3, 783.99, .14), (.45, 1046.5, .7)]
win = mix(*[at(1.3, s0, lowpass(brass(f, d), .35)) for s0, f, d in notes],
          at(1.3, .45, lowpass(brass(659.25, .7, .6), .35)), at(1.3, .45, lowpass(brass(783.99, .7, .6), .35)),
          *[at(1.3, .5 + k * .07, partials(random.choice((2093, 2637, 3136)), .4, BELL, 6, .25)) for k in range(6)])
write("win", norm(win), R)
# music: 12 s pentatonic arpeggio over a soft pad, 8 kHz 8-bit
MR = 8000; notes = [261.63, 293.66, 329.63, 392.0, 440.0]; music = []
seq = [0, 2, 4, 2, 1, 3, 4, 3, 0, 2, 3, 2, 1, 2, 4, 1]
for n in seq:
    music += [s * .5 for s in tone(notes[n], 0.75, MR, 2.5)]
pad = [0.15 * math.sin(2 * math.pi * 130.81 * i / MR) + 0.1 * math.sin(2 * math.pi * 196.0 * i / MR) for i in range(len(music))]
write("music", [m + p for m, p in zip(music, pad)], MR, bits=8)
