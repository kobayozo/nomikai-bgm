"""Mixkit ジャンルページから曲IDとタイトルを列挙する。"""
import re
import urllib.request

UA = {"User-Agent": "Mozilla/5.0"}


def list_tracks(genre: str, limit: int = 40):
    url = f"https://mixkit.co/free-stock-music/{genre}/"
    html = urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60).read().decode("utf-8", "replace")
    seen = set()
    rows = []
    for m in re.finditer(
        r'data-audio-player-preview-url-value="https://assets\.mixkit\.co/music/(\d+)/\1\.mp3"',
        html,
    ):
        tid = m.group(1)
        if tid in seen:
            continue
        seen.add(tid)
        after = html[m.end() : m.end() + 1500]
        tm = re.search(r'item-grid-card__title[^>]*>([^<]+)', after)
        if not tm:
            tm = re.search(r'href="/free-stock-music/[^"]+/?"[^>]*>\s*([^<]+)', after)
        title = tm.group(1).strip() if tm else "?"
        rows.append((tid, title))
        if len(rows) >= limit:
            break
    return rows


if __name__ == "__main__":
    for g in [
        "asian", "traditional", "classical", "reggae", "folk",
        "hard-techno", "techno", "edm", "hip-hop", "world", "ambient", "cinematic",
    ]:
        print("##", g)
        try:
            for tid, title in list_tracks(g, 20):
                print(f"  {tid}: {title}")
        except Exception as e:
            print("  ERR", e)
