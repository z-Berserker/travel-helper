# -*- coding: utf-8 -*-
"""
酒店价格每日刷新（安全版）
==========================
只 UPDATE hotel.price 单个字段，绝不 TRUNCATE / DELETE，
不会破坏评论、价格日历、点赞等关联数据。

数据来源
--------
优先使用 WorkBuddy「美团旅行」连接器的 travel-assistant 查询结果。
本脚本不自行构造 HTTP 请求、不持有任何密钥，符合美团旅行助手的调用约束。

两种使用方式
-----------
1) 由 WorkBuddy 自动化任务调用（推荐）：
   自动化任务里让 AI 用 travel-assistant 查询价格，再把 "酒店名|价格" 行
   写入本脚本可读的结果文件，然后执行：
     python scripts/refresh_prices_daily.py --apply --file <结果文件>

2) 手工录入/其它数据源：
     python scripts/refresh_prices_daily.py --apply --file prices.txt
   结果文件每行格式：  酒店名称|价格
   例如：            广州长隆酒店|1280

安全特性
--------
- 只改 price 字段，按酒店名称精确匹配（同名取第一个）
- 价格必须是 1~100000 的数字，否则跳过
- 单条更新失败不影响其它记录
- 更新前可用 --dry-run 预览将要变更的项
"""

import argparse
import os
import sys
from pathlib import Path

try:
    import pymysql
except ImportError:
    print("需要 pymysql：pip install pymysql")
    sys.exit(1)


def load_env():
    """从 scripts/.env.local 加载环境变量"""
    env_path = Path(__file__).parent / ".env.local"
    if not env_path.exists():
        return
    for line in env_path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        k, v = line.split("=", 1)
        k, v = k.strip(), v.strip()
        if k and k not in os.environ:
            os.environ[k] = v


def db_config():
    return {
        "host": os.environ.get("DB_HOST", "localhost"),
        "port": 3306,
        "user": os.environ.get("DB_USERNAME", "root"),
        "password": os.environ.get("DB_PASSWORD", "123456"),
        "database": "wenlv_tourism",
        "charset": "utf8mb4",
    }


def parse_result_file(path: str):
    """解析 '酒店名|价格' 行，返回 [(name, price)]"""
    items = []
    for raw in Path(path).read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or "|" not in line:
            continue
        name, _, price_str = line.partition("|")
        name = name.strip()
        price_str = price_str.strip().replace(",", "").replace("元", "")
        try:
            price = float(price_str)
        except ValueError:
            continue
        if not name or not (1 <= price <= 100000):
            continue
        items.append((name, round(price, 2)))
    return items


def apply(items, dry_run=False):
    conn = pymysql.connect(**db_config())
    cursor = conn.cursor()
    updated, skipped = 0, 0
    for name, price in items:
        cursor.execute("SELECT id FROM hotel WHERE name=%s LIMIT 1", (name,))
        row = cursor.fetchone()
        if not row:
            print(f"  [跳过] 库中无此酒店: {name}")
            skipped += 1
            continue
        if dry_run:
            print(f"  [预览] {name} -> {price}")
            updated += 1
            continue
        try:
            cursor.execute("UPDATE hotel SET price=%s, update_time=NOW() WHERE id=%s", (price, row[0]))
            conn.commit()
            print(f"  [更新] {name} -> {price}")
            updated += 1
        except Exception as e:
            conn.rollback()
            print(f"  [失败] {name}: {e}")
            skipped += 1
    cursor.close()
    conn.close()
    return updated, skipped


def main():
    load_env()
    parser = argparse.ArgumentParser(description="酒店价格每日刷新（只改 price 字段）")
    parser.add_argument("--apply", action="store_true", help="真正写入数据库；不加则只预览")
    parser.add_argument("--dry-run", action="store_true", help="预览模式")
    parser.add_argument("--file", required=True, help="结果文件路径，每行 '酒店名|价格'")
    args = parser.parse_args()

    items = parse_result_file(args.file)
    print(f"解析到 {len(items)} 条有效价格")
    if not items:
        print("无数据，退出")
        return

    if args.dry_run or not args.apply:
        updated, skipped = apply(items, dry_run=True)
        print(f"\n[预览完成] 可更新 {updated} 条，跳过 {skipped} 条（未写库）")
        print("确认无误后加 --apply 参数真正写入")
    else:
        updated, skipped = apply(items, dry_run=False)
        print(f"\n[完成] 更新 {updated} 条，跳过 {skipped} 条")


if __name__ == "__main__":
    main()
