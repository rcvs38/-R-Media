"""R-Media için telifsiz, sentetik demo parçası üretir: 'Gece Yolu – Mavi Hat'.

Çıktı: app/src/main/res/raw/demo_gece_yolu.wav (30 sn, 22.05 kHz, mono, 16-bit PCM)
"""
from __future__ import annotations

import math
import wave
from pathlib import Path

import numpy as np

SR = 22050
BPM = 96.0
BEAT = 60.0 / BPM
BARS = 12
DURATION = BARS * 4 * BEAT  # 30.0 s
N = int(round(DURATION * SR))


def hz(midi: float) -> float:
    return 440.0 * (2.0 ** ((midi - 69.0) / 12.0))


def envelope(length: int, attack: float, release: float, sr: int = SR) -> np.ndarray:
    env = np.ones(length, dtype=np.float64)
    a = min(length, max(1, int(attack * sr)))
    r = min(length, max(1, int(release * sr)))
    env[:a] *= np.linspace(0.0, 1.0, a) ** 1.6
    env[-r:] *= np.linspace(1.0, 0.0, r) ** 1.8
    return env


def add(buf: np.ndarray, start: int, sig: np.ndarray, gain: float = 1.0) -> None:
    if start >= len(buf):
        return
    end = min(len(buf), start + len(sig))
    buf[start:end] += sig[: end - start] * gain


def saw(phase: np.ndarray, harmonics: int = 8) -> np.ndarray:
    out = np.zeros_like(phase)
    for k in range(1, harmonics + 1):
        out += np.sin(phase * k) / k
    return out * (2.0 / math.pi)


def pad_note(freq: float, dur: float, gain: float) -> np.ndarray:
    n = int(dur * SR)
    t = np.arange(n) / SR
    vib = 1.0 + 0.0022 * np.sin(2 * math.pi * 4.3 * t + freq)
    out = np.zeros(n)
    for detune, level in ((-0.07, 0.45), (0.0, 1.0), (0.08, 0.5)):
        f = freq * (2 ** (detune / 12.0))
        ph = 2 * math.pi * f * t * vib
        out += level * (np.sin(ph) + 0.22 * np.sin(2 * ph) + 0.08 * np.sin(3 * ph))
    return out * envelope(n, 0.35, 0.55) * gain


def bass_note(freq: float, dur: float, gain: float) -> np.ndarray:
    n = int(dur * SR)
    t = np.arange(n) / SR
    ph = 2 * math.pi * freq * t
    sig = np.sin(ph) + 0.32 * np.sin(2 * ph) + 0.10 * np.sin(3 * ph)
    sig *= np.exp(-t * 2.8)
    return sig * envelope(n, 0.012, 0.06) * gain


def pluck(freq: float, dur: float, gain: float) -> np.ndarray:
    n = int(dur * SR)
    t = np.arange(n) / SR
    ph = 2 * math.pi * freq * t
    sig = np.sin(ph) + 0.30 * np.sin(2 * ph) + 0.12 * np.sin(3 * ph) + 0.05 * np.sin(4 * ph)
    sig *= np.exp(-t * 5.2)
    return sig * envelope(n, 0.006, 0.04) * gain


def lead_note(freq: float, dur: float, gain: float) -> np.ndarray:
    n = int(dur * SR)
    t = np.arange(n) / SR
    vib = 1.0 + 0.004 * np.sin(2 * math.pi * 5.2 * t) * np.clip(t / 0.35, 0.0, 1.0)
    ph = 2 * math.pi * freq * t * vib
    sig = np.sin(ph) + 0.28 * np.sin(2 * ph) + 0.10 * np.sin(3 * ph)
    sig *= np.exp(-t * 1.1)
    return sig * envelope(n, 0.025, 0.18) * gain


def kick(gain: float) -> np.ndarray:
    n = int(0.34 * SR)
    t = np.arange(n) / SR
    f = 46.0 + 90.0 * np.exp(-t * 28.0)
    ph = 2 * math.pi * np.cumsum(f) / SR
    sig = np.sin(ph) * np.exp(-t * 11.0)
    click = np.exp(-t * 170.0) * 0.18
    return (sig + click) * gain


def hat(gain: float) -> np.ndarray:
    rng = np.random.default_rng(7)
    n = int(0.07 * SR)
    t = np.arange(n) / SR
    noise = rng.standard_normal(n)
    noise = noise - np.concatenate(([0.0], noise[:-1]))  # hafif high-pass
    return noise * np.exp(-t * 75.0) * gain


def clap(gain: float) -> np.ndarray:
    rng = np.random.default_rng(11)
    n = int(0.18 * SR)
    t = np.arange(n) / SR
    noise = rng.standard_normal(n)
    noise = noise - np.concatenate(([0.0], noise[:-1]))
    env = np.exp(-t * 30.0)
    return noise * env * gain


def echo(sig: np.ndarray, delay_s: float, feedback: float, mix: float) -> np.ndarray:
    d = int(delay_s * SR)
    out = np.zeros(len(sig) + d * 5)
    out[: len(sig)] += sig
    for i in range(1, 5):
        out[d * i : d * i + len(sig)] += sig * (feedback**i) * mix
    return out[: len(sig)]


# Akorlar: Am – F – C – G (her biri 1 bar)
CHORDS = [
    {"root": 45, "pad": [57, 60, 64], "arp": [69, 72, 76, 72, 69, 76, 72, 69]},
    {"root": 41, "pad": [53, 57, 60], "arp": [65, 69, 72, 69, 65, 72, 69, 65]},
    {"root": 48, "pad": [55, 60, 64], "arp": [67, 72, 76, 72, 67, 76, 72, 67]},
    {"root": 43, "pad": [55, 59, 62], "arp": [67, 71, 74, 71, 67, 74, 71, 67]},
]

