#!/usr/bin/env python3
"""
Deterministic 22050 Hz 16-bit mono PCM WAV synthesizer for Meadow Minesweeper:
- 16 cozy storybook SFX in app/src/main/assets/sfx/ peak-normalized to -1.0 dB.
- 2 seamless 16.0s BGM loops in app/src/main/assets/music/ peak-normalized to -6.0 dB.
"""

from __future__ import annotations

import os
import wave
import numpy as np
from scipy import signal

SR = 22050
SFX_PEAK = 10.0 ** (-1.0 / 20.0)   # ~0.8913 (-1.0 dB)
BGM_PEAK = 10.0 ** (-6.0 / 20.0)   # ~0.5012 (-6.0 dB)

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SFX_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sfx")
MUSIC_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "music")


def t_axis(dur_sec: float) -> np.ndarray:
    n = int(round(dur_sec * SR))
    return np.arange(n, dtype=np.float64) / SR


def lowpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="lowpass", output="sos")
    return signal.sosfilt(sos, x)


def bandpass(x: np.ndarray, lo_hz: float, hi_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    lo = max(20.0, min(lo_hz, nyq - 150.0)) / nyq
    hi = max(lo + 0.005, min(hi_hz, nyq - 50.0) / nyq)
    sos = signal.butter(order, [lo, hi], btype="bandpass", output="sos")
    return signal.sosfilt(sos, x)


def sine_sweep(f_start: float, f_end: float, dur_sec: float, exp_curve: bool = True) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f_start * ((f_end / f_start) ** u) if exp_curve else (f_start + (f_end - f_start) * u)
    phase = 2.0 * np.pi * np.cumsum(freq) / SR
    return np.sin(phase)


def exp_decay(n: int, tau_sec: float, attack_sec: float = 0.003) -> np.ndarray:
    t = np.arange(n, dtype=np.float64) / SR
    env = np.exp(-t / max(tau_sec, 1e-4))
    a_n = min(n, max(1, int(round(attack_sec * SR))))
    env[:a_n] *= np.linspace(0.0, 1.0, a_n)
    fade_n = min(n, max(1, int(round(0.008 * SR))))
    env[-fade_n:] *= np.linspace(1.0, 0.0, fade_n)
    return env


def marimba_note(freq: float, dur_sec: float, brightness: float = 0.35) -> np.ndarray:
    t = t_axis(dur_sec)
    n = len(t)
    fundamental = np.sin(2.0 * np.pi * freq * t) * exp_decay(n, dur_sec * 0.42, 0.002)
    overtone4 = np.sin(2.0 * np.pi * (freq * 3.98) * t) * exp_decay(n, min(0.035, dur_sec * 0.15), 0.001)
    octave = np.sin(2.0 * np.pi * (freq * 2.0) * t) * exp_decay(n, dur_sec * 0.25, 0.002)
    return fundamental + brightness * overtone4 + 0.22 * octave


def harp_note(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    n = len(t)
    w = (
        1.0 * np.sin(2.0 * np.pi * freq * t)
        + 0.40 * np.sin(2.0 * np.pi * freq * 2.0 * t)
        + 0.18 * np.sin(2.0 * np.pi * freq * 3.0 * t)
    )
    return w * exp_decay(n, dur_sec * 0.45, 0.004)


def place(buf: np.ndarray, src: np.ndarray, start_sec: float, gain: float = 1.0) -> None:
    idx = int(round(start_sec * SR))
    if idx >= len(buf):
        return
    end = min(len(buf), idx + len(src))
    if end > idx:
        buf[idx:end] += src[: end - idx] * gain


def save_wav(path: str, samples: np.ndarray, target_peak: float) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    peak = float(np.max(np.abs(samples)))
    if peak > 1e-9:
        scaled = samples * (target_peak / peak)
    else:
        scaled = samples
    pcm = np.clip(np.round(scaled * 32767.0), -32767, 32767).astype("<i2")
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def build_sfx() -> None:
    rng = np.random.default_rng(2026)

    # 1. tile_pop.wav (85 ms soft rounded wooden pop)
    pop = sine_sweep(260.0, 520.0, 0.085, exp_curve=True) * exp_decay(int(0.085 * SR), 0.025, 0.002)
    pop += 0.25 * marimba_note(620.0, 0.085, 0.2)[: len(pop)]
    save_wav(os.path.join(SFX_DIR, "tile_pop.wav"), pop, SFX_PEAK)

    # 2..7. bloom_chime_1..6 (C5, D5, E5, G5, A5, C6)
    pentatonic = [523.25, 587.33, 659.25, 783.99, 880.00, 1046.50]
    for i, freq in enumerate(pentatonic, start=1):
        chime = 0.7 * marimba_note(freq, 0.26, 0.22) + 0.45 * harp_note(freq, 0.26)
        save_wav(os.path.join(SFX_DIR, f"bloom_chime_{i}.wav"), chime, SFX_PEAK)

    # 8. flag_place.wav (tactile wooden peg click + bright harmonic, 110 ms)
    n_fp = int(round(0.11 * SR))
    click = bandpass(rng.normal(0.0, 1.0, n_fp), 700.0, 2400.0) * exp_decay(n_fp, 0.012, 0.001)
    peg = marimba_note(440.0, 0.11, 0.45)[:n_fp] + 0.5 * marimba_note(880.0, 0.11, 0.2)[:n_fp]
    save_wav(os.path.join(SFX_DIR, "flag_place.wav"), 0.45 * click + peg, SFX_PEAK)

    # 9. flag_remove.wav (soft reverse wood tap, 90 ms)
    rem = sine_sweep(480.0, 240.0, 0.09, exp_curve=True) * exp_decay(int(round(0.09 * SR)), 0.024, 0.002)
    save_wav(os.path.join(SFX_DIR, "flag_remove.wav"), rem, SFX_PEAK)

    # 10. chord_burst.wav (breezy double-harp pluck + leaf rustle, 280 ms)
    cb = np.zeros(int(round(0.28 * SR)), dtype=np.float64)
    place(cb, harp_note(523.25, 0.20), 0.00, 0.8)
    place(cb, harp_note(659.25, 0.22), 0.035, 0.85)
    place(cb, harp_note(783.99, 0.22), 0.070, 0.9)
    rustle = bandpass(rng.normal(0.0, 1.0, len(cb)), 1800.0, 5200.0) * exp_decay(len(cb), 0.06, 0.01)
    save_wav(os.path.join(SFX_DIR, "chord_burst.wav"), cb + 0.18 * rustle, SFX_PEAK)

    # 11. chord_nudge.wav (gentle muted hollow knock, 95 ms)
    nudge = marimba_note(210.0, 0.095, 0.15) * exp_decay(int(round(0.095 * SR)), 0.028, 0.002)
    nudge = lowpass(nudge, 950.0)
    save_wav(os.path.join(SFX_DIR, "chord_nudge.wav"), nudge, SFX_PEAK)

    # 12. honey_shield.wav (warm golden chime + bubble glissando, 420 ms)
    hs = np.zeros(int(round(0.42 * SR)), dtype=np.float64)
    gliss = sine_sweep(392.0, 987.77, 0.22, exp_curve=True) * exp_decay(int(round(0.22 * SR)), 0.09, 0.005)
    place(hs, gliss, 0.00, 0.65)
    place(hs, harp_note(783.99, 0.30), 0.08, 0.75)
    place(hs, harp_note(1046.50, 0.30), 0.14, 0.85)
    save_wav(os.path.join(SFX_DIR, "honey_shield.wav"), hs, SFX_PEAK)

    # 13. firefly_hint.wav (shimmering bell twinkle, 340 ms)
    fh = np.zeros(int(round(0.34 * SR)), dtype=np.float64)
    place(fh, harp_note(880.0, 0.20), 0.00, 0.7)
    place(fh, harp_note(1174.66, 0.22), 0.06, 0.8)
    place(fh, harp_note(1567.98, 0.22), 0.12, 0.7)
    save_wav(os.path.join(SFX_DIR, "firefly_hint.wav"), fh, SFX_PEAK)

    # 14. bee_wake.wav (comical soft descending buzz + startled bzz-oop, 360 ms)
    bw = np.zeros(int(round(0.36 * SR)), dtype=np.float64)
    t_b = t_axis(0.20)
    buzz = lowpass(np.sin(2.0 * np.pi * (210.0 + 18.0 * np.sin(2.0 * np.pi * 24.0 * t_b)) * t_b)
                   + 0.45 * np.sin(2.0 * np.pi * 420.0 * t_b), 1200.0)
    buzz *= exp_decay(len(t_b), 0.10, 0.005)
    oop = sine_sweep(340.0, 590.0, 0.11, exp_curve=True) * exp_decay(int(round(0.11 * SR)), 0.045, 0.003)
    place(bw, buzz, 0.00, 0.8)
    place(bw, oop, 0.17, 0.75)
    save_wav(os.path.join(SFX_DIR, "bee_wake.wav"), bw, SFX_PEAK)

    # 15. victory_fanfare.wav (cheerful acoustic arpeggio flourish, 1.4 s)
    vf = np.zeros(int(round(1.40 * SR)), dtype=np.float64)
    notes = [(0.00, 523.25), (0.11, 659.25), (0.22, 783.99), (0.34, 1046.50), (0.50, 987.77), (0.64, 1046.50)]
    for st, fq in notes:
        dur = 0.70 if st >= 0.60 else 0.35
        place(vf, 0.6 * marimba_note(fq, dur, 0.25) + 0.5 * harp_note(fq, dur), st, 0.85)
    place(vf, harp_note(523.25, 0.75), 0.64, 0.45)
    place(vf, harp_note(783.99, 0.75), 0.64, 0.45)
    save_wav(os.path.join(SFX_DIR, "victory_fanfare.wav"), vf, SFX_PEAK)

    # 16. ui_click.wav (crisp storybook page-tap, 60 ms)
    uc = marimba_note(740.0, 0.06, 0.3) * exp_decay(int(round(0.06 * SR)), 0.016, 0.001)
    save_wav(os.path.join(SFX_DIR, "ui_click.wav"), uc, SFX_PEAK)


def build_bgm() -> None:
    # Seamless 16.0 s loops (8 bars @ 120 BPM, 2.0s per bar -> 0.5s quarter, 0.25s eighth)
    loop_sec = 16.0
    n_loop = int(round(loop_sec * SR))

    # Day loop: gentle sunlit marimba + soft flute melody in C major pentatonic
    day = np.zeros(n_loop, dtype=np.float64)
    day_melody = [
        (0.0, 523.25), (0.5, 659.25), (1.0, 783.99), (1.5, 659.25),
        (2.0, 587.33), (2.5, 659.25), (3.0, 523.25),
        (4.0, 523.25), (4.5, 659.25), (5.0, 880.00), (5.5, 783.99),
        (6.0, 659.25), (6.5, 587.33), (7.0, 523.25),
        (8.0, 587.33), (8.5, 783.99), (9.0, 880.00), (9.5, 783.99),
        (10.0, 659.25), (10.5, 587.33), (11.0, 523.25),
        (12.0, 659.25), (12.5, 783.99), (13.0, 1046.50), (13.5, 880.00),
        (14.0, 783.99), (14.5, 659.25), (15.0, 587.33),
    ]
    for st, fq in day_melody:
        place(day, marimba_note(fq, 0.45, 0.18), st, 0.65)
    bass_prog = [
        (0.0, 261.63), (2.0, 196.00), (4.0, 220.00), (6.0, 174.61),
        (8.0, 261.63), (10.0, 196.00), (12.0, 174.61), (14.0, 196.00),
    ]
    for st, fq in bass_prog:
        place(day, harp_note(fq, 1.8), st, 0.45)
        place(day, harp_note(fq * 1.5, 1.2), st + 1.0, 0.28)
    day = lowpass(day, 3400.0)
    save_wav(os.path.join(MUSIC_DIR, "meadow_day_loop.wav"), day, BGM_PEAK)

    # Twilight loop: calm celesta + warm pad lullaby
    twi = np.zeros(n_loop, dtype=np.float64)
    twi_melody = [
        (0.0, 440.00), (0.75, 523.25), (1.5, 659.25), (2.5, 587.33),
        (4.0, 440.00), (4.75, 523.25), (5.5, 783.99), (6.5, 659.25),
        (8.0, 523.25), (8.75, 587.33), (9.5, 659.25), (10.5, 523.25),
        (12.0, 392.00), (12.75, 440.00), (13.5, 523.25), (14.5, 440.00),
    ]
    for st, fq in twi_melody:
        place(twi, harp_note(fq, 0.95), st, 0.60)
    pad_prog = [
        (0.0, 220.00), (4.0, 174.61), (8.0, 261.63), (12.0, 196.00),
    ]
    for st, fq in pad_prog:
        t_pad = t_axis(3.8)
        n_pad = len(t_pad)
        env = np.sin(np.pi * np.linspace(0.0, 1.0, n_pad)) ** 1.2
        pad = (np.sin(2.0 * np.pi * fq * t_pad) + 0.35 * np.sin(2.0 * np.pi * (fq * 1.5) * t_pad)) * env
        place(twi, pad, st, 0.35)
    twi = lowpass(twi, 2800.0)
    save_wav(os.path.join(MUSIC_DIR, "meadow_twilight_loop.wav"), twi, BGM_PEAK)


if __name__ == "__main__":
    build_sfx()
    build_bgm()
    print("Generated 16 SFX and 2 BGM WAV files cleanly.")
