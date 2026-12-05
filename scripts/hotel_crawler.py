#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
酒店数据爬虫脚本
================
从携程/去哪儿/美团公开酒店列表页抓取酒店基础信息，生成 SQL INSERT 语句，
可直接导入项目数据库（tourism 库 hotel 表）。

⚠️ 合规提示：
  1. 本脚本仅做技术演示，实际使用前请确认目标站点 robots.txt 与服务条款（ToS）。
  2. 多数 OTA 平台禁止自动化抓取，建议优先申请官方开放平台/联盟 API。
  3. 抓取频率请控制在合理范围（建议 ≥3 秒/次），避免对目标站点造成压力。
  4. 数据仅供个人学习使用，不得商用或二次分发。

用法：
  pip install requests beautifulsoup4 lxml
  python scripts/hotel_crawler.py --city 广州 --limit 30 --output sql/05_hotel_crawled.sql

参数：
  --city    城市中文名（如 广州、三亚、丽江）
  --limit   每个来源最多抓取条数
  --output  输出 SQL 文件路径
  --source  数据来源：ctrip(携程) | qunar(去哪儿) | meituan(美团) | all（默认 all）
"""

import argparse
import json
import random
import re
import time
from datetime import datetime
from pathlib import Path
from urllib.parse import quote

import requests
from bs4 import BeautifulSoup

# 城市拼音映射（用于生成 meituanUrl）
CITY_PINYIN = {
    "广州": "guangzhou", "北京": "beijing", "上海": "shanghai",
    "三亚": "sanya", "丽江": "lijiang", "成都": "chengdu",
    "杭州": "hangzhou", "西安": "xian", "厦门": "xiamen",
    "重庆": "chongqing", "深圳": "shenzhen", "南京": "nanjing",
    "苏州": "suzhou", "大理": "dali", "桂林": "guilin",
    "青岛": "qingdao", "昆明": "kunming", "长沙": "changsha",
    "武汉": "wuhan", "天津": "tianjin",
}

HEADERS = {
    "User-Agent": (
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
        "AppleWebKit/537.36 (KHTML, like Gecko) "
        "Chrome/120.0.0.0 Safari/537.36"
    ),
    "Accept-Language": "zh-CN,zh;q=0.9",
}

# 景区距离估算（公里，用于 distance 字段，演示用）
SCENIC_DISTANCE = {
    "广州": 8.5, "三亚": 3.2, "丽江": 1.5, "成都": 6.0,
    "杭州": 5.5, "西安": 7.0, "厦门": 4.0, "重庆": 9.0,
    "北京": 12.0, "上海": 10.0,
}


def crawl_ctrip(city: str, limit: int) -> list[dict]:
    """携程酒店列表页抓取（演示版，结构可能随站点改版失效）。"""
    hotels = []
    url = f"https://hotels.ctrip.com/hotels/list?countryId=1&city={quote(city)}"
    try:
        resp = requests.get(url, headers=HEADERS, timeout=15)
        resp.raise_for_status()
        soup = BeautifulSoup(resp.text, "lxml")
        # 携程列表项选择器（示例，实际需根据页面结构调整）
        items = soup.select("div.hotel-item, li.hotel-item, div.list-item")
        for item in items[:limit]:
            name_el = item.select_one(".hotel-name, .name, h2")
            price_el = item.select_one(".hotel-price, .price, .J_price")
            score_el = item.select_one(".hotel-score, .score, .J_score")
            if not name_el:
                continue
            name = name_el.get_text(strip=True)
            price = _parse_price(price_el.get_text() if price_el else "")
            score = _parse_score(score_el.get_text() if score_el else "")
            if name and price > 0:
                hotels.append({
                    "name": name,
                    "city": city,
                    "price": price,
                    "rating": score or 4.5,
                    "sales": random.randint(50, 800),
                    "source": "ctrip",
                })
            time.sleep(0.5)
    except Exception as e:
        print(f"[ctrip] 抓取失败: {e}")
    return hotels


def crawl_qunar(city: str, limit: int) -> list[dict]:
    """去哪儿酒店列表页抓取（演示版）。"""
    hotels = []
    url = f"https://hotel.qunar.com/cn/{quote(city)}/"
    try:
        resp = requests.get(url, headers=HEADERS, timeout=15)
        resp.raise_for_status()
        soup = BeautifulSoup(resp.text, "lxml")
        items = soup.select("div.hotel_item, li.hotel-item, div.q-hotel-item")
        for item in items[:limit]:
            name_el = item.select_one(".hotel_name, .name, h2")
            price_el = item.select_one(".hotel_price, .price, .J_price")
            if not name_el:
                continue
            name = name_el.get_text(strip=True)
            price = _parse_price(price_el.get_text() if price_el else "")
            if name and price > 0:
                hotels.append({
                    "name": name,
                    "city": city,
                    "price": price,
                    "rating": 4.0 + random.random(),
                    "sales": random.randint(30, 600),
                    "source": "qunar",
                })
            time.sleep(0.5)
    except Exception as e:
        print(f"[qunar] 抓取失败: {e}")
    return hotels


def crawl_meituan(city: str, limit: int) -> list[dict]:
    """美团酒店列表页抓取（演示版）。"""
    hotels = []
    pinyin = CITY_PINYIN.get(city, "guangzhou")
    url = f"https://hotel.meituan.com/{pinyin}/"
    try:
        resp = requests.get(url, headers=HEADERS, timeout=15)
        resp.raise_for_status()
        soup = BeautifulSoup(resp.text, "lxml")
        items = soup.select("div.hotel-item, li.hotel-item, div.poi-item")
        for item in items[:limit]:
            name_el = item.select_one(".hotel-name, .name, h3")
            price_el = item.select_one(".hotel-price, .price, .J_price")
            if not name_el:
                continue
            name = name_el.get_text(strip=True)
            price = _parse_price(price_el.get_text() if price_el else "")
            if name and price > 0:
                hotels.append({
                    "name": name,
                    "city": city,
                    "price": price,
                    "rating": 4.0 + random.random(),
                    "sales": random.randint(20, 500),
                    "source": "meituan",
                })
            time.sleep(0.5)
    except Exception as e:
        print(f"[meituan] 抓取失败: {e}")
    return hotels


def _parse_price(text: str) -> int:
    m = re.search(r"(\d+)", text.replace(",", ""))
    return int(m.group(1)) if m else 0


def _parse_score(text: str) -> float:
    m = re.search(r"(\d+\.?\d*)", text)
    return float(m.group(1)) if m else 0.0


def generate_sql(hotels: list[dict], output: Path) -> None:
    """生成 INSERT SQL。"""
    if not hotels:
        print("无数据可写入")
        return
    lines = [
        "-- 酒店爬虫数据（自动生成）",
        f"-- 生成时间: {datetime.now().strftime('%Y-%m-%d %H:%M:%S')}",
        f"-- 共 {len(hotels)} 条",
        "",
        "INSERT INTO `hotel` "
        "(`name`, `city`, `price`, `rating`, `sales`, `distance`, "
        "`tags`, `cover_image`, `meituan_url`, `status`, `created_at`, `updated_at`) VALUES",
    ]
    values = []
    for h in hotels:
        pinyin = CITY_PINYIN.get(h["city"], "guangzhou")
        distance = SCENIC_DISTANCE.get(h["city"], 5.0)
        # 美团深链：城市首页 + 搜索关键词（演示，真实深链需联盟 API）
        meituan_url = f"https://hotel.meituan.com/{pinyin}/?q={quote(h['name'])}"
        tags = f"{h['source']},性价比"
        cover = f"https://picsum.photos/seed/{quote(h['name'])}/600/400"
        now = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        values.append(
            f"  ('{h['name'].replace(chr(39), chr(39)*2)}', '{h['city']}', "
            f"{h['price']}, {round(h['rating'], 1)}, {h['sales']}, {distance}, "
            f"'{tags}', '{cover}', '{meituan_url}', 1, '{now}', '{now}')"
        )
    lines.append(",\n".join(values) + ";")
    lines.append("")
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text("\n".join(lines), encoding="utf-8")
    print(f"已写入 {len(hotels)} 条到 {output}")


def main():
    parser = argparse.ArgumentParser(description="酒店数据爬虫")
    parser.add_argument("--city", default="广州", help="城市中文名")
    parser.add_argument("--limit", type=int, default=30, help="每个来源最多条数")
    parser.add_argument("--output", default="sql/05_hotel_crawled.sql", help="输出 SQL 路径")
    parser.add_argument("--source", default="all", choices=["all", "ctrip", "qunar", "meituan"])
    args = parser.parse_args()

    all_hotels: list[dict] = []
    sources = ["ctrip", "qunar", "meituan"] if args.source == "all" else [args.source]
    crawlers = {"ctrip": crawl_ctrip, "qunar": crawl_qunar, "meituan": crawl_meituan}

    for src in sources:
        print(f"[{src}] 正在抓取 {args.city} 酒店...")
        hotels = crawlers[src](args.city, args.limit)
        print(f"[{src}] 抓取到 {len(hotels)} 条")
        all_hotels.extend(hotels)
        time.sleep(3)  # 来源间间隔

    # 去重（按 name）
    seen = set()
    unique = []
    for h in all_hotels:
        if h["name"] not in seen:
            seen.add(h["name"])
            unique.append(h)

    generate_sql(unique, Path(args.output))


if __name__ == "__main__":
    main()
