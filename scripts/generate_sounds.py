#!/usr/bin/env python3
"""
Generates 18 realistic procedural combat, wound-impact, arterial-throat, bone-shatter,
NPC pain, knife, and weapon-inspect audio files and converts them to Minecraft Ogg Vorbis (.ogg).
Uses ONLY Python standard library + ffmpeg (preinstalled on GitHub Actions ubuntu-latest).
"""
import math
import os
import random
import shutil
import struct
import subprocess
import sys
import wave
from pathlib import Path

SR = 44100
OUT_DIR = Path("src/main/resources/assets/bodycammod/sounds")
TMP_DIR = Path("build/tmp_wavs")

def clamp16(x):
    if x > 1.0:
        return 32767
    if x < -1.0:
        return -32767
    return int(x * 32767.0)

def write_wav(path, samples):
    path.parent.mkdir(parents=True, exist_ok=True)
    peak = max((abs(s) for s in samples), default=1.0)
    if peak < 1e-6:
        peak = 1.0
    scale = 0.90 / peak
    with wave.open(str(path), "w") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        frames = bytearray()
        for s in samples:
            frames += struct.pack("<h", clamp16(s * scale))
        wf.writeframes(frames)

def lowpass(samples, cutoff_hz):
    rc = 1.0 / (2.0 * math.pi * cutoff_hz)
    dt = 1.0 / SR
    a = dt / (rc + dt)
    out = [0.0] * len(samples)
    y = 0.0
    for i, x in enumerate(samples):
        y = y + a * (x - y)
        out[i] = y
    return out

def bandpass(samples, f0, q=2.5):
    w0 = 2.0 * math.pi * f0 / SR
    alpha = math.sin(w0) / (2.0 * q)
    b0 = alpha
    b2 = -alpha
    a0 = 1.0 + alpha
    a1 = -2.0 * math.cos(w0)
    a2 = 1.0 - alpha
    b0 /= a0; b2 /= a0; a1 /= a0; a2 /= a0
    out = [0.0] * len(samples)
    x1 = x2 = y1 = y2 = 0.0
    for i, x0 in enumerate(samples):
        y0 = b0 * x0 + b2 * x2 - a1 * y1 - a2 * y2
        out[i] = y0
        x2, x1 = x1, x0
        y2, y1 = y1, y0
    return out

def synth_hit_flesh(seed):
    rng = random.Random(100 + seed)
    n = int(SR * 0.24)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    wet_bp = bandpass(noise, 1120 + seed * 150, q=1.8)
    slap_bp = bandpass(noise, 2400 + seed * 170, q=1.3)
    raw = [0.0] * n
    for i in range(n):
        t = i / SR
        freq = 46.0 + 110.0 * math.exp(-t * 36.0)
        thump = math.sin(2.0 * math.pi * freq * t) * math.exp(-t * 23.0) * 1.15
        wet = wet_bp[i] * math.exp(-t * 29.0) * 1.45
        snap = slap_bp[i] * math.exp(-t * 82.0) * 0.95
        raw[i] = thump + wet + snap
    return lowpass(raw, 5600)

def synth_hit_headshot(seed):
    rng = random.Random(200 + seed)
    n = int(SR * 0.30)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    crack = bandpass(noise, 3250 + seed * 220, q=1.2)
    crunch = bandpass(noise, 1420, q=2.0)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        ping = math.sin(2.0 * math.pi * (810 + seed * 65) * t) * math.exp(-t * 31.0) * 0.55
        thud = math.sin(2.0 * math.pi * (92 + 145 * math.exp(-t * 44)) * t) * math.exp(-t * 25.0) * 0.9
        c1 = crack[i] * math.exp(-t * 54.0) * 2.2
        c2 = crunch[i] * math.exp(-((t - 0.024) * 40.0) ** 2) * 1.35
        out[i] = ping + thud + c1 + c2
    return out

