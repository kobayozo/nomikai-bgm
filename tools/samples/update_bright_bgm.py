"""Lo-Fi / EDM / Celtic / Rap を明るめ・ノリ改善してループOGG化。"""
import json
import subprocess
import urllib.request
from pathlib import Path

UA = {"User-Agent": "Mozilla/5.0"}
ROOT = Path(__file__).resolve().parents[2]
CACHE = Path(r"C:\AI\bgm-samples-src\mixkit")
OUT = ROOT / "app" / "src" / "main" / "assets" / "bgm"

# id -> Mixkit track
TRACKS = {
    # 明るめのチル（眠い Serene View から差し替え）
    "lofi": ("480", "Curiosity", "https://assets.mixkit.co/music/480/480.mp3"),
    # ハード寄りだが明るいドライブ感
    "edm": ("136", "Infected Mushroom Vibes", "https://assets.mixkit.co/music/136/136.mp3"),
    # RPG冒険風のノリのあるフォーク
    "celtic": ("1073", "Our Journey", "https://assets.mixkit.co/music/1073/1073.mp3"),
    # 冒頭割れしにくいヒップホップ
    "rap": ("738", "Hip Hop 02", "https://assets.mixkit.co/music/738/738.mp3"),
}


def download(url: str, dst: Path):
    dst.parent.mkdir(parents=True, exist_ok=True)
    data = urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=120).read()
    dst.write_bytes(data)


def duration(path: Path) -> float:
    p = subprocess.run(
        ["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "default=nw=1:nk=1", str(path)],
        capture_output=True, text=True, check=True,
    )
    return float(p.stdout.strip())


def make_loop(src: Path, dst: Path, crossfade: float = 4.0, brighten: bool = False, soft_start: bool = False):
    """頭尻クロスフェードでループ化。brighten/soft_start はテイスト補正。"""
    dur = duration(src)
    cf = min(crossfade, max(2.0, dur * 0.05))
    mid_end = dur - cf
    tone = "treble=g=2,bass=g=-1," if brighten else ""
    # 冒頭の瞬間ピークを抑える（音割れ対策）
    limit = "alimiter=limit=0.89:attack=5:release=50,"
    start_fade = "afade=t=in:st=0:d=0.08," if soft_start else ""
    filt = (
        f"[0:a]highpass=f=40,lowpass=f=15000,{tone}asplit=3[b][e][h];"
        f"[b]atrim={cf:.3f}:{mid_end:.3f},asetpts=PTS-STARTPTS[body];"
        f"[e]atrim={mid_end:.3f},asetpts=PTS-STARTPTS[end];"
        f"[h]atrim=0:{cf:.3f},asetpts=PTS-STARTPTS[head];"
        f"[end][head]acrossfade=d={cf:.2f}:c1=tri:c2=tri[xf];"
        f"[body][xf]concat=n=2:v=0:a=1,{limit}{start_fade}loudnorm=I=-18:TP=-1.5:LRA=11[a]"
    )
    subprocess.run(
        [
            "ffmpeg", "-y", "-v", "error",
            "-i", str(src),
            "-filter_complex", filt, "-map", "[a]",
            "-c:a", "libvorbis", "-q:a", "5", str(dst),
        ],
        check=True,
    )


def main():
    CACHE.mkdir(parents=True, exist_ok=True)
    OUT.mkdir(parents=True, exist_ok=True)
    meta_path = OUT / "tracks.json"
    meta = json.loads(meta_path.read_text(encoding="utf-8")) if meta_path.exists() else {}
    for style_id, (tid, title, url) in TRACKS.items():
        raw = CACHE / f"{tid}.mp3"
        print(f"{style_id}: {title} ({tid})")
        download(url, raw)
        print("  dur", duration(raw))
        ogg = OUT / f"{style_id}.ogg"
        make_loop(
            raw, ogg,
            crossfade=5.0 if style_id == "celtic" else 3.5,
            brighten=style_id in ("lofi", "edm"),
            soft_start=style_id == "rap",
        )
        meta[style_id] = {"title": title, "source": "Mixkit", "id": tid, "url": url}
        print(f"  -> {ogg} {ogg.stat().st_size / 1e6:.2f} MB")
    meta_path.write_text(json.dumps(meta, ensure_ascii=False, indent=2), encoding="utf-8")
    print("done")


if __name__ == "__main__":
    main()
