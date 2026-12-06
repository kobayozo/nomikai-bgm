"""パーティ向けビンゴ効果音を合成して res/raw に出力する。"""
import math
import random
import struct
import subprocess
import wave
from pathlib import Path

SR = 44100
RAW = Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "res" / "raw"
RAW.mkdir(parents=True, exist_ok=True)
rnd = random.Random(42)


def write_wav(path: Path, samples: list[float]):
    data = b"".join(
        struct.pack("<h", max(-32767, min(32767, int(s * 32767)))) for s in samples
    )
    with wave.open(str(path), "w") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(data)


def snare_hit(buf: list[float], at: float, vel: float = 1.0, tone: float = 190.0):
    """短いスネア風ヒット。"""
    i0 = int(at * SR)
    n = int(0.09 * SR)
    for i in range(n):
        if i0 + i >= len(buf):
            break
        t = i / SR
        env = math.exp(-t / 0.028) * vel
        body = 0.55 * math.sin(2 * math.pi * tone * t) * math.exp(-t / 0.018)
        noise = (rnd.random() * 2 - 1) * math.exp(-t / 0.035)
        # 簡易ハイパスっぽく差分
        click = (rnd.random() * 2 - 1) * math.exp(-t / 0.004) * 0.35
        buf[i0 + i] += (body + 0.75 * noise + click) * env * 0.55


def make_roll() -> list[float]:
    """加速するスネアドラムロール（約2.8秒）。"""
    dur = 2.85
    n = int(SR * dur)
    buf = [0.0] * n
    t = 0.02
    gap = 0.095
    while t < dur - 0.06:
        # 後半ほど密・強く
        p = t / dur
        vel = 0.55 + 0.55 * p
        snare_hit(buf, t, vel=vel, tone=185 + 25 * p)
        gap = max(0.018, gap * 0.915)
        t += gap
    # 低域のうねりで「盛り上がり」感
    for i in range(n):
        tt = i / SR
        swell = 0.06 * math.sin(2 * math.pi * 2.2 * tt) * (0.3 + 0.7 * (tt / dur))
        buf[i] = max(-1.0, min(1.0, buf[i] + swell))
    # ピーク正規化
    peak = max(abs(x) for x in buf) or 1.0
    return [x / peak * 0.92 for x in buf]


def make_tick() -> list[float]:
    n = int(0.06 * SR)
    buf = [0.0] * n
    snare_hit(buf, 0.0, vel=0.7, tone=210)
    peak = max(abs(x) for x in buf) or 1.0
    return [x / peak * 0.8 for x in buf]


def make_fanfare() -> list[float]:
    """決定時のパーティファンファーレ（上昇アルペジオ＋キラッ）。"""
    dur = 1.15
    n = int(SR * dur)
    buf = [0.0] * n
    notes = [523.25, 659.25, 783.99, 1046.5]  # C5 E5 G5 C6
    starts = [0.0, 0.12, 0.24, 0.36]
    for f0, st in zip(notes, starts):
        for i in range(n):
            tt = i / SR - st
            if tt < 0:
                continue
            env = math.exp(-tt / 0.38) * (1 - math.exp(-tt / 0.01))
            # 少し矩形っぽいブラス感
            s = (
                0.55 * math.sin(2 * math.pi * f0 * tt)
                + 0.22 * math.sin(2 * math.pi * f0 * 2 * tt)
                + 0.12 * math.sin(2 * math.pi * f0 * 3 * tt)
            )
            buf[i] += s * env * 0.55
    # 最後のキラめき（高域ベル）
    for i in range(n):
        tt = i / SR - 0.4
        if tt < 0:
            continue
        env = math.exp(-tt / 0.25)
        buf[i] += 0.18 * math.sin(2 * math.pi * 2093 * tt) * env
        buf[i] += 0.12 * math.sin(2 * math.pi * 2637 * tt) * env
    # 最初に軽いキックで「ドン」
    for i in range(int(0.08 * SR)):
        t = i / SR
        buf[i] += 0.7 * math.sin(2 * math.pi * 90 * t) * math.exp(-t / 0.04)
    peak = max(abs(x) for x in buf) or 1.0
    return [max(-1.0, min(1.0, x / peak * 0.95)) for x in buf]


def to_ogg(name: str, samples: list[float]):
    wav = RAW / f"{name}_tmp.wav"
    ogg = RAW / f"{name}.ogg"
    write_wav(wav, samples)
    subprocess.run(
        ["ffmpeg", "-y", "-v", "error", "-i", str(wav), "-c:a", "libvorbis", "-q:a", "5", str(ogg)],
        check=True,
    )
    wav.unlink(missing_ok=True)
    print(name, ogg.stat().st_size, "bytes")


def main():
    to_ogg("bingo_roll", make_roll())
    to_ogg("bingo_tick", make_tick())
    to_ogg("bingo_ding", make_fanfare())


if __name__ == "__main__":
    main()
