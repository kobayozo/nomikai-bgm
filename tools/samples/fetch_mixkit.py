"""Mixkit のページから音源 URL を拾う。"""
import re
import urllib.request

UA = {"User-Agent": "Mozilla/5.0"}


def get(url: str) -> str:
    req = urllib.request.Request(url, headers=UA)
    return urllib.request.urlopen(req, timeout=60).read().decode("utf-8", "replace")


html = get("https://mixkit.co/free-stock-music/jazz/")
urls = sorted(set(re.findall(r"https://assets\.mixkit\.co/music/[^\"'\\s]+", html)))
print("urls", len(urls))
for u in urls[:40]:
    print(u)
slugs = sorted(set(re.findall(r"/free-stock-music/([a-z0-9-]+)/", html)))
print("slugs", slugs[:50])