def synth_hit_throat(seed):
    rng = random.Random(300 + seed)
    n = int(SR * 0.65)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    spray = bandpass(noise, 2650 + seed * 190, q=1.4)
    gurgle = bandpass(noise, 660 + seed * 75, q=3.2)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        punct = math.sin(2.0 * math.pi * (120 * math.exp(-t * 30) + 52) * t) * math.exp(-t * 34.0) * 0.85
        pulse = 0.55 + 0.45 * math.sin(2.0 * math.pi * 11.5 * t)
        env = math.sin(min(1.0, t / 0.04) * math.pi * 0.5) * math.exp(-t * 3.2)
        jet = spray[i] * pulse * env * 1.4
        bub = gurgle[i] * (0.5 + 0.5 * math.sin(2.0 * math.pi * 19.0 * t)) * env * 1.3
        out[i] = punct + jet + bub
    return lowpass(out, 6200)

def synth_hit_bone_shatter(seed):
    rng = random.Random(400 + seed)
    n = int(SR * 0.44)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    snap_hi = bandpass(noise, 2950 + seed * 240, q=2.2)
    snap_mid = bandpass(noise, 1320, q=2.5)
    out = [0.0] * n
    snaps = [0.004, 0.021, 0.046, 0.082, 0.122]
    for i in range(n):
        t = i / SR
        heavy = math.sin(2.0 * math.pi * (50 + 135 * math.exp(-t * 27)) * t) * math.exp(-t * 17.0) * 1.15
        cracks = 0.0
        for idx, st in enumerate(snaps):
            dt = t - st
            if dt >= 0:
                cracks += (snap_hi[i] * 1.9 + snap_mid[i] * 1.25) * math.exp(-dt * (92.0 - idx * 10.0)) * (1.0 - idx * 0.12)
        out[i] = heavy + cracks
    return out

def synth_npc_pain(heavy, seed):
    rng = random.Random(500 + seed + (20 if heavy else 0))
    dur = 0.48 if heavy else 0.28
    n = int(SR * dur)
    src = [0.0] * n
    f0_start = (114.0 if heavy else 142.0) + seed * 6.0
    f0_end = (70.0 if heavy else 96.0) + seed * 4.0
    phase = 0.0
    for i in range(n):
        t = i / SR
        f0 = f0_start + (f0_end - f0_start) * (t / dur)
        phase += 2.0 * math.pi * f0 / SR
        glottal = (math.sin(phase) + 0.52 * math.sin(2 * phase) + 0.30 * math.sin(3 * phase) + 0.18 * math.sin(4 * phase))
        breath = rng.uniform(-0.35, 0.35)
        env = math.sin(min(1.0, t / 0.035) * math.pi * 0.5) * math.exp(-t * (4.0 if heavy else 7.2))
        src[i] = (glottal * 0.78 + breath) * env
    f1 = bandpass(src, 590 if heavy else 680, q=4.0)
    f2 = bandpass(src, 1100 if heavy else 1280, q=5.0)
    return [f1[i] * 1.15 + f2[i] * 0.65 for i in range(n)]

def synth_knife_swing(seed):
    rng = random.Random(600 + seed)
    n = int(SR * 0.22)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    whoosh = bandpass(noise, 1180 + seed * 200, q=1.6)
    shing = bandpass(noise, 4600, q=5.5)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        env = math.sin(math.pi * (t / 0.22)) ** 1.4
        out[i] = whoosh[i] * env * 1.25 + shing[i] * env * 0.45
    return out

def synth_knife_stab(throat):
    rng = random.Random(710 if throat else 700)
    n = int(SR * (0.42 if throat else 0.28))
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    slice_hi = bandpass(noise, 2750, q=1.8)
    wet_lo = bandpass(noise, 760, q=2.2)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        thud = math.sin(2.0 * math.pi * (62 + 95 * math.exp(-t * 32)) * t) * math.exp(-t * 24) * 1.0
        env = math.exp(-t * (7.5 if throat else 15.5))
        out[i] = thud + slice_hi[i] * env * 1.55 + wet_lo[i] * env * 1.35
    return lowpass(out, 6000)