LEAD = {
    0: [(0.0, 76, 1.5), (1.5, 74, 0.5), (2.0, 72, 1.0), (3.0, 69, 1.0)],
    1: [(0.0, 72, 1.5), (1.5, 69, 0.5), (2.0, 67, 1.0), (3.0, 69, 1.0)],
    2: [(0.0, 76, 1.0), (1.0, 79, 1.0), (2.0, 76, 1.0), (3.0, 74, 1.0)],
    3: [(0.0, 74, 1.5), (1.5, 71, 0.5), (2.0, 67, 2.0)],
    4: [(0.0, 76, 1.5), (1.5, 79, 0.5), (2.0, 81, 1.0), (3.0, 79, 1.0)],
    5: [(0.0, 76, 1.5), (1.5, 72, 0.5), (2.0, 69, 1.0), (3.0, 72, 1.0)],
    6: [(0.0, 74, 1.0), (1.0, 76, 1.0), (2.0, 79, 1.5), (3.5, 76, 0.5)],
    7: [(0.0, 74, 1.5), (1.5, 71, 0.5), (2.0, 74, 1.0), (3.0, 67, 1.0)],
    8: [(0.0, 76, 1.5), (1.5, 74, 0.5), (2.0, 72, 1.0), (3.0, 69, 1.0)],
    9: [(0.0, 72, 1.5), (1.5, 69, 0.5), (2.0, 67, 1.0), (3.0, 69, 1.0)],
    10: [(0.0, 76, 1.0), (1.0, 79, 1.0), (2.0, 81, 1.0), (3.0, 79, 1.0)],
    11: [(0.0, 74, 1.5), (1.5, 71, 0.5), (2.0, 67, 2.0)],
}

pad = np.zeros(N)
arp = np.zeros(N)
lead = np.zeros(N)
bass = np.zeros(N)
drums = np.zeros(N)

arpeggio_step = BEAT / 2.0  # sekizlikler

for bar in range(BARS):
    chord = CHORDS[bar % 4]
    bar_start = bar * 4 * BEAT
    # pad: bar boyunca, hafif taşmalı
    for note in chord["pad"]:
        add(pad, int(bar_start * SR), pad_note(hz(note), 4 * BEAT + 0.35, 0.085), 1.0)
        add(pad, int(bar_start * SR), pad_note(hz(note - 12), 4 * BEAT + 0.35, 0.04), 1.0)
    # bas: sekizlik pattern (root, root, oktav, root ...)
    root = chord["root"]
    for step in range(8):
        t = bar_start + step * arpeggio_step
        note = root + (12 if step in (3, 7) else 0)
        add(bass, int(t * SR), bass_note(hz(note), arpeggio_step * 1.5, 0.23), 1.0)
    # arp
    for step, note in enumerate(chord["arp"]):
        t = bar_start + step * arpeggio_step
        add(arp, int(t * SR), pluck(hz(note + 12), 0.5, 0.095 if step % 2 else 0.12), 1.0)
        if bar >= 4:
            add(arp, int(t * SR), pluck(hz(note + 24), 0.35, 0.035), 1.0)
    # davul
    for b in range(4):
        t = bar_start + b * BEAT
        if bar >= 1 and b in (0, 2):
            add(drums, int(t * SR), kick(0.55), 1.0)
        if bar >= 5 and b in (0, 1, 2, 3):
            add(drums, int(t * SR), kick(0.22 if b in (1, 3) else 0.34), 1.0)
        if bar >= 2 and b in (1, 3):
            add(drums, int(t * SR), clap(0.11), 1.0)
    if bar >= 2:
        for s in range(8):
            t = bar_start + s * arpeggio_step
            add(drums, int(t * SR), hat(0.075 if s % 2 else 0.045), 1.0)

for bar, notes in LEAD.items():
    bar_start = bar * 4 * BEAT
    if bar < 4:
        gain = 0.115
    elif bar < 8:
        gain = 0.14
    else:
        gain = 0.135
    for off, note, dur in notes:
        t = bar_start + off * BEAT
        add(lead, int(t * SR), lead_note(hz(note), dur * BEAT * 1.05, gain), 1.0)

pad = echo(pad, BEAT * 0.75, 0.3, 0.22)
arp_echo = echo(arp, BEAT * 0.75, 0.42, 0.38)
arp = arp * 0.7 + arp_echo * 0.55
lead = lead * 0.8 + echo(lead, BEAT * 0.75, 0.36, 0.34) * 0.42

mix = pad * 0.95 + bass * 1.05 + arp * 1.0 + lead * 1.0 + drums * 1.0

# Yumuşak limiter ve fade
peak = np.max(np.abs(mix))
mix = mix / peak * 0.86
fade_in = int(0.6 * SR)
fade_out = int(1.6 * SR)
mix[:fade_in] *= np.linspace(0.0, 1.0, fade_in) ** 1.4
mix[-fade_out:] *= np.linspace(1.0, 0.0, fade_out) ** 1.5
mix = np.tanh(mix * 1.08) / np.tanh(1.08) * 0.9

pcm = np.int16(np.clip(mix, -1.0, 1.0) * 32767.0)
out_path = Path(__file__).resolve().parents[1] / "app" / "src" / "main" / "res" / "raw" / "demo_gece_yolu.wav"
out_path.parent.mkdir(parents=True, exist_ok=True)
with wave.open(str(out_path), "wb") as wf:
    wf.setnchannels(1)
    wf.setsampwidth(2)
    wf.setframerate(SR)
    wf.writeframes(pcm.tobytes())
print(f"Wrote {out_path} ({out_path.stat().st_size / 1024:.0f} KB, {DURATION:.1f}s)")
