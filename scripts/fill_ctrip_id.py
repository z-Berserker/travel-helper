#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
人工补携程 hotelId：把核对过的酒店详情页 URL 写入 hotel.meituan_url。

用法：
  python fill_ctrip_id.py --hotel "广州长隆酒店" --city 广州 --id 419302
  python fill_ctrip_id.py --hotel "玉龙听海酒店" --city 大理 --id 123456 --dry-run

说明：
- ID 来源：在携程 App / 网页搜到目标酒店，详情页地址 https://hotels.ctrip.com/hotels/<ID>.html 里的数字。
- 必须带 --city 做二次核对：按酒店名 + 城市精确匹配，匹配到多家会全部列出并拒绝写入，
  防止像"金城宾馆"（DB 在苏州，却错配到广州店）这种同名事故。
- 只改 meituan_url 一个字段，不动价格/评论/价格日历。
"""
import argparse
import sys
import pymysql

DB = dict(host="localhost", user="root", password="123456",
          database="wenlv_tourism", charset="utf8mb4")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--hotel", required=True, help="酒店名（支持模糊匹配）")
    ap.add_argument("--city", required=True, help="城市（必须，用于防同名错配）")
    ap.add_argument("--id", required=True, help="携程详情页 hotelId，纯数字")
    ap.add_argument("--dry-run", action="store_true", help="只预览，不写库")
    args = ap.parse_args()

    if not args.id.isdigit():
        sys.exit("错误：--id 必须是纯数字（详情页 URL 里 /hotels/<ID>.html 的数字）")

    url = f"https://hotels.ctrip.com/hotels/{args.id}.html"
    conn = pymysql.connect(**DB)
    cur = conn.cursor()
    try:
        cur.execute(
            "SELECT id, name, city, address FROM hotel "
            "WHERE deleted=0 AND name LIKE %s AND city LIKE %s",
            (f"%{args.hotel}%", f"%{args.city}%"),
        )
        rows = cur.fetchall()
        if not rows:
            sys.exit(f"未匹配到酒店：名称含'{args.hotel}' 且 城市含'{args.city}'。请核对后重试。")
        if len(rows) > 1:
            print("匹配到多家，拒绝自动写入以避免错配，请缩小 --hotel / --city：")
            for r in rows:
                print("  ", r)
            sys.exit(2)

        hid, name, city, address = rows[0]
        print(f"目标酒店: id={hid} {name} | {city} | {address}")
        print(f"写入链接: {url}")
        if args.dry_run:
            print("[dry-run] 未写库")
            return
        cur.execute("UPDATE hotel SET meituan_url=%s, update_time=NOW() WHERE id=%s", (url, hid))
        conn.commit()
        print(f"[OK] 已更新 {hid} 行的携程直达链接（仅 meituan_url 字段）")
    finally:
        conn.close()


if __name__ == "__main__":
    main()