def synth_knife_inspect():
    rng = random.Random(800)
    n = int(SR * 0.68)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    ring_hi = bandpass(noise, 4200, q=8.0)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        v = 0.0
        for st, f in [(0.04, 3420.0), (0.38, 4150.0)]:
            dt = t - st
            if dt >= 0:
                v += (math.sin(2.0 * math.pi * f * dt) * 0.45
                      + math.sin(2.0 * math.pi * (f * 1.49) * dt) * 0.25
                      + ring_hi[i] * 0.8) * math.exp(-dt * 18.0)
        out[i] = v
    return out

def synth_gun_inspect():
    rng = random.Random(900)
    n = int(SR * 0.78)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    clack = bandpass(noise, 2150, q=3.2)
    slide = bandpass(noise, 3600, q=4.0)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        v = 0.0
        for st, amp, dec in [(0.06, 1.1, 70.0), (0.30, 0.85, 45.0), (0.56, 1.35, 65.0)]:
            dt = t - st
            if dt >= 0:
                v += (clack[i] * 1.3 + slide[i] * 0.9 + math.sin(2.0 * math.pi * 620 * dt) * 0.25) * math.exp(-dt * dec) * amp
        out[i] = v
    return out


def synth_att_equip(kind):
    rng = random.Random(950 + hash(kind) % 100)
    if kind == "muzzle":
        # Realistic threaded suppressor screw-on + final lock click!
        n = int(SR * 0.58)
        noise = [rng.uniform(-1, 1) for _ in range(n)]
        thread = bandpass(noise, 2600, q=5.0)
        lock = bandpass(noise, 3900, q=3.5)
        out = [0.0] * n
        for i in range(n):
            t = i / SR
            scr = thread[i] * (0.55 + 0.45 * math.sin(2.0 * math.pi * 16.0 * t)) * (1.0 if t < 0.42 else 0.0) * 0.9
            clk = lock[i] * math.exp(-((t - 0.45) * 65.0) ** 2) * 1.9 if t > 0.40 else 0.0
            out[i] = scr + clk
        return out
    elif kind == "optic":
        # Crisp Picatinny rail slide + metallic clamp snap!
        n = int(SR * 0.36)
        noise = [rng.uniform(-1, 1) for _ in range(n)]
        slide = bandpass(noise, 3200, q=4.0)
        snap = bandpass(noise, 4400, q=2.8)
        out = [0.0] * n
        for i in range(n):
            t = i / SR
            s1 = slide[i] * math.exp(-t * 14.0) * 0.85
            s2 = (snap[i] * 1.8 + math.sin(2.0 * math.pi * 1450 * max(0.0, t - 0.18)) * 0.35) * math.exp(-((t - 0.19) * 85.0) ** 2)
            out[i] = s1 + s2
        return out
    elif kind == "grip":
        # Polymer & steel latch lock!
        n = int(SR * 0.32)
        noise = [rng.uniform(-1, 1) for _ in range(n)]
        clack = bandpass(noise, 1850, q=2.6)
        out = [0.0] * n
        for i in range(n):
            t = i / SR
            v = clack[i] * math.exp(-((t - 0.06) * 55.0) ** 2) * 1.2 + clack[i] * math.exp(-((t - 0.18) * 75.0) ** 2) * 1.7
            out[i] = v
        return out
    else:
        # Detach latch pop + quick slide off
        n = int(SR * 0.30)
        noise = [rng.uniform(-1, 1) for _ in range(n)]
        pop = bandpass(noise, 2400, q=3.0)
        out = [0.0] * n
        for i in range(n):
            t = i / SR
            out[i] = pop[i] * (math.exp(-((t - 0.04) * 70.0) ** 2) * 1.6 + math.exp(-t * 12.0) * 0.65)
        return out

