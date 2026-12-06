# -*- coding: utf-8 -*-
"""
美团酒店真实价格抓取（使用本人开放平台 Token）
================================================
调用美团官方 AI Hub 酒旅查询接口，把结果写成 "酒店名|价格" 文件，
供 refresh_prices_daily.py 写回数据库（只改 hotel.price）。

鉴权
----
从 ~/.config/meituan-travel/config.json 读取 key 字段（本地文件，不入库、不打印）。
这是美团开放平台个人开发者 Token，与该项目自带的 meituan-travel Skill 共用。

用法
----
  python scripts/meituan_price_fetch.py --city 广州 --hotel "广州长隆酒店" \
      --out C:/Users/zs/AppData/Local/Temp/wenlv_prices.txt

  # 批量：从文件读酒店名，每行一个
  python scripts/meituan_price_fetch.py --city 广州 --list hotels.txt --out prices.txt

查询由美团大模型生成，返回 Markdown 文本，价格可能是 "1198元起" / "￥1XX" / "1XX元"，
本脚本用正则提取「明确数字」作为价格；脱敏占位（如 1XX、11XX）会被跳过，
避免把模糊价格写进数据库。
"""

import argparse
import json
import os
import re
import sys
import time
from pathlib import Path

API_URL = "https://mcp-open-cater.meituan.com/v1/api/voyage/openapi/query"
CONFIG_PATH = Path.home() / ".config" / "meituan-travel" / "config.json"


def load_token():
    if not CONFIG_PATH.exists():
        print(f"未找到 Token 配置：{CONFIG_PATH}")
        sys.exit(2)
    try:
        cfg = json.loads(CONFIG_PATH.read_text(encoding="utf-8"))
    except Exception as e:
        print(f"Token 配置解析失败：{e}")
        sys.exit(2)
    token = cfg.get("key") or cfg.get("Authorization")
    if not token:
        print("Token 配置为空，请先在美团开放平台创建 Token")
        sys.exit(2)
    return token


def query_meituan(token, city, hotel, retry=2):
    """调用美团接口，返回文本结果；失败返回 None"""
    try:
        import urllib.request
    except ImportError:
        pass
    payload = json.dumps({"city": city, "query": f"{hotel}今天的价格"}, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(
        API_URL,
        data=payload,
        headers={"Authorization": token, "Content-Type": "application/json"},
        method="POST",
    )
    for attempt in range(retry + 1):
        try:
            with urllib.request.urlopen(req, timeout=125) as resp:
                body = resp.read().decode("utf-8", errors="replace")
            data = json.loads(body)
            if data.get("code") not in (0, None) or data.get("result") == "FAIL":
                print(f"  [接口错误] {data.get('code')} {str(data.get('msg') or data.get('result'))[:80]}")
                return None
            return data.get("data", "")
        except Exception as e:
            if attempt < retry:
                time.sleep(3)
                continue
            print(f"  [请求失败] {type(e).__name__}: {e}")
            return None
    return None


PRICE_PATTERNS = [
    re.compile(r"[￥¥]\s*(\d{2,5})(?!\d)"),
    re.compile(r"(\d{2,5})\s*元(?:起)?(?!\d)"),
    re.compile(r"(?:价格|房价|均价|起步价)[^\d]{0,8}(\d{2,5})(?!\d)"),
]


def extract_price(text):
    """从 Markdown 结果里提取一个明确价格；脱敏占位(1XX)返回 None"""
    if not text:
        return None
    # 排除形如 1XX / 11XX 的脱敏数字（后面跟大写 X）
    cleaned = re.sub(r"\d+[Xx]{2,}", "", text)
    prices = []
    for pattern in PRICE_PATTERNS:
        prices.extend(int(m.group(1)) for m in pattern.finditer(cleaned))
    prices = [p for p in prices if 50 <= p <= 100000]
    if not prices:
        return None
    return min(prices)


def append_result(out_path, name, price):
    with open(out_path, "a", encoding="utf-8") as f:
        f.write(f"{name}|{price}\n")


def main():
    parser = argparse.ArgumentParser(description="用美团开放平台 Token 查询酒店真实价格")
    parser.add_argument("--city", required=True, help="城市名，如 广州")
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--hotel", help="单个酒店名")
    group.add_argument("--list", dest="list_file", help="酒店名列表文件，每行一个")
    parser.add_argument("--out", required=True, help="输出结果文件（酒店名|价格）")
    parser.add_argument("--delay", type=float, default=3.0, help="每次查询间隔秒数（防止限流）")
    args = parser.parse_args()

    if args.hotel:
        hotels = [args.hotel.strip()]
    else:
        hotels = [line.strip() for line in Path(args.list_file).read_text(encoding="utf-8").splitlines()
                  if line.strip() and not line.startswith("#")]

    # 每次运行覆盖结果文件，避免累积旧数据
    Path(args.out).write_text("", encoding="utf-8")

    token = load_token()
    print(f"待查询 {len(hotels)} 家酒店，结果写入 {args.out}")
    ok = 0
    for i, hotel in enumerate(hotels, 1):
        print(f"[{i}/{len(hotels)}] {hotel} ...", flush=True)
        text = query_meituan(token, args.city, hotel)
        price = extract_price(text)
        if price:
            append_result(args.out, hotel, price)
            print(f"  -> {price} 元")
            ok += 1
        else:
            print("  -> 未提取到明确价格，跳过（脱敏或不完整）")
        if i < len(hotels):
            time.sleep(args.delay)

    print(f"\n完成：成功 {ok}/{len(hotels)} 家")


if __name__ == "__main__":
    main()
