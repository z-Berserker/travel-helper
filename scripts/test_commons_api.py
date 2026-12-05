# -*- coding: utf-8 -*-
"""测试 Wikimedia Commons API 搜索与图片信息获取"""
import urllib.request
import urllib.parse
import json

UA = "Mozilla/5.0 (wenlv-demo/1.0; educational project)"
API = "https://commons.wikimedia.org/w/api.php"

def api_get(params):
    params = params.copy()
    params["format"] = "json"
    url = API + "?" + urllib.parse.urlencode(params)
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    return json.load(urllib.request.urlopen(req, timeout=15))

# 1. 搜索测试
for name in ["居庸关长城", "广州塔", "杭州西湖"]:
    print("=== 搜索:", name, "===")
    d = api_get({
        "action": "query",
        "list": "search",
        "srsearch": name,
        "srnamespace": 6,
        "srlimit": 5,
    })
    for i in d.get("query", {}).get("search", []):
        print("  -", i["title"])

# 2. 图片信息测试（取第一个结果）
print("\n=== 图片信息测试 ===")
d = api_get({"action": "query", "list": "search", "srsearch": "居庸关长城",
             "srnamespace": 6, "srlimit": 3})
titles = [i["title"] for i in d.get("query", {}).get("search", [])]
if titles:
    d2 = api_get({"action": "query", "prop": "imageinfo",
                  "iiprop": "url|extmetadata|size",
                  "titles": "|".join(titles[:3])})
    for pid, page in d2.get("query", {}).get("pages", {}).items():
        ii = page.get("imageinfo", [])
        if ii:
            info = ii[0]
            em = info.get("extmetadata", {})
            lic = em.get("LicenseShortName", {}).get("value", "?")
            terms = em.get("UsageTerms", {}).get("value", "?")
            w = info.get("width", 0)
            h = info.get("height", 0)
            print("  title:", page.get("title"))
            print("  license:", lic, "|", terms)
            print("  size:", w, "x", h)
            print("  url:", info.get("url", "")[:100])