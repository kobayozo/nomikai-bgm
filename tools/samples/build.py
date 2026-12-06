"""
アプリに入れる楽器サンプルを作る。

公開されている録音素材 (CC0 など、アプリに同梱してよいもの) から必要な音だけを取り出し、
頭の無音を切り、音程を測り、長さをそろえ、伸ばす楽器にはループ区間を決めて、
app/src/main/assets/inst/ に OGG Vorbis と manifest.json を書き出す。

使い方: python build.py            (全部)
        python build.py piano sax  (指定した楽器だけ作り直す)
"""
import json
import os
import re
import subprocess
import sys
import urllib.parse
import urllib.request
from collections import Counter
from pathlib import Path

import numpy as np
from scipy.signal import lfilter

sys.stdout.reconfigure(encoding="utf-8")

SR = 44100
ROOT = Path(__file__).resolve().parents[2]
CACHE = Path(os.environ.get("BGM_SAMPLE_CACHE", ROOT.parent / "bgm-samples-src"))
OUT = ROOT / "app" / "src" / "main" / "assets" / "inst"
NOTE = {"c": 0, "d": 2, "e": 4, "f": 5, "g": 7, "a": 9, "b": 11}


# ---------------------------------------------------------------- 取得

def tree(repo):
    f = CACHE / "trees" / (repo.replace("/", "__") + ".json")
    if f.exists():
        return json.loads(f.read_text(encoding="utf-8"))
    for branch in ("master", "main"):
        r = subprocess.run(["gh", "api", f"repos/{repo}/git/trees/{branch}?recursive=1"],
                           capture_output=True, text=True, encoding="utf-8")
        if r.returncode == 0:
            paths = [t["path"] for t in json.loads(r.stdout)["tree"] if t["type"] == "blob"]
            data = {"branch": branch, "paths": paths}
            f.parent.mkdir(parents=True, exist_ok=True)
            f.write_text(json.dumps(data), encoding="utf-8")
            return data
    raise SystemExit(f"cannot list {repo}")


def fetch(repo, path):
    t = tree(repo)
    dst = CACHE / repo.replace("/", "__") / path
    if dst.exists() and dst.stat().st_size > 200:
        return dst
    dst.parent.mkdir(parents=True, exist_ok=True)
    q = urllib.parse.quote(path)
    data = urllib.request.urlopen(f"https://raw.githubusercontent.com/{repo}/{t['branch']}/{q}").read()
    if data.startswith(b"version https://git-lfs"):
        data = urllib.request.urlopen(f"https://media.githubusercontent.com/media/{repo}/{t['branch']}/{q}").read()
    dst.write_bytes(data)
    return dst


def find(repo, pattern):
    rx = re.compile(pattern)
    return [p for p in tree(repo)["paths"] if rx.search(p)]


# ---------------------------------------------------------------- 音声処理

def decode(path):
    r = subprocess.run(["ffmpeg", "-v", "error", "-i", str(path), "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"],
                       capture_output=True, check=True)
    return np.frombuffer(r.stdout, dtype=np.float32).astype(np.float64)


def encode(x, dst):
    """
    16bit PCM を zlib で固めた .pak。端末では MediaCodec よりずっと速く展開できる。
    (OGG だとピアノ1本で約12秒かかっていた)
    """
    import zlib
    dst.parent.mkdir(parents=True, exist_ok=True)
    pcm = np.clip(x * 32767.0, -32768, 32767).astype("<i2").tobytes()
    dst.write_bytes(zlib.compress(pcm, 6))


def trim_start(x, rel_db=-45):
    peak = np.max(np.abs(x)) + 1e-12
    thr = peak * 10 ** (rel_db / 20)
    idx = int(np.argmax(np.abs(x) > thr))
    return x[max(0, idx - int(0.002 * SR)):]


def highpass(x, hz):
    # 1次のハイパスで床を伝わる低い雑音を落とす
    a = np.exp(-2 * np.pi * hz / SR)
    return lfilter([a, -a], [1, -a], x)