def synth_ragdoll_thud(seed):
    rng = random.Random(1000 + seed)
    n = int(SR * 0.32)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    gear = bandpass(noise, 950 + seed * 140, q=1.5)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        freq = 36.0 + 78.0 * math.exp(-t * 28.0)
        body = math.sin(2.0 * math.pi * freq * t) * math.exp(-t * 16.0) * 1.4
        rattle = gear[i] * math.exp(-t * 22.0) * 0.9
        out[i] = body + rattle
    return lowpass(out, 2400)


def synth_grenade_pin():
    rng = random.Random(1100)
    n = int(SR * 0.36)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    ring = bandpass(noise, 4600, q=6.0)
    clink = bandpass(noise, 2900, q=3.5)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        pull = (ring[i] * 1.4 + math.sin(2.0 * math.pi * 3850 * t) * 0.35) * math.exp(-((t - 0.05) * 42.0) ** 2)
        pop = (clink[i] * 1.8 + math.sin(2.0 * math.pi * 1650 * max(0.0, t - 0.21)) * 0.3) * math.exp(-((t - 0.22) * 75.0) ** 2)
        out[i] = pull + pop
    return out

def synth_grenade_bounce(seed):
    rng = random.Random(1150 + seed)
    n = int(SR * 0.22)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    clink = bandpass(noise, 2400 + seed * 320, q=5.0)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        f = 1280.0 + seed * 140.0
        ping = (math.sin(2.0 * math.pi * f * t) * 0.5 + math.sin(2.0 * math.pi * f * 1.63 * t) * 0.35) * math.exp(-t * 36.0)
        thud = math.sin(2.0 * math.pi * 165.0 * t) * math.exp(-t * 48.0) * 0.5
        out[i] = ping + thud + clink[i] * math.exp(-t * 42.0) * 1.1
    return out

def synth_grenade_explode(seed):
    rng = random.Random(1200 + seed)
    n = int(SR * 1.35)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    boom_lo = lowpass(noise, 280)
    crack_hi = bandpass(noise, 2200 + seed * 240, q=1.1)
    shrapnel = bandpass(noise, 4200, q=2.0)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        sub = math.sin(2.0 * math.pi * (34.0 + 95.0 * math.exp(-t * 14.0)) * t) * math.exp(-t * 3.8) * 1.6
        shock = crack_hi[i] * math.exp(-t * 18.0) * 2.1
        rumble = boom_lo[i] * math.exp(-t * 2.4) * 2.4
        debris = shrapnel[i] * math.exp(-t * 5.2) * (0.4 + 0.6 * abs(math.sin(2.0 * math.pi * 17.0 * t))) * 0.8
        out[i] = sub + shock + rumble + debris
    return out

def synth_flashbang():
    rng = random.Random(1250)
    n = int(SR * 1.85)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    blast = bandpass(noise, 3400, q=0.9)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        crack = (blast[i] * 2.6 + math.sin(2.0 * math.pi * 110.0 * t) * 1.1) * math.exp(-t * 22.0)
        # Authentic high-pitched flashbang ear-ringing tinnitus fade-out!
        ring_env = math.sin(min(1.0, t / 0.05) * math.pi * 0.5) * math.exp(-t * 1.35)
        tinnitus = (math.sin(2.0 * math.pi * 4180.0 * t) * 0.38 + math.sin(2.0 * math.pi * 4215.0 * t) * 0.14) * ring_env
        out[i] = crack + tinnitus
    return out

def synth_smoke_hiss():
    rng = random.Random(1300)
    n = int(SR * 1.25)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    hiss = bandpass(noise, 3100, q=1.3)
    out = [0.0] * n
    for i in range(n):
        t = i / SR
        env = math.sin(min(1.0, t / 0.12) * math.pi * 0.5) * math.exp(-t * 0.9)
        pop = math.sin(2.0 * math.pi * 240.0 * t) * math.exp(-t * 35.0) * 0.9
        out[i] = pop + hiss[i] * env * 1.3
    return out

