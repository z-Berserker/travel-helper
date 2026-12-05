import argparse
import hashlib
import html
import json
import re
import subprocess
import time
from pathlib import Path
from urllib.parse import quote

from PIL import Image, ImageOps

ROOT = Path(__file__).resolve().parent.parent
COVER_DIR = ROOT / "frontend" / "public" / "covers"
TODO_FILE = ROOT / "dataset" / "china-5a" / "cover-todo.tsv"
PROGRESS_FILE = ROOT / "dataset" / "china-5a" / "cover-progress.json"

BLOCKED = ["699pic.com", "58pic.com", "tukuppt.com", "tuchong.com", "zcool.com.cn",
           "veer.com", "vcg.com", "51yuansu.com", "zz123.com", "nipic.com", "51miz.com",
           "tuwang.com", "photophoto.cn", "shetu66.com", "netbian.com"]
TRUSTED = ["baike.baidu.com", "baike.so.com", "zhihu.com", "ctrip.com", "qunar.com",
           "mafengwo.cn", "ly.com", "tuniu.com", "sina.com.cn", "sohu.com", "163.com",
           "qq.com", "ifeng.com", "xinhuanet.com", "people.com.cn", "thepaper.cn",
           "gov.cn", "com.cn"]


def md5_file(path):
    h = hashlib.md5()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def keywords(name):
    name = name.strip()
    base = re.sub(r"(风景名胜区|旅游度假区|文化旅游区|旅游景区|旅游区|风景区|景区|度假区)$", "", name)
    parts = [name, base]
    for part in re.split(r"[—\-·、/（）()\s]+", base):
        part = part.strip()
        if len(part) >= 2:
            parts.append(part)
    seen = []
    for p in sorted(set(parts), key=len, reverse=True):
        if p and p not in seen:
            seen.append(p)
    return seen


def fetch_so(query):
    url = f"https://image.so.com/j?q={quote(query)}&src=srp&pn=30"
    for attempt in range(2):
        subprocess.run(["curl", "-sS", "-m", "20", "-A", "Mozilla/5.0",
                        "-H", "Accept: application/json",
                        "-e", "https://image.so.com/",
                        "-b", "so-cookie.txt", "-c", "so-cookie.txt",
                        "-o", "so-cover.json", url], check=False)
        try:
            data = json.loads(Path("so-cover.json").read_text(encoding="utf-8", errors="ignore"))
        except Exception:
            time.sleep(3)
            continue
        items = data.get("list", [])
        if not items:
            time.sleep(2)
            continue
        result = []
        for item in items:
            img = item.get("img") or ""
            thumb = item.get("thumb") or ""
            if not img and not thumb:
                continue
            result.append({
                "murl": img,
                "turl": thumb,
                "title": html.unescape(item.get("title") or ""),
                "purl": item.get("link") or "",
            })
        if result:
            return result
        time.sleep(2)
    return []


def fetch_bing(query):
    url = f"https://cn.bing.com/images/search?q={quote(query)}&first=1&count=20&qft=+filterui:photo-photo"
    subprocess.run(["curl", "-sS", "-m", "20", "-A", "Mozilla/5.0",
                    "-o", "bing-cover.html", url], check=False)
    try:
        raw = Path("bing-cover.html").read_text(encoding="utf-8", errors="ignore")
    except Exception:
        return []
    result = []
    for block in re.findall(r'm="(\{&quot;.*?\})"', raw):
        try:
            data = json.loads(html.unescape(block))
        except Exception:
            continue
        if data.get("murl"):
            result.append({
                "murl": data["murl"],
                "turl": data.get("turl", ""),
                "title": data.get("t", ""),
                "purl": data.get("purl", ""),
            })
    return result


def score_item(item, keys):
    title = item.get("title", "")
    purl = item.get("purl", "")
    murl = item.get("murl", "")
    matched = [k for k in keys if k in title]
    if not matched:
        return -1
    score = sum(len(k) for k in matched)
    if any(o in purl for o in ["chimelong.com", "mgk.org.cn", "gov.cn"]):
        score += 25
    if any(t in purl for t in TRUSTED):
        score += 8
    if any(b in purl or b in murl for b in BLOCKED):
        score -= 100
    if any(w in title for w in ["素材", "正版图片", "模板", "矢量", "图库", "壁纸"]):
        score -= 30
    return score