def fit_length(x, seconds, fade):
    n = int(seconds * SR)
    x = x[:n].copy()
    f = min(int(fade * SR), len(x) // 2)
    if f > 0:
        x[-f:] *= np.cos(np.linspace(0, np.pi / 2, f)) ** 2
    return x


def trim_tail(x, rel_db=-54):
    """聞こえなくなった後ろの部分を切る (メモリ節約)。"""
    block = 1024
    n = len(x) // block
    if n < 4:
        return x
    env = np.sqrt(np.mean(x[:n * block].reshape(n, block) ** 2, axis=1))
    thr = env.max() * 10 ** (rel_db / 20)
    loud = np.where(env > thr)[0]
    end = min(len(x), (loud[-1] + 2) * block)
    y = x[:end].copy()
    f = min(int(0.05 * SR), len(y) // 4)
    y[-f:] *= np.linspace(1, 0, f)
    return y


def pitch(x):
    """YIN で基本周波数を測る。安定した区間 (0.15〜0.55 秒) を使う。"""
    seg = x[int(0.15 * SR):int(0.55 * SR)]
    if len(seg) < 4096:
        seg = x[:min(len(x), 16384)]
    tau_max = SR // 30
    w = min(len(seg) - tau_max - 1, 8192)
    if w < 1024:
        return None
    d = np.array([np.sum((seg[:w] - seg[t:t + w]) ** 2) for t in range(1, tau_max)])
    cmnd = d * np.arange(1, tau_max) / np.maximum(np.cumsum(d), 1e-12)
    below = np.where(cmnd < 0.15)[0]
    if len(below) == 0:
        t = int(np.argmin(cmnd))
    else:
        t = below[0]
        while t + 1 < len(cmnd) and cmnd[t + 1] < cmnd[t]:
            t += 1
    if 0 < t < len(cmnd) - 1:
        a, b, c = cmnd[t - 1], cmnd[t], cmnd[t + 1]
        t = t + 0.5 * (a - c) / (a - 2 * b + c + 1e-12)
    f0 = SR / (t + 1)
    return refine(x, 69 + 12 * np.log2(f0 / 440.0))


def refine(x, midi):
    """
    おおまかな音高の前後半音以内で、スペクトルがいちばん強い周波数を 1 cent 刻みで探す。
    自己相関は倍音の並びが独特な楽器 (ビブラフォンは4倍音が強い、ギターは胴鳴りが強いなど) でぶれるので使わない。
    """
    f0 = 440.0 * 2 ** ((midi - 69) / 12)
    n = 32768 if f0 < 200 else 16384
    seg = x[int(0.1 * SR):int(0.1 * SR) + n]
    if len(seg) < n:
        seg = np.pad(seg, (0, n - len(seg)))
    seg = seg * np.hanning(n)
    cents = np.arange(-50, 50.5, 0.5)
    freqs = f0 * 2 ** (cents / 1200)
    t = np.arange(n) / SR
    # 低い音は基音が弱く分解能も足りないので、倍音 (2〜) の強さも足して決める
    harmonics = max(1, min(6, int(1200 // f0)))
    mags = np.zeros(len(cents))
    for k in range(1, harmonics + 1):
        mags += np.abs(np.exp(-2j * np.pi * np.outer(freqs * k, t)) @ seg)
    return midi + cents[int(np.argmax(mags))] / 100


def loop_points(x, start, end):
    """伸ばす楽器のループ区間。端は振幅の近いゼロ交差に合わせる。"""
    s, e = int(start * len(x)), int(end * len(x))

    def zero(i):
        for k in range(i, min(i + 2000, len(x) - 1)):
            if x[k] <= 0 < x[k + 1]:
                return k + 1
        return i

    return zero(s), zero(e)


def rms(x, sec=0.4):
    seg = x[:int(sec * SR)]
    return float(np.sqrt(np.mean(seg ** 2)) + 1e-12)


# ---------------------------------------------------------------- 名前の解析

def midi_of(name):
    """'C#4' 'Db3' 'bb1' 'Gs3' 'As2' などを MIDI に (C4 = 60)。"""
    m = re.fullmatch(r"([A-Ga-g])([#sb]?)(-?\d)", name)
    if not m:
        raise ValueError(name)
    pc = NOTE[m.group(1).lower()] + {"#": 1, "s": 1, "b": -1, "": 0}[m.group(2)]
    return (int(m.group(3)) + 1) * 12 + pc


# ---------------------------------------------------------------- 楽器の定義

META = "facebookincubator/Meta-open-sound"
VCSL = "sgossner/VCSL"
VIRT = "sfzinstruments/virtuosity_drums"
SWIRLY = "sfzinstruments/karoryfer.swirly-drums"
R808 = "tidalcycles/sounds-tr808-fischer"


def every(items, key, step_semitones):
    """音高順に並べ、step 半音おきに近いものを残す。"""
    items = sorted(items, key=key)
    out, last = [], -99
    for it in items:
        if key(it) - last >= step_semitones:
            out.append(it)
            last = key(it)
    return out


def meta_piano():
    zones = []
    for layer, vel in enumerate(["Vel02", "Vel03"]):
        for m in range(33, 97, 3):
            names = find(META, rf"meta-piano/ogg/INSPiano_{vel}_[A-G]s?\d_01\.ogg$")
            for p in names:
                n = re.search(rf"{vel}_([A-G]s?\d)_", p).group(1)
                if midi_of(n) == m:
                    zones.append((META, p, m, layer))
    return zones


def meta_nylon():
    strings = [("StringLowE", 40, 44), ("StringA", 45, 49), ("StringD", 50, 54), ("StringG", 55, 59),
               ("StringB", 60, 64), ("StringHighE", 65, 83)]
    zones = []
    for layer, vel in enumerate(["Vel01Finger", "Vel02Pick"]):
        for m in range(40, 84, 2):
            s = next(name for name, lo, hi in strings if lo <= m <= hi)
            for p in find(META, rf"meta-nylon-guitar/ogg/INSGuitarNylon_{s}_{vel}_[A-G]s?\d_01\.ogg$"):
                n = re.search(rf"{vel}_([A-G]s?\d)_", p).group(1)
                if midi_of(n) == m:
                    zones.append((META, p, m, layer))
    return zones


def rhodes():
    zones = []
    for layer, v in enumerate(["2", "4"]):
        for p in find("sfzinstruments/jlearman.jRhodes3d", rf"jRhodes3d-mono/A_(\d+)__\w+_{v}\.flac$"):
            m = int(re.search(r"A_(\d+)__", p).group(1))
            zones.append(("sfzinstruments/jlearman.jRhodes3d", p, m, layer))
    return zones


def vcsl_note(rx_note):
    def f(p):
        return midi_of(re.search(rx_note, p.split("/")[-1]).group(1))
    return f


def tenor_sax():
    ps = find(VCSL, r"Tenor Saxophone/Vibrato/BrettTenor_Vib_Main_.*\.wav$")
    key = vcsl_note(r"Main_([A-G]#?\d)_")
    return [(VCSL, p, key(p), 0) for p in ps]


def vibes():
    zones = []
    key = vcsl_note(r"soft_([A-G]#?\d)_")
    for layer, v in enumerate(["v1", "v2"]):
        for p in find(VCSL, rf"Vibraphone/Soft Mallets/Vibes_soft_[A-G]#?\d_{v}_.*\.wav$"):
            zones.append((VCSL, p, key(p), layer))
    return zones


def glock():
    key = vcsl_note(r"glock_\w+?_([A-G]#?\d)_")
    return [(VCSL, p, key(p), 0) for p in find(VCSL, r"Glockenspiel/glock_soft_.*\.wav$")]


def kalimba():
    key = vcsl_note(r"MainSpirit_([A-G]#?\d)_")
    ps = find(VCSL, r"Kalimba, Kenya/.*\.wav$")
    seen, out = set(), []
    for p in sorted(ps):
        m = key(p)
        if m not in seen:
            seen.add(m)
            out.append((VCSL, p, m, 0))
    return out


def dantranh():
    key = vcsl_note(r"^([A-Ga-g]#?\d)_")
    by_note = {}
    for p in find(VCSL, r"Dan Tranh/Normal/.*_(mf|f)_1\.wav$"):
        m = key(p)
        if m not in by_note or "_mf_" in p:
            by_note[m] = p
    return [(VCSL, p, m, 0) for m, p in sorted(by_note.items())]


def flute():
    # nor_{強さ}_{オクターブ}_{音} の並び。音高は測って決める
    return [("sfzinstruments/Ixox.Flute", p, 0, 0) for p in find("sfzinstruments/Ixox.Flute", r"Samples/nor_m_\d_\d\.flac$")]


def upright():
    zones = []
    for layer, v in enumerate(["ma", "fa"]):
        for p in find("sfzinstruments/dsmolken.double-bass", rf"^pizz/pizz_([a-g]b?\d)_{v}\.wav$"):
            n = re.search(r"pizz_([a-g]b?\d)_", p).group(1)
            zones.append(("sfzinstruments/dsmolken.double-bass", p, midi_of(n), layer))
    return zones


def ebass():
    zones = []
    for layer, v in enumerate(["p", "f"]):
        for p in find("sfzinstruments/karoryfer.growlybass", rf"^sustain/([a-g]b?\d)_{v}_rr1\.wav$"):
            n = re.search(r"sustain/([a-g]b?\d)_", p).group(1)
            zones.append(("sfzinstruments/karoryfer.growlybass", p, midi_of(n), layer))
    return zones


def strings():
    # 中高音はバイオリン、低音 (G3 未満) はチェロ。どちらも名前の表記は実音より1オクターブ低い
    repo = "sgossner/VSCO-2-CE"
    zones = []
    for p in find(repo, r"Strings/Violin Section/susVib/VlnEns_susVib_.*_v1\.wav$"):
        zones.append((repo, p, midi_of(re.search(r"susVib_([A-G]#?\d)_", p).group(1)), 0))
    for p in find(repo, r"Strings/Cello Section/susvib/susvib_[A-G]#?\d_v1_1\.wav$"):
        n = midi_of(re.search(r"susvib_([A-G]#?\d)_", p).group(1))
        if n + 12 < 55:
            zones.append((repo, p, n, 0))
    return zones


# name: (zones関数, 長さ秒, フェード秒, ループ(開始比,終了比) or None, ハイパスHz, 名前の音高を信じるか)
INSTRUMENTS = {
    "piano": (meta_piano, 5.0, 1.2, None, 25, True),
    "nylon": (meta_nylon, 4.0, 1.0, None, 50, True),
    "rhodes": (rhodes, 5.0, 1.2, None, 25, True),
    "sax": (tenor_sax, 5.0, 0.4, (0.35, 0.8), 60, False),
    "vibes": (vibes, 5.0, 1.5, None, 60, False),
    "glock": (glock, 3.0, 1.0, None, 200, False),
    "kalimba": (kalimba, 3.0, 1.0, None, 80, False),
    "koto": (dantranh, 4.0, 1.2, None, 60, False),
    "flute": (flute, 5.0, 0.4, (0.35, 0.8), 120, False),
    "upright": (upright, 3.0, 0.6, None, 25, False),
    "ebass": (ebass, 3.0, 0.6, None, 25, False),
    "strings": (strings, 6.0, 0.5, (0.3, 0.85), 50, False),
}

# ドラム: name -> [(repo, 正規表現), ...] (一致したものをすべて使い、ラウンドロビンにする)
DRUMS = {
    "brush_snare": [(SWIRLY, r"^Samples/snare_main/snare_hit_vl(4|7|10)_rr1_top\.wav$")],
    "brush_sweep": [(SWIRLY, r"^Samples/snare_stir/stir_dl(2|3)_rr1\.wav$")],
    "brush_ride": [(SWIRLY, r"^Samples/ride/ride_vl(4|8)_rr1\.wav$")],
    "brush_hat": [(SWIRLY, r"^Samples/hat_tight/hh_tight_vl(5|8)_rr1\.wav$")],
    "kick": [(VIRT, r"Samples/mid/kick/mid_kick_snoff_vl(2|3)_rr1\.flac$")],
    "snare": [(VIRT, r"Samples/mid/snare/mid_snare_center_vl(12|24)\.flac$")],
    "xstick": [(VIRT, r"Samples/mid/snare/mid_snare_crossstick_vl(6|10)\.flac$")],
    "hat": [(VIRT, r"Samples/mid/hh/mid_hh_closed_vl(2|3)_rr1\.flac$")],
    "hat_open": [(VIRT, r"Samples/mid/hh/mid_hh_half_vl2_rr1\.flac$")],
    "ride": [(VIRT, r"Samples/mid/ride/mid_ride_ride_vl2_rr1\.flac$")],
    "lofi_kick": [(VIRT, r"Samples/lofi/kick/lofi_kick_snoff_vl3_rr1\.flac$")],
    "lofi_snare": [(VIRT, r"Samples/lofi/snare/lofi_snare_center_vl(16|26)\.flac$")],
    "lofi_hat": [(VIRT, r"Samples/lofi/hh/lofi_hh_closed_vl(2|3)_rr1\.flac$")],
    "lofi_rim": [(VIRT, r"Samples/lofi/snare/lofi_snare_crossstick_vl8\.flac$")],
    "kick808": [(R808, r"bd8/BD5050\.WAV$")],
    "kick808_long": [(R808, r"bd8/BD2575\.WAV$")],
    "snare808": [(R808, r"sd8/SD2550\.WAV$")],
    "clap808": [(R808, r"cp8/CP\.WAV$")],
    "hat808": [(R808, r"ch8/CH\.WAV$")],
    "ohat808": [(R808, r"oh8/OH10\.WAV$")],
    "rim808": [(R808, r"rs8/RS\.WAV$")],
    "shaker": [(VIRT, r"perc/close/shaker/LShaker_Shake1D_rr[123]_Close\.wav$")],
    "shaker_up": [(VIRT, r"perc/close/shaker/LShaker_Shake1U_rr[123]_Close\.wav$")],
    "cabasa": [(VIRT, r"perc/close/cabasa/Cabasa1_Rub_v[12]_rr1_Close\.wav$")],
    "claves": [(VIRT, r"perc/close/claves/Claves1_Hit_v2_rr1_Close\.wav$")],
    "triangle": [(VIRT, r"perc/close/triangle/Triangle1_Hit_v1_rr1_Close\.wav$")],
    "conga": [(VIRT, r"perc/close/conga/Conga_22_HitN_51_100_rr1_Close\.wav$")],
    "conga_hi": [(VIRT, r"perc/close/conga/Conga_17_HitHM1_71_127_rr1_Close\.wav$")],
    "tambourine": [(VIRT, r"perc/close/tambourine/Tamb1_Shake_rr1_Close\.wav$")],
}
DRUM_LEN = {"brush_sweep": 1.2, "brush_ride": 2.5, "ride": 2.5, "triangle": 2.0, "hat_open": 0.6,
            "ohat808": 0.6, "kick808_long": 1.2}


def build_instrument(name, manifest):
    zones_fn, seconds, fade, loop, hp, trust_names = INSTRUMENTS[name]
    zones = zones_fn()
    if not zones:
        raise SystemExit(f"{name}: no samples found")
    rendered = []
    for repo, path, nominal, layer in zones:
        x = trim_start(highpass(decode(fetch(repo, path)), hp))
        det = pitch(x)
        rendered.append([x, nominal, layer, det, path])
    # 名前のオクターブ表記のずれは、多数決で1つに決める
    if not trust_names:
        offs = Counter(round((det - nom) / 12) * 12 for _, nom, _, det, _ in rendered if det is not None and nom)
        shift = offs.most_common(1)[0][0] if offs else 0
    else:
        shift = 0
    out_zones = []
    pieces = []
    layer_rms = {}
    for i, (x, nom, layer, det, path) in enumerate(rendered):
        if nom:
            root = nom + shift
            # YIN は倍音の強い音で周期を取り違えることがあるので、名前の音高の近くで測り直す。
            # 高すぎる音は周期が数サンプルしかなく測定がぶれるので、名前の音高のまま使う
            near = refine(x, root)
            if abs(near - root) < 0.5 and root < 98:
                root = near
        else:
            if det is None:
                print(f"  ! {path}: pitch not found, skipped")
                continue
            root = det
        x = fit_length(x, seconds, fade)
        if not loop:
            x = trim_tail(x)
        layer_rms.setdefault(layer, []).append(rms(x))
        rendered[i] = [x, root, layer, det, path]
    for layer in layer_rms:
        layer_rms[layer] = float(np.median(layer_rms[layer]))
    loudest = max(layer_rms.values())
    for i, (x, root, layer, det, path) in enumerate(rendered):
        if isinstance(root, int) and root == 0:
            continue
        # 同じ強さの段では音量をそろえ、段どうしの差は元の録音の比を残す
        target = 0.12 * (layer_rms[layer] / loudest) ** 0.7
        g = target / rms(x)
        x = x * g
        peak = np.max(np.abs(x))
        if peak > 0.97:
            x *= 0.97 / peak
        z = {"root": round(float(root), 3), "layer": layer, "len": len(x)}
        if loop:
            ls, le = loop_points(x, *loop)
            z["ls"], z["le"] = ls, le
        out_zones.append(z)
        pieces.append(x)
        print(f"  {name}[{len(pieces) - 1}]  root={root:.2f}  layer={layer}  {path.split('/')[-1]}")
    pack, offsets = concat(pieces)
    for z, off in zip(out_zones, offsets):
        z["off"] = off
    encode(pack, OUT / f"{name}.pak")
    out_zones.sort(key=lambda z: (z["layer"], z["root"]))
    manifest["instruments"][name] = {"pack": f"{name}.pak", "total": len(pack), "zones": out_zones, "layers": len(layer_rms)}


def concat(pieces):
    """
    1つの OGG にまとめる (端末のデコーダはファイルごとの準備に時間がかかるため)。
    境目は無音をはさみ、デコード結果が数サンプルずれても隣の音が混ざらないようにする。
    """
    gap = np.zeros(int(0.05 * SR))
    out, offsets, pos = [], [], 0
    for x in pieces:
        offsets.append(pos)
        out += [x, gap]
        pos += len(x) + len(gap)
    return np.concatenate(out), offsets


def build_drums(manifest):
    """ドラムはすべて1つの OGG にまとめる。sets[name] = [[off, len], ...]"""
    pieces, sets = [], {}
    for name in DRUMS:
        files = [(repo, p) for repo, rx in DRUMS[name] for p in find(repo, rx)]
        if not files:
            raise SystemExit(f"{name}: no samples found")
        sets[name] = []
        for repo, p in files:
            x = trim_start(decode(fetch(repo, p)), -40)
            x = trim_tail(fit_length(x, DRUM_LEN.get(name, 0.9), 0.15), -50)
            x *= 0.9 / (np.max(np.abs(x)) + 1e-12)
            sets[name].append(len(pieces))
            pieces.append(x)
            print(f"  {name}  {p.split('/')[-1]}")
    pack, offsets = concat(pieces)
    encode(pack, OUT / "drums.pak")
    manifest["drums"] = {
        "pack": "drums.pak", "total": len(pack),
        "sets": {name: [[offsets[i], len(pieces[i])] for i in idx] for name, idx in sets.items()},
    }


def main():
    targets = sys.argv[1:]
    mf = OUT / "manifest.json"
    manifest = json.loads(mf.read_text(encoding="utf-8")) if mf.exists() else {"instruments": {}, "drums": {}}
    for name in INSTRUMENTS:
        if not targets or name in targets:
            print(f"== {name}")
            build_instrument(name, manifest)
    if not targets or "drums" in targets:
        print("== drums")
        build_drums(manifest)
    mf.write_text(json.dumps(manifest, ensure_ascii=False, indent=1), encoding="utf-8")
    total = sum(f.stat().st_size for f in OUT.glob("*.pak"))
    print(f"total {total / 1e6:.1f} MB")
    for name, inst in manifest["instruments"].items():
        sec = sum(z["len"] for z in inst["zones"]) / SR
        print(f"  {name:8s} {sec:6.1f} s  = {sec * SR * 2 / 1e6:5.1f} MB in memory")


if __name__ == "__main__":
    main()
