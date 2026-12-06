"""
和食BGM・ビンゴ効果音を、完成品のロイヤリティフリー音源で差し替える。
（YouTube音源そのものは著作権上使えないため、同系統の店内BGM／パーティ演出に近い完成トラックを使用）
"""
import json
import re
import subprocess
import urllib.request
from pathlib import Path

UA = {
    "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36",
    "Accept": "*/*",
}
ROOT = Path(__file__).resolve().parents[2]
CACHE = Path(r"C:\AI\bgm-samples-src")
BGM = ROOT / "app" / "src" / "main" / "assets" / "bgm"
RAW = ROOT / "app" / "src" / "main" / "res" / "raw"
CACHE.mkdir(parents=True, exist_ok=True)
RAW.mkdir(parents=True, exist_ok=True)


def get(url: str, referer: str | None = None) -> bytes:
    headers = dict(UA)
    if referer:
        headers["Referer"] = referer
    return urllib.request.urlopen(urllib.request.Request(url, headers=headers), timeout=120).read()


def duration(path: Path) -> float:
    p = subprocess.run(
        ["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "default=nw=1:nk=1", str(path)],
        capture_output=True, text=True, check=True,
    )
    return float(p.stdout.strip())


def to_ogg(src: Path, dst: Path, filters: str = "loudnorm=I=-18:TP=-1.5:LRA=11"):
    subprocess.run(
        ["ffmpeg", "-y", "-v", "error", "-i", str(src), "-af", filters, "-c:a", "libvorbis", "-q:a", "6", str(dst)],
        check=True,
    )


def make_loop(src: Path, dst: Path, crossfade=10.0, extra="lowpass=f=7000,highpass=f=45"):
    """頭と尻をクロスフェードし、REPEAT_MODE_ONE で継ぎ目が目立たない OGG を作る。"""
    dur = duration(src)
    cf = min(crossfade, max(6.0, dur * 0.06))
    mid_end = dur - cf
    filt = (
        f"[0:a]{extra},asplit=3[b][e][h];"
        f"[b]atrim={cf:.3f}:{mid_end:.3f},asetpts=PTS-STARTPTS[body];"
        f"[e]atrim={mid_end:.3f},asetpts=PTS-STARTPTS[end];"
        f"[h]atrim=0:{cf:.3f},asetpts=PTS-STARTPTS[head];"
        f"[end][head]acrossfade=d={cf:.2f}:c1=tri:c2=tri[xf];"
        f"[body][xf]concat=n=2:v=0:a=1,loudnorm=I=-20:TP=-1.5:LRA=11[a]"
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


def try_pixabay_onsen() -> Path | None:
    """温泉旅館系の落ち着いた和風店内曲（Pixabay）。取れなければ None。"""
    page = "https://pixabay.com/music/folk-onsen-ryokan-363196/"
    try:
        html = get(page, referer="https://pixabay.com/").decode("utf-8", "replace")
    except Exception as e:
        print("pixabay page failed", e)
        return None
    # CDN / download 候補
    cands = []
    cands += re.findall(r"https://cdn\.pixabay\.com/audio/[0-9/_\-A-Za-z]+\.mp3", html)
    cands += re.findall(r"https://cdn\.pixabay\.com/download/audio/[^\"'?]+", html)
    # __NEXT_DATA__ 内
    m = re.search(r'<script id="__NEXT_DATA__"[^>]*>(.*?)</script>', html)
    if m:
        cands += re.findall(r"https://[^\"\\]+\.mp3", m.group(1))
    cands = list(dict.fromkeys(cands))
    print("pixabay mp3 candidates", cands[:8])
    for u in cands:
        try:
            data = get(u, referer=page)
            if len(data) > 80_000:
                out = CACHE / "wa_onsen_ryokan.mp3"
                out.write_bytes(data)
                print("pixabay ok", u, len(data), "dur", duration(out))
                return out
        except Exception as e:
            print("pixabay skip", u, e)
    return None


def fetch_wa():
    src = try_pixabay_onsen()
    meta_extra = {}
    if src is None:
        # フォールバック: OpenGameArt CC0 — 琴中心の穏やかな曲
        url = "https://opengameart.org/sites/default/files/tyhosigarden3.ogg"
        src = CACHE / "wa_tyhosi_garden3.ogg"
        print("fallback OGA", url)
        src.write_bytes(get(url))
        meta_extra = {
            "title": "Tyhosi Garden 3",
            "source": "OpenGameArt",
            "author": "Tozan",
            "url": "https://opengameart.org/content/tyhosi-garden-3",
            "license": "CC0",
            "note": "琴中心の穏やかな和風（高級和食店内向け）",
        }
    else:
        meta_extra = {
            "title": "Onsen Ryokan",
            "source": "Pixabay",
            "author": "HarumachiMusic",
            "url": "https://pixabay.com/music/folk-onsen-ryokan-363196/",
            "license": "Pixabay Content License",
            "note": "琴・笛の落ち着いた現代和風店内BGM",
        }
    print("wa source duration", duration(src))
    dst = BGM / "wa.ogg"
    make_loop(src, dst)
    meta_path = BGM / "tracks.json"
    meta = json.loads(meta_path.read_text(encoding="utf-8"))
    meta["wa"] = meta_extra
    meta_path.write_text(json.dumps(meta, ensure_ascii=False, indent=2), encoding="utf-8")
    print("wa ->", dst, f"{dst.stat().st_size/1e6:.2f} MB")


def fetch_bingo_sfx():
    """Mixkit の完成ドラムロール＋ファンファーレ／正解トーン。"""
    # Drum Roll (本物のスネアロール)
    roll_wav = CACHE / "mixkit_drum_roll_566.wav"
    roll_wav.write_bytes(get("https://assets.mixkit.co/active_storage/sfx/566/566.wav"))
    print("roll dur", duration(roll_wav))
    # 抽選中に足りるよう、ロールを2回つなげて少し伸ばす
    roll_long = CACHE / "mixkit_drum_roll_long.wav"
    subprocess.run(
        [
            "ffmpeg", "-y", "-v", "error",
            "-i", str(roll_wav), "-i", str(roll_wav),
            "-filter_complex",
            "[0:a][1:a]acrossfade=d=0.15:c1=tri:c2=tri,loudnorm=I=-16:TP=-1.2:LRA=8[a]",
            "-map", "[a]", str(roll_long),
        ],
        check=True,
    )
    to_ogg(roll_long, RAW / "bingo_roll.ogg", "loudnorm=I=-16:TP=-1.2:LRA=8")

    # チック: 短いスネア／インパクトではなくロールの頭を切ったもの
    tick = CACHE / "bingo_tick_snip.wav"
    subprocess.run(
        [
            "ffmpeg", "-y", "-v", "error", "-i", str(roll_wav),
            "-ss", "0.05", "-t", "0.08",
            "-af", "afade=t=out:st=0.05:d=0.03,loudnorm=I=-18:TP=-1.5",
            str(tick),
        ],
        check=True,
    )
    to_ogg(tick, RAW / "bingo_tick.ogg")

    # 決定音: ファンファーレ主体・短め（約1秒）
    fanfare = CACHE / "mixkit_fanfare_722.wav"
    if not fanfare.exists() or fanfare.stat().st_size < 10000:
        fanfare.write_bytes(get("https://assets.mixkit.co/active_storage/sfx/722/722.wav"))
    reveal = CACHE / "bingo_reveal.wav"
    subprocess.run(
        [
            "ffmpeg", "-y", "-v", "error",
            "-i", str(fanfare),
            "-af", "atrim=0:1.05,afade=t=out:st=0.75:d=0.3,loudnorm=I=-16:TP=-1.2:LRA=8",
            str(reveal),
        ],
        check=True,
    )
    to_ogg(reveal, RAW / "bingo_ding.ogg")
    for name in ("bingo_roll", "bingo_tick", "bingo_ding"):
        p = RAW / f"{name}.ogg"
        print(name, p.stat().st_size, "bytes", "dur", duration(p))


def rebuild_bingo_ding_only():
    """ファンファーレ短尺だけ再生成。"""
    fanfare = CACHE / "mixkit_fanfare_722.wav"
    if not fanfare.exists():
        fanfare.write_bytes(get("https://assets.mixkit.co/active_storage/sfx/722/722.wav"))
    reveal = CACHE / "bingo_reveal.wav"
    subprocess.run(
        [
            "ffmpeg", "-y", "-v", "error",
            "-i", str(fanfare),
            "-af", "atrim=0:1.05,afade=t=out:st=0.75:d=0.3,loudnorm=I=-16:TP=-1.2:LRA=8",
            str(reveal),
        ],
        check=True,
    )
    to_ogg(reveal, RAW / "bingo_ding.ogg")
    print("bingo_ding", duration(RAW / "bingo_ding.ogg"), "s")
    credits = BGM / "sfx_credits.txt"
    credits.write_text(
        "Bingo SFX: Mixkit Drum Roll (#566), Successful horns fanfare (#722, short) — Mixkit License\n",
        encoding="utf-8",
    )


def main():
    import sys
    if len(sys.argv) > 1 and sys.argv[1] == "ding":
        rebuild_bingo_ding_only()
        return
    fetch_wa()
    fetch_bingo_sfx()
    credits = BGM / "sfx_credits.txt"
    credits.write_text(
        "Bingo SFX: Mixkit Drum Roll (#566), Successful horns fanfare (#722, short) — Mixkit License\n",
        encoding="utf-8",
    )


if __name__ == "__main__":
    main()