def download_and_save(url, target, used_hashes):
    r = subprocess.run(
        ["curl", "-sS", "-L", "-m", "25", "-A", "Mozilla/5.0",
         "-H", "Referer: https://image.so.com/", "-o", "cover-tmp.img",
         "-w", "%{http_code}|%{content_type}|%{size_download}", url],
        capture_output=True, text=True
    )
    parts = (r.stdout or "").split("|")
    if len(parts) != 3:
        return None
    code, ctype, size_text = parts
    if code != "200" or not ctype.startswith("image/"):
        return None
    try:
        if int(size_text) < 6000:
            return None
    except ValueError:
        return None
    try:
        with Image.open("cover-tmp.img") as img:
            img = ImageOps.exif_transpose(img)
            img = img.convert("RGB")
            img = ImageOps.fit(img, (800, 500), method=Image.LANCZOS)
            img.save(target, "JPEG", quality=82, optimize=True)
    except Exception:
        return None
    digest = md5_file(target)
    if digest in used_hashes:
        target.unlink(missing_ok=True)
        return None
    return digest


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--offset", type=int, default=0)
    parser.add_argument("--limit", type=int, default=40)
    args = parser.parse_args()

    COVER_DIR.mkdir(parents=True, exist_ok=True)
    rows = []
    for line in TODO_FILE.read_text(encoding="utf-8").splitlines():
        parts = line.split("\t")
        if len(parts) == 3 and parts[0].strip().isdigit():
            rows.append((int(parts[0]), parts[1].strip(), parts[2].strip()))

    progress = {}
    if PROGRESS_FILE.exists():
        try:
            progress = json.loads(PROGRESS_FILE.read_text(encoding="utf-8"))
        except Exception:
            progress = {}

    used_hashes = set()
    for f in list(COVER_DIR.glob("*.jpg")) + list(COVER_DIR.glob("*.png")):
        if f.stem.isdigit() and int(f.stem) < 26:
            used_hashes.add(md5_file(f))
    for info in progress.values():
        if info.get("hash"):
            used_hashes.add(info["hash"])

    batch = rows[args.offset:args.offset + args.limit]
    ok = fail = skip = 0
    for aid, name, city in batch:
        target = COVER_DIR / f"{aid}.jpg"
        if target.exists() and target.stat().st_size > 10000:
            skip += 1
            continue
        keys = keywords(name)
        candidates = fetch_so(name)
        time.sleep(1.5)
        scored = []
        seen = set()
        for item in candidates:
            key = item.get("murl") or item.get("turl")
            if not key or key in seen:
                continue
            seen.add(key)
            s = score_item(item, keys)
            if s >= 0:
                scored.append((s, item))
        if not scored:
            for item in fetch_so(f"{city} {name}"):
                key = item.get("murl") or item.get("turl")
                if not key or key in seen:
                    continue
                seen.add(key)
                s = score_item(item, keys)
                if s >= 0:
                    scored.append((s, item))
            time.sleep(1.5)
        if not scored:
            for item in fetch_bing(f"{name} 景点"):
                key = item.get("murl") or item.get("turl")
                if not key or key in seen:
                    continue
                seen.add(key)
                s = score_item(item, keys)
                if s >= 0:
                    scored.append((s, item))
        scored.sort(key=lambda x: x[0], reverse=True)

        saved = None
        for s, item in scored[:10]:
            for url in [item.get("turl"), item.get("murl")]:
                if not url:
                    continue
                digest = download_and_save(url, target, used_hashes)
                if digest:
                    used_hashes.add(digest)
                    saved = {
                        "status": "ok",
                        "title": item.get("title", ""),
                        "purl": item.get("purl", ""),
                        "hash": digest,
                        "size": target.stat().st_size,
                    }
                    break
            if saved:
                break

        if saved:
            progress[str(aid)] = {"id": aid, "name": name, "city": city, **saved}
            ok += 1
            print(f"OK {aid} {name} | {saved['title'][:50]}", flush=True)
        else:
            progress[str(aid)] = {"id": aid, "name": name, "city": city, "status": "failed"}
            fail += 1
            print(f"FAIL {aid} {name}", flush=True)
        PROGRESS_FILE.write_text(json.dumps(progress, ensure_ascii=False, indent=2), encoding="utf-8")
        time.sleep(0.35)

    failed_ids = [
        str(aid) for aid, _, _ in batch
        if progress.get(str(aid), {}).get("status") == "failed"
        and not (COVER_DIR / f"{aid}.jpg").exists()
    ]
    print(f"BATCH offset={args.offset} limit={args.limit} ok={ok} fail={fail} skip={skip}")
    print("FAIL_IDS", ",".join(failed_ids))


if __name__ == "__main__":
    main()