def synth_dismember_rip(seed):
    rng = random.Random(1350 + seed)
    n = int(SR * 0.52)
    noise = [rng.uniform(-1, 1) for _ in range(n)]
    wet = bandpass(noise, 1050 + seed * 140, q=1.6)
    snap = bandpass(noise, 3100, q=2.2)
    out = [0.0] * n
    snaps = [0.01, 0.045, 0.095, 0.14]
    for i in range(n):
        t = i / SR
        tear = wet[i] * math.exp(-t * 6.5) * 1.7
        heavy = math.sin(2.0 * math.pi * (44.0 + 90.0 * math.exp(-t * 22.0)) * t) * math.exp(-t * 14.0) * 1.1
        cr = 0.0
        for st in snaps:
            dt = t - st
            if dt >= 0:
                cr += snap[i] * math.exp(-dt * 85.0) * 1.9
        out[i] = tear + heavy + cr
    return lowpass(out, 5800)

def main():
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg:
        print("ERROR: ffmpeg not found in PATH!", file=sys.stderr)
        sys.exit(1)

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    TMP_DIR.mkdir(parents=True, exist_ok=True)

    bank = {
        "hit_flesh_1": synth_hit_flesh(1),
        "hit_flesh_2": synth_hit_flesh(2),
        "hit_flesh_3": synth_hit_flesh(3),
        "hit_headshot_1": synth_hit_headshot(1),
        "hit_headshot_2": synth_hit_headshot(2),
        "hit_throat_1": synth_hit_throat(1),
        "hit_throat_2": synth_hit_throat(2),
        "hit_bone_shatter_1": synth_hit_bone_shatter(1),
        "hit_bone_shatter_2": synth_hit_bone_shatter(2),
        "npc_pain_light_1": synth_npc_pain(False, 1),
        "npc_pain_light_2": synth_npc_pain(False, 2),
        "npc_pain_heavy_1": synth_npc_pain(True, 1),
        "npc_pain_heavy_2": synth_npc_pain(True, 2),
        "knife_swing_1": synth_knife_swing(1),
        "knife_swing_2": synth_knife_swing(2),
        "knife_stab_flesh": synth_knife_stab(False),
        "knife_stab_throat": synth_knife_stab(True),
        "knife_inspect": synth_knife_inspect(),
        "gun_inspect_check": synth_gun_inspect(),
        "att_equip_optic": synth_att_equip("optic"),
        "att_equip_muzzle": synth_att_equip("muzzle"),
        "att_equip_grip": synth_att_equip("grip"),
        "att_detach": synth_att_equip("detach"),
        "ragdoll_thud_1": synth_ragdoll_thud(1),
        "ragdoll_thud_2": synth_ragdoll_thud(2),
        "grenade_pin": synth_grenade_pin(),
        "grenade_bounce_1": synth_grenade_bounce(1),
        "grenade_bounce_2": synth_grenade_bounce(2),
        "grenade_explode_1": synth_grenade_explode(1),
        "grenade_explode_2": synth_grenade_explode(2),
        "flashbang_bang": synth_flashbang(),
        "smoke_hiss": synth_smoke_hiss(),
        "dismember_rip_1": synth_dismember_rip(1),
        "dismember_rip_2": synth_dismember_rip(2),
    }

    for name, samples in bank.items():
        wav_path = TMP_DIR / f"{name}.wav"
        ogg_path = OUT_DIR / f"{name}.ogg"
        write_wav(wav_path, samples)
        subprocess.run(
            [ffmpeg, "-y", "-loglevel", "error", "-i", str(wav_path),
             "-c:a", "libvorbis", "-q:a", "4", "-ac", "1", "-ar", "44100", str(ogg_path)],
            check=True
        )
        print(f"Generated {ogg_path} ({ogg_path.stat().st_size} bytes)")

    shutil.rmtree(TMP_DIR)
    print(f"Successfully generated {len(bank)} realistic Ogg Vorbis combat sounds!")

if __name__ == "__main__":
    main()
