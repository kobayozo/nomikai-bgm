"""和食向け・琴中心の落ち着いたBGMを取得してループOGG化する。"""
import json
import subprocess
import urllib.request
from pathlib import Path

UA = {"User-Agent": "Mozilla/5.0"}
CACHE = Path(r"C:\AI\bgm-samples-src")
OUT = Path(__file__).resolve().parents[2] / "app" / "src" / "main" / "assets" / "bgm"
CACHE.mkdir(parents=True, exist_ok=True)

# OpenGameArt CC0 — 琴＋弦の落ち着いた曲（甲高い尺八ソロを避ける）
TRACK = {
    "title": "RpJian (Koto & Strings)",
    "author": "Tozan",
    "url": "https://opengameart.org/sites/default/files/japnkoto.ogg",
    "page": "https://opengameart.org/content/rpjian",
    "license": "CC0",
}


def get(url: str) -> bytes:
    return urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=120).read()


def duration(path: Path) -> float:
    p = subprocess.run(
        ["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "default=nw=1:nk=1", str(path)],
        capture_output=True, text=True, check=True,
    )
    return float(p.stdout.strip())


def make_loop(src: Path, dst: Path, crossfade=3.5):
    """ループ化し、高域を少し落として店内向けの落ち着きを出す。"""
    dur = duration(src)
    cf = min(crossfade, max(1.5, dur * 0.08))
    filt = (
        f"[0:a][1:a]acrossfade=d={cf:.2f}:c1=tri:c2=tri,"
        f"atrim=0:{dur:.3f},asetpts=PTS-STARTPTS,"
        f"lowpass=f=5200,highpass=f=60,"
        f"loudnorm=I=-20:TP=-1.5:LRA=11[a]"
    )
    subprocess.run(
        [
            "ffmpeg", "-y", "-v", "error",
            "-i", str(src), "-i", str(src),
            "-filter_complex", filt,
            "-map", "[a]", "-c:a", "libvorbis", "-q:a", "6", str(dst),
        ],
        check=True,
    )


def main():
    src = CACHE / "wa_koto.ogg"
    print("download", TRACK["url"])
    src.write_bytes(get(TRACK["url"]))
    print("duration", duration(src), "s")
    dst = OUT / "wa.ogg"
    make_loop(src, dst)
    meta_path = OUT / "tracks.json"
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    meta["wa"] = {
        "title": TRACK["title"],
        "source": "OpenGameArt",
        "author": TRACK["author"],
        "url": TRACK["page"],
        "note": "琴と弦の落ち着いた和風（高級和食店向け）",
        "license": TRACK["license"],
    }
    meta_path.write_text(json.dumps(meta, ensure_ascii=False, indent=2), encoding="utf-8")
    print("wrote", dst, f"{dst.stat().st_size / 1e6:.2f} MB")


if __name__ == "__main__":
    main()
