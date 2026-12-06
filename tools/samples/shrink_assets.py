"""オフライン軽量用に BGM / SFX を再エンコードする。"""
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BGM = ROOT / "app" / "src" / "main" / "assets" / "bgm"
RAW = ROOT / "app" / "src" / "main" / "res" / "raw"


def size_mb(p: Path) -> float:
    return p.stat().st_size / 1e6


def recompress(src: Path, q: str = "3"):
    tmp = src.with_suffix(".tmp.ogg")
    subprocess.run(
        [
            "ffmpeg", "-y", "-v", "error", "-i", str(src),
            "-af", "loudnorm=I=-19:TP=-1.5:LRA=11",
            "-c:a", "libvorbis", "-q:a", q,
            str(tmp),
        ],
        check=True,
    )
    before = size_mb(src)
    after = size_mb(tmp)
    if after < before * 0.98:
        tmp.replace(src)
        print(f"{src.name}: {before:.2f} -> {after:.2f} MB")
    else:
        tmp.unlink(missing_ok=True)
        print(f"{src.name}: keep {before:.2f} MB")


def main():
    total0 = sum(p.stat().st_size for p in BGM.glob("*.ogg"))
    for p in sorted(BGM.glob("*.ogg")):
        recompress(p, "3")
    for p in sorted(RAW.glob("*.ogg")):
        # ロールは少し残しつつ圧縮
        recompress(p, "2" if p.name == "bingo_roll.ogg" else "3")
    total1 = sum(p.stat().st_size for p in BGM.glob("*.ogg"))
    print(f"BGM total: {total0/1e6:.1f} -> {total1/1e6:.1f} MB")


if __name__ == "__main__":
    main()
