#!/usr/bin/env python3
"""
Generate 100% original offline assets for GBA Studio 3D v1.2:
1. app/src/main/assets/db/pinyin_cjk.txt (CJK Unified Ideographs U+4E00..U+9FFF via macOS CFStringTransform)
2. app/src/main/res/raw/sfx_*.wav (5 procedural retro-modern 16-bit 44.1kHz mono WAV UI SFX)
"""
import math
import os
import re
import struct
import subprocess
import wave

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
PINYIN_OUT = os.path.join(ROOT, "app", "src", "main", "assets", "db", "pinyin_cjk.txt")
RAW_DIR = os.path.join(ROOT, "app", "src", "main", "res", "raw")
SAMPLE_RATE = 44100


def generate_pinyin_table():
    os.makedirs(os.path.dirname(PINYIN_OUT), exist_ok=True)
    swift_code = r"""
import Foundation

var outLines: [String] = []
outLines.reserveCapacity(21000)

for cp in 0x4E00...0x9FFF {
    guard let scalar = UnicodeScalar(cp) else { continue }
    let ms = NSMutableString(string: String(scalar))
    CFStringTransform(ms, nil, kCFStringTransformMandarinLatin, false)
    CFStringTransform(ms, nil, kCFStringTransformStripDiacritics, false)
    let raw = (ms as String).lowercased()
    var clean = ""
    for ch in raw.unicodeScalars {
        if ch.value >= 97 && ch.value <= 122 {
            clean.unicodeScalars.append(ch)
        }
    }
    if !clean.isEmpty && clean != String(scalar) {
        outLines.append(String(format: "%04X\t%@", cp, clean))
    }
}
print(outLines.joined(separator: "\n"))
"""
    print("Generating CJK pinyin table via macOS CFStringTransform...")
    res = subprocess.check_output(["swift", "-e", swift_code], text=True, timeout=60)
    lines = [ln.strip() for ln in res.splitlines() if "\t" in ln]
    with open(PINYIN_OUT, "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    size_kb = os.path.getsize(PINYIN_OUT) / 1024.0
    print(f"Wrote {len(lines)} CJK pinyin entries to {PINYIN_OUT} ({size_kb:.1f} KB)")


def write_wav(path, samples):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SAMPLE_RATE)
        frames = bytearray()
        for s in samples:
            val = max(-32767, min(32767, int(round(s * 32767.0))))
            frames += struct.pack("<h", val)
        wf.writeframes(bytes(frames))


def soft_triangle(phase):
    # smooth 2-harmonic triangle-sine blend
    return 0.72 * math.sin(phase) + 0.22 * math.sin(2.0 * phase) * 0.5 + 0.08 * math.sin(3.0 * phase)


def env_ad(t, attack, dur):
    if t < 0.0 or t >= dur:
        return 0.0
    if t < attack:
        return t / attack if attack > 0 else 1.0
    rem = (dur - t) / max(1e-5, (dur - attack))
    return rem * rem


def synth_note(dur_s, f_start, f_end, gain=0.45, attack=0.004):
    n = int(SAMPLE_RATE * dur_s)
    out = [0.0] * n
    phase = 0.0
    for i in range(n):
        t = i / SAMPLE_RATE
        frac = t / max(1e-5, dur_s)
        freq = f_start + (f_end - f_start) * frac
        phase += 2.0 * math.pi * freq / SAMPLE_RATE
        out[i] = soft_triangle(phase) * env_ad(t, attack, dur_s) * gain
    return out


def mix_segments(total_dur_s, segments):
    total_n = int(SAMPLE_RATE * total_dur_s)
    buf = [0.0] * total_n
    for start_s, seg in segments:
        idx0 = int(start_s * SAMPLE_RATE)
        for j, val in enumerate(seg):
            if 0 <= idx0 + j < total_n:
                buf[idx0 + j] += val
    # Soft limiter
    return [math.tanh(x * 1.1) * 0.85 for x in buf]


def generate_sfx():
    os.makedirs(RAW_DIR, exist_ok=True)

    # 1. sfx_focus.wav (~38 ms crisp soft wooden tick, 880 -> 520 Hz)
    focus = synth_note(0.038, 880.0, 520.0, gain=0.38, attack=0.002)
    write_wav(os.path.join(RAW_DIR, "sfx_focus.wav"), focus)

    # 2. sfx_confirm.wav (~125 ms warm dual-tone retro chime, C6=1046.5 -> E6=1318.5)
    c6 = synth_note(0.065, 1046.5, 1046.5, gain=0.40, attack=0.003)
    e6 = synth_note(0.090, 1318.5, 1318.5, gain=0.42, attack=0.003)
    confirm = mix_segments(0.125, [(0.0, c6), (0.042, e6)])
    write_wav(os.path.join(RAW_DIR, "sfx_confirm.wav"), confirm)

    # 3. sfx_back.wav (~90 ms gentle descending blip, G5=784 -> D5=587)
    g5 = synth_note(0.050, 784.0, 740.0, gain=0.36, attack=0.002)
    d5 = synth_note(0.065, 587.3, 554.0, gain=0.34, attack=0.002)
    back = mix_segments(0.095, [(0.0, g5), (0.030, d5)])
    write_wav(os.path.join(RAW_DIR, "sfx_back.wav"), back)

    # 4. sfx_cart_insert.wav (~260 ms mechanical cartridge click + warm C5-G5-C6 chime)
    click = synth_note(0.024, 340.0, 110.0, gain=0.55, attack=0.001)
    n1 = synth_note(0.085, 523.25, 523.25, gain=0.36, attack=0.003)   # C5
    n2 = synth_note(0.095, 783.99, 783.99, gain=0.38, attack=0.003)   # G5
    n3 = synth_note(0.150, 1046.50, 1046.50, gain=0.44, attack=0.004) # C6
    cart = mix_segments(0.260, [(0.0, click), (0.035, n1), (0.085, n2), (0.130, n3)])
    write_wav(os.path.join(RAW_DIR, "sfx_cart_insert.wav"), cart)

    # 5. sfx_favorite.wav (~160 ms bright 3-note arpeggio sparkle A5-C#6-E6)
    f1 = synth_note(0.055, 880.0, 880.0, gain=0.34, attack=0.002)
    f2 = synth_note(0.060, 1108.73, 1108.73, gain=0.36, attack=0.002)
    f3 = synth_note(0.095, 1318.51, 1318.51, gain=0.40, attack=0.002)
    fav = mix_segments(0.165, [(0.0, f1), (0.040, f2), (0.080, f3)])
    write_wav(os.path.join(RAW_DIR, "sfx_favorite.wav"), fav)

    total_kb = sum(
        os.path.getsize(os.path.join(RAW_DIR, name))
        for name in ("sfx_focus.wav", "sfx_confirm.wav", "sfx_back.wav", "sfx_cart_insert.wav", "sfx_favorite.wav")
    ) / 1024.0
    print(f"Generated 5 WAV SFX in {RAW_DIR} (total {total_kb:.1f} KB)")


if __name__ == "__main__":
    generate_pinyin_table()
    generate_sfx()
