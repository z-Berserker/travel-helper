#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
高德POI真实酒店数据抓取
======================
用高德地图开放API获取真实酒店POI数据，生成SQL更新hotel表。
- 真实酒店名称、地址、电话、经纬度
- 真实酒店照片（高德POI照片URL）
- 美团搜索深链（直达搜索结果页）

用法：
  python scripts/fetch_real_hotels.py --key YOUR_AMAP_KEY --output sql/07_real_hotels.sql

定时刷新（自动周期抓取并导入数据库）：
  python scripts/fetch_real_hotels.py --key YOUR_KEY --schedule weekly   # 每周一凌晨2点
  python scripts/fetch_real_hotels.py --key YOUR_KEY --schedule daily    # 每天凌晨2点
  Ctrl+C 停止定时任务

Windows 任务计划程序（推荐，后台常驻不占终端）：
  schtasks /create /tn "WenlvHotelRefresh" /tr "python D:\\path\\to\\fetch_real_hotels.py --key YOUR_KEY" /sc weekly /d MON /st 02:00

Linux crontab（每周一凌晨2点）：
  0 2 * * 1 cd /path/to/wenlv-demo && python scripts/fetch_real_hotels.py --key YOUR_KEY >> logs/hotel_refresh.log 2>&1
"""

import argparse
import json
import re
import time
import urllib.request
import urllib.parse
from datetime import datetime, timedelta
from pathlib import Path

# 高德POI类型：100100=星级酒店, 100101=五星, 100102=四星, 100103=三星
HOTEL_TYPES = "100100"

# 目标城市及拼音（用于美团深链）
CITIES = {
    "广州": "guangzhou",
    "上海": "shanghai",
    "北京": "beijing",
    "三亚": "sanya",
    "丽江": "lijiang",
    "成都": "chengdu",
    "杭州": "hangzhou",
    "西安": "xian",
    "厦门": "xiamen",
    "重庆": "chongqing",
    "深圳": "shenzhen",
    "南京": "nanjing",
    "苏州": "suzhou",
    "大理": "dali",
    "桂林": "guilin",
    "青岛": "qingdao",
    "昆明": "kunming",
}

# 景区距离估算（公里，用于 distance 字段）
SCENIC_DISTANCE = {
    "广州": 8.5, "三亚": 3.2, "丽江": 1.5, "成都": 6.0,
    "杭州": 5.5, "西安": 7.0, "厦门": 4.0, "重庆": 9.0,
    "北京": 12.0, "上海": 10.0, "深圳": 8.0, "南京": 6.0,
    "苏州": 5.0, "大理": 2.0, "桂林": 3.5, "青岛": 5.0, "昆明": 4.0,
}


def amap_poi_search(key: str, city: str, page: int = 1, offset: int = 25) -> dict:
    """调用高德POI关键字搜索接口"""
    params = {
        "key": key,
        "keywords": "酒店",
        "city": city,
        "citylimit": "true",
        "types": HOTEL_TYPES,
        "offset": str(offset),
        "page": str(page),
        "extensions": "all",
        "sort": "distance",  # 按距离排序（综合）
    }
    url = "https://restapi.amap.com/v3/place/text?" + urllib.parse.urlencode(params)
    try:
        with urllib.request.urlopen(url, timeout=15) as resp:
            return json.loads(resp.read().decode("utf-8"))
    except Exception as e:
        print(f"  [API错误] {e}")
        return {"status": "0", "pois": []}


def parse_hotel(poi: dict, city: str) -> dict | None:
    """从POI数据提取酒店信息"""
    name = poi.get("name", "").strip()
    if not name:
        return None

    # 解析经纬度
    location = poi.get("location", "")
    lng, lat = "", ""
    if "," in location:
        lng, lat = location.split(",", 1)

    # 获取照片URL（取第一张）
    photos = poi.get("photos", [])
    photo_url = photos[0].get("url", "") if photos else ""

    # 电话（取第一个）
    tel = poi.get("tel", "").split(";")[0].strip() if poi.get("tel") else ""

    # 评分（高德POI的biz_ext中可能有rating）
    biz_ext = poi.get("biz_ext", {}) or {}
    rating_str = biz_ext.get("rating", "") or biz_ext.get("score", "")
    rating = 0.0
    if rating_str:
        try:
            rating = float(rating_str)
        except ValueError:
            pass

    # 价格（高德POI的biz_ext中可能有price）
    price_str = biz_ext.get("price", "") or biz_ext.get("cost", "")
    price = 0
    if price_str:
        try:
            price = int(float(price_str))
        except ValueError:
            pass

    # 星级判断（从typecode或name推断）
    typecode = poi.get("typecode", "")
    star = 5  # 默认5星（因为搜的是星级酒店类型）
    if "100101" in typecode:
        star = 5
    elif "100102" in typecode:
        star = 4
    elif "100103" in typecode:
        star = 3

    # 美团搜索深链
    pinyin = CITIES.get(city, "guangzhou")
    meituan_url = f"https://hotel.meituan.com/{pinyin}/?q={urllib.parse.quote(name)}"

    # 标签
    tags_parts = []
    if star >= 5:
        tags_parts.append("五星级")
    elif star >= 4:
        tags_parts.append("四星级")
    elif star >= 3:
        tags_parts.append("三星级")
    tags_parts.append("真实数据")
    tags = ",".join(tags_parts)

    return {
        "name": name,
        "city": city,
        "address": poi.get("address", "") or "",
        "star": star,
        "price": price if price > 0 else 0,
        "cover_image": photo_url,
        "description": f"{name}位于{city}{poi.get('address', '')}",
        "phone": tel,
        "rating": round(rating, 1) if rating > 0 else 0,
        "meituan_url": meituan_url,
        "tags": tags,
        "distance": SCENIC_DISTANCE.get(city, 5.0),
        "lat": lat,
        "lng": lng,
    }


def generate_sql(hotels: list[dict], output: Path) -> None:
    """生成SQL：先清空hotel表，再INSERT真实数据"""
    if not hotels:
        print("无数据可写入")
        return

    now = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
    lines = [
        "-- ============================================================",
        "-- 真实酒店数据（高德POI + 美团搜索深链）",
        f"-- 生成时间: {now}",
        f"-- 共 {len(hotels)} 条真实酒店数据",
        "-- 数据来源: 高德地图开放平台 POI接口",
        "-- ============================================================",
        "",
        "USE `wenlv_tourism`;",
        "",
        "-- 清空旧酒店数据（保留表结构）",
        "TRUNCATE TABLE `hotel`;",
        "",
        "-- 插入真实酒店数据",
        "INSERT INTO `hotel` "
        "(`name`, `city`, `address`, `star`, `price`, `cover_image`, "
        "`description`, `phone`, `rating`, `meituan_url`, `tags`, `distance`, "
        "`lat`, `lng`, `create_time`, `update_time`, `deleted`) VALUES",
    ]

    values = []
    for h in hotels:
        # SQL转义单引号
        def esc(s):
            return str(s).replace("'", "''").replace("\\", "\\\\")

        cover = esc(h["cover_image"]) if h["cover_image"] else ""
        desc = esc(h["description"]) if h["description"] else ""
        phone = esc(h["phone"]) if h["phone"] else ""

        values.append(
            f"  ('{esc(h['name'])}', '{esc(h['city'])}', '{esc(h['address'])}', "
            f"{h['star']}, {h['price']}, '{cover}', "
            f"'{desc}', '{phone}', {h['rating']}, "
            f"'{esc(h['meituan_url'])}', '{esc(h['tags'])}', {h['distance']}, "
            f"'{h['lat']}', '{h['lng']}', '{now}', '{now}', 0)"
        )

    lines.append(",\n".join(values) + ";")
    lines.append("")
    lines.append(f"-- 完成：{len(hotels)} 条真实酒店数据已导入")
    lines.append("")

    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text("\n".join(lines), encoding="utf-8")
    print(f"已写入 {len(hotels)} 条到 {output}")


def fetch_once(key: str, output: str, per_city: int) -> int:
    """执行一次完整抓取，返回抓取条数"""
    all_hotels = []
    seen_names = set()

    for city in CITIES:
        print(f"\n[{city}] 正在抓取星级酒店数据...")
        page = 1
        city_count = 0
        max_pages = 3

        while city_count < per_city and page <= max_pages:
            data = amap_poi_search(key, city, page=page, offset=25)
            if data.get("status") != "1":
                print(f"  [第{page}页] API返回错误: {data.get('info', 'unknown')}")
                break

            pois = data.get("pois", [])
            if not pois:
                break

            for poi in pois:
                hotel = parse_hotel(poi, city)
                if not hotel:
                    continue
                if hotel["name"] in seen_names:
                    continue
                seen_names.add(hotel["name"])
                all_hotels.append(hotel)
                city_count += 1
                if city_count >= per_city:
                    break

            print(f"  [第{page}页] 累计 {city_count} 条")
            page += 1
            time.sleep(0.3)

        print(f"[{city}] 完成: {city_count} 条")

    print(f"\n总计: {len(all_hotels)} 条真实酒店数据")
    generate_sql(all_hotels, Path(output))
    return len(all_hotels)


def run_scheduled(key: str, output: str, per_city: int, mode: str):
    """定时任务模式：周期性自动抓取并导入数据库"""
    import subprocess
    import os

    # 定时间隔（秒）
    interval = 7 * 24 * 3600 if mode == "weekly" else 24 * 3600
    interval_label = "每周" if mode == "weekly" else "每天"

    # MySQL 配置（从 .env.local 读取）
    db_password = os.environ.get("DB_PASSWORD", "123456")
    mysql_bin = r"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
    if not os.path.exists(mysql_bin):
        mysql_bin = "mysql"  # 尝试 PATH 中的 mysql

    print(f"=== 定时任务启动（{interval_label}刷新）===")
    print(f"间隔: {interval_label}（{interval} 秒）")
    print(f"输出: {output}")
    print(f"按 Ctrl+C 停止\n")

    while True:
        now = datetime.now().strftime("%Y-%m-%d %H:%M:%S")
        print(f"\n{'='*50}")
        print(f"[{now}] 开始第 {interval_label} 刷新...")
        print(f"{'='*50}")

        try:
            count = fetch_once(key, output, per_city)
            print(f"\n抓取完成: {count} 条")

            # 自动导入数据库
            print("正在导入数据库...")
            sql_path = Path(output).resolve()
            if os.name == "nt":
                # Windows: 用 PowerShell 管道（需设置 UTF-8 编码）
                cmd = f'powershell -Command "$OutputEncoding=[System.Text.Encoding]::UTF8; [Console]::OutputEncoding=[System.Text.Encoding]::UTF8; Get-Content \'{sql_path}\' -Encoding UTF8 | & \'{mysql_bin}\' -uroot -p{db_password} --default-character-set=utf8mb4 2>$null"'
            else:
                cmd = f'mysql -uroot -p{db_password} --default-character-set=utf8mb4 < "{sql_path}"'
            result = subprocess.run(cmd, shell=True, capture_output=True, text=True)
            if result.returncode == 0:
                print(f"✅ 数据库导入成功，{count} 条真实酒店数据已更新")
            else:
                print(f"❌ 数据库导入失败: {result.stderr[:200]}")

        except Exception as e:
            print(f"❌ 抓取失败: {e}")

        # 计算下次运行时间
        next_run = datetime.now() + timedelta(seconds=interval)
        next_str = next_run.strftime("%Y-%m-%d %H:%M:%S")
        print(f"\n下次刷新: {next_str}")
        print(f"等待中...（Ctrl+C 停止）")

        try:
            time.sleep(interval)
        except KeyboardInterrupt:
            print("\n定时任务已停止")
            break


def load_env():
    """从 scripts/.env.local 加载环境变量"""
    env_path = Path(__file__).parent / ".env.local"
    if not env_path.exists():
        return
    for line in env_path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        if "=" in line:
            k, v = line.split("=", 1)
            k, v = k.strip(), v.strip()
            if k and k not in __import__("os").environ:
                __import__("os").environ[k] = v


def main():
    load_env()
    import os

    parser = argparse.ArgumentParser(description="高德POI真实酒店数据抓取")
    parser.add_argument("--key", default=os.environ.get("AMAP_KEY", ""),
                        help="高德Web服务API Key（默认从 .env.local 读取 AMAP_KEY）")
    parser.add_argument("--output", default="sql/07_real_hotels.sql", help="输出SQL路径")
    parser.add_argument("--per-city", type=int, default=15, help="每城市最多抓取条数")
    parser.add_argument("--schedule", choices=["daily", "weekly"], help="定时模式：daily=每天, weekly=每周")
    args = parser.parse_args()

    if not args.key:
        print("错误: 未提供高德API Key")
        print("请通过 --key 参数指定，或在 scripts/.env.local 中配置 AMAP_KEY")
        return

    if args.schedule:
        run_scheduled(args.key, args.output, args.per_city, args.schedule)
    else:
        fetch_once(args.key, args.output, args.per_city)


if __name__ == "__main__":
    main()
