"""既存の OGG パックを、端末で速く読める zlib PCM (.pak) に作り直す。"""
import json
import zlib
from pathlib import Path

import numpy as np

from build import OUT, SR, decode, encode

mf = json.loads((OUT / "manifest.json").read_text(encoding="utf-8"))
for name, defn in mf["instruments"].items():
    old = OUT / defn["pack"]
    if not old.exists():
        raise SystemExit(f"missing {old}")
    x = decode(old)
    # マニフェストの total とデコード結果がずれることがあるので、マニフェストに合わせる
    want = defn["total"]
    if len(x) < want:
        x = np.pad(x, (0, want - len(x)))
    else:
        x = x[:want]
    pak = f"{name}.pak"
    encode(x, OUT / pak)
    defn["pack"] = pak
    print(f"{name}: {old.stat().st_size / 1e6:.1f} MB ogg -> {(OUT / pak).stat().st_size / 1e6:.1f} MB pak")
    if old.suffix == ".ogg":
        old.unlink()

drums = mf["drums"]
old = OUT / drums["pack"]
x = decode(old)
want = drums["total"]
x = np.pad(x, (0, max(0, want - len(x))))[:want]
encode(x, OUT / "drums.pak")
drums["pack"] = "drums.pak"
print(f"drums: {old.stat().st_size / 1e6:.1f} MB -> {(OUT / 'drums.pak').stat().st_size / 1e6:.1f} MB")
if old.suffix == ".ogg":
    old.unlink()

(OUT / "manifest.json").write_text(json.dumps(mf, ensure_ascii=False, indent=1), encoding="utf-8")
total = sum(f.stat().st_size for f in OUT.glob("*.pak"))
print(f"total {total / 1e6:.1f} MB")
