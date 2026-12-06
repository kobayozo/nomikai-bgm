"""Pixabay 楽曲ページから MP3 URL を探す。"""
import json
import re
import urllib.request

UA = {"User-Agent": "Mozilla/5.0"}
url = "https://pixabay.com/music/world-drifting-on-the-tide-439164/"
html = urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60).read().decode("utf-8", "replace")
print("len", len(html))
for pat in [
    r"https://cdn\.pixabay\.com/[^\"']+\.mp3",
    r"https://[^\"']+audio[^\"']+\.mp3",
    r"/download/audio/[^\"'?]+",
]:
    found = re.findall(pat, html)
    print(pat, "->", found[:8], "n=", len(found))
m = re.search(r'<script id="__NEXT_DATA__"[^>]*>(.*?)</script>', html)
if m:
    data = json.loads(m.group(1))
    s = json.dumps(data)
    urls = re.findall(r"https://[^\"\\]+\.mp3", s)
    print("next mp3", urls[:15])
    # dump media paths
    paths = re.findall(r"/media/[^\"\\]+", s)
    print("media", paths[:20])
else:
    print("no NEXT_DATA")
    # print snippets with mp3
    for m2 in re.finditer(r".{0,80}mp3.{0,80}", html, re.I):
        print(m2.group(0)[:160])
        print("---")
