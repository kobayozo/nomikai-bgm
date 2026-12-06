"""サンプル素材のリポジトリにあるファイル名を一覧する (素材選びの下調べ用)。"""
import json
import re
import subprocess
import sys

sys.stdout.reconfigure(encoding="utf-8")


def tree(repo):
    for branch in ("master", "main"):
        r = subprocess.run(
            ["gh", "api", f"repos/{repo}/git/trees/{branch}?recursive=1"],
            capture_output=True, text=True, encoding="utf-8",
        )
        if r.returncode == 0:
            return branch, json.loads(r.stdout)["tree"]
    raise SystemExit(f"cannot read {repo}")


def show(repo, pattern, limit=400):
    branch, items = tree(repo)
    rx = re.compile(pattern)
    files = [t for t in items if t["type"] == "blob" and rx.search(t["path"])]
    print(f"== {repo} ({branch}) {len(files)} files")
    for t in files[:limit]:
        print(f"{t['path']}  {t.get('size', 0) // 1024}KB")


if __name__ == "__main__":
    show(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else ".", int(sys.argv[3]) if len(sys.argv) > 3 else 400)
