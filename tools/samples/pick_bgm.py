"""各雰囲気に合う完成曲を選んで、シームレスループ用の OGG を作る。

既存 tracks.json を読み、指定した style id だけ更新できる。
  python pick_bgm.py              # SEARCH 全件
  python pick_bgm.py wa edm celtic classic reggae rap
"""
import json
import re
import subprocess
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CACHE = Path(r"C:\AI\bgm-samples-src\mixkit")
OUT = ROOT / "app" / "src" / "main" / "assets" / "bgm"
UA = {"User-Agent": "Mozilla/5.0"}

# 雰囲気 id -> (曲名ヒント, Mixkit ジャンルページ, 任意の固定曲ID)
# wa（高級和食）は tools/samples/fetch_wa.py で尺八音源を別取得。
SEARCH = {
    "jazz": ("Beautiful Dream", "jazz", None),
    "lofi": ("Curiosity", "chillout", "480"),
    "house": ("Deep House", "deep-house", None),
    "citypop": ("Pop 05", "lounge", None),
    "rnb": ("Dim The Lights", "chillout", None),
    "bossa": ("Latin Lovers", "bossa-nova", None),
    # wa は tools/samples/fetch_wa_and_bingo_sfx.py で別取得
    # 明るめ差し替えは tools/samples/update_bright_bgm.py
    "edm": ("Infected Mushroom Vibes", "electronic", "136"),
    "celtic": ("Our Journey", "folk", "1073"),
    "classic": ("Skyline", "classical", "601"),
    "reggae": ("My Last Mojito", "reggae", "814"),
    "rap": ("Hip Hop 02", "hip-hop", "738"),
}


def get(url: str) -> str:
    return urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60).read().decode("utf-8", "replace")


def title_near(html: str, tid: str, fallback: str) -> str:
    for m in re.finditer(
        rf'data-audio-player-preview-url-value="https://assets\.mixkit\.co/music/{tid}/{tid}\.mp3"',
        html,
    ):
        after = html[m.end() : m.end() + 1500]
        tm = re.search(r"item-grid-card__title[^>]*>([^<]+)", after)
        if tm:
            return tm.group(1).strip().replace("&#39;", "'")
    return fallback


def find_track(title_hint: str, genre: str, fixed_id: str | None):
    html = get(f"https://mixkit.co/free-stock-music/{genre}/")
    if fixed_id:
        url = f"https://assets.mixkit.co/music/{fixed_id}/{fixed_id}.mp3"
        return fixed_id, title_near(html, fixed_id, title_hint), url
    for m in re.finditer(r"https://assets\.mixkit\.co/music/(\d+)/\1\.mp3", html):
        tid = m.group(1)
        start = max(0, m.start() - 2500)
        chunk = html[start : m.end() + 200]
        if title_hint.lower() in chunk.lower() or title_hint.replace(" ", "-").lower() in chunk.lower():
            titles = re.findall(r"<h[23][^>]*>([^<]+)</h[23]>", chunk)
            title = titles[-1].strip() if titles else title_hint
            return tid, title, f"https://assets.mixkit.co/music/{tid}/{tid}.mp3"
    m = re.search(r"https://assets\.mixkit\.co/music/(\d+)/\1\.mp3", html)
    if not m:
        raise SystemExit(f"no tracks in {genre}")
    tid = m.group(1)
    return tid, title_hint, f"https://assets.mixkit.co/music/{tid}/{tid}.mp3"


def download(url: str, dst: Path, force: bool = False):
    dst.parent.mkdir(parents=True, exist_ok=True)
    if not force and dst.exists() and dst.stat().st_size > 10000:
        return
    data = urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=120).read()
    dst.write_bytes(data)


def make_loop(src: Path, dst: Path, crossfade=3.5):
    """頭と尻をクロスフェードして無限ループしやすい OGG にする。"""
    dst.parent.mkdir(parents=True, exist_ok=True)
    probe = subprocess.run(
        ["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "default=nw=1:nk=1", str(src)],
        capture_output=True, text=True, check=True,
    )
    dur = float(probe.stdout.strip())
    cf = min(crossfade, max(1.5, dur * 0.06))
    subprocess.run(
        [
            "ffmpeg", "-y", "-v", "error",
            "-i", str(src), "-i", str(src),
            "-filter_complex",
            f"[0:a][1:a]acrossfade=d={cf}:c1=tri:c2=tri,atrim=0:{dur:.3f},asetpts=PTS-STARTPTS,"
            f"loudnorm=I=-18:TP=-1.5:LRA=11[a]",
            "-map", "[a]", "-c:a", "libvorbis", "-q:a", "6", str(dst),
        ],
        check=True,
    )


def main():
    only = set(sys.argv[1:]) if len(sys.argv) > 1 else set(SEARCH)
    meta_path = OUT / "tracks.json"
    meta = json.loads(meta_path.read_text(encoding="utf-8")) if meta_path.exists() else {}
    OUT.mkdir(parents=True, exist_ok=True)
    for style_id, (hint, genre, fixed) in SEARCH.items():
        if style_id not in only:
            continue
        tid, title, url = find_track(hint, genre, fixed)
        raw = CACHE / f"{tid}.mp3"
        print(f"{style_id}: {title} ({tid})")
        download(url, raw, force=True)
        ogg = OUT / f"{style_id}.ogg"
        make_loop(raw, ogg)
        entry = {"title": title, "source": "Mixkit", "id": tid, "url": url}
        meta[style_id] = entry
        print(f"  -> {ogg} {ogg.stat().st_size / 1e6:.1f} MB")
    meta_path.write_text(json.dumps(meta, ensure_ascii=False, indent=2), encoding="utf-8")
    print("updated", ", ".join(sorted(only & set(SEARCH))))


if __name__ == "__main__":
    main()
