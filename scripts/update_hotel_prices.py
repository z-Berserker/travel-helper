# -*- coding: utf-8 -*-
"""
用美团旅行助手 CLI 查询真实酒店价格并更新数据库
"""
import subprocess
import json
import re
import pymysql
import time
import sys
import os
from pathlib import Path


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
            if k and k not in os.environ:
                os.environ[k] = v


load_env()

# 美团 CLI 路径
CLI_PATH = r"C:\Users\zs\AppData\Roaming\codearts\npm-prefix\mttravel.cmd"
# MySQL 配置（从环境变量读取）
DB_CONFIG = {
    'host': os.environ.get('DB_HOST', 'localhost'),
    'port': 3306,
    'user': os.environ.get('DB_USERNAME', 'root'),
    'password': os.environ.get('DB_PASSWORD', '123456'),
    'database': 'wenlv_tourism',
    'charset': 'utf8mb4'
}

# 每个城市查询的酒店数量
PER_CITY = int(sys.argv[1]) if len(sys.argv) > 1 else 5


def query_hotel_price(city, hotel_name):
    """调用美团 CLI 查询酒店价格，返回 (最低价, 价格区间文本)"""
    cmd = [CLI_PATH, city, f"{hotel_name}酒店价格"]
    env = os.environ.copy()
    env['MEITUAN_RAW_JSON'] = '1'
    env['NODE_TLS_REJECT_UNAUTHORIZED'] = '0'

    try:
        result = subprocess.run(
            cmd, capture_output=True, text=True, timeout=30, env=env,
            encoding='utf-8', errors='replace'
        )
        output = result.stdout + result.stderr
    except subprocess.TimeoutExpired:
        return None, "超时"
    except Exception as e:
        return None, f"错误: {e}"

    # 从输出中提取 JSON
    json_match = re.search(r'\{[^{}]*"result"[^{}]*\}', output, re.DOTALL)
    if not json_match:
        return None, "无JSON输出"

    try:
        data = json.loads(json_match.group())
        text = data.get('data', '')
    except json.JSONDecodeError:
        return None, "JSON解析失败"

    # 从文本中提取价格：匹配 "￥8XX" "853元" "约853元起" 等
    # 先找 "1晚共￥XXX" 格式
    prices_yen = re.findall(r'￥(\d+)', text)
    # 再找 "XXX元起" "约XXX元" 格式
    prices_yuan = re.findall(r'约?(\d{3,5})元', text)
    # 找 "价格区间...853元至4943元"
    price_range = re.findall(r'(\d{3,5})元至(\d{3,5})元', text)

    all_prices = []
    if prices_yen:
        # ￥8XX 这种是脱敏的，不能直接用
        # 但 "853元起" 这种是真实数字
        pass
    if prices_yuan:
        all_prices.extend([int(p) for p in prices_yuan])
    if price_range:
        for low, high in price_range:
            all_prices.extend([int(low), int(high)])

    # 也匹配 "基础双床房...约853元起" 中的数字
    base_prices = re.findall(r'约(\d{3,5})元起', text)
    if base_prices:
        all_prices.extend([int(p) for p in base_prices])

    if all_prices:
        min_price = min(all_prices)
        max_price = max(all_prices)
        return min_price, f"{min_price}-{max_price}元"

    return None, "未提取到价格"


def main():
    conn = pymysql.connect(**DB_CONFIG)
    cursor = conn.cursor()

    # 获取所有城市
    cursor.execute("SELECT DISTINCT city FROM hotel ORDER BY city")
    cities = [row[0] for row in cursor.fetchall()]
    print(f"共 {len(cities)} 个城市，每城市查 {PER_CITY} 条酒店")

    updated = 0
    failed = 0

    for city in cities:
        # 每城市取前 PER_CITY 条酒店
        cursor.execute(
            "SELECT id, name FROM hotel WHERE city=%s ORDER BY id LIMIT %s",
            (city, PER_CITY)
        )
        hotels = cursor.fetchall()
        print(f"\n=== {city} ({len(hotels)}家) ===")

        for hotel_id, hotel_name in hotels:
            print(f"  查询: {hotel_name} ...", end=" ", flush=True)
            price, info = query_hotel_price(city, hotel_name)

            if price and price > 0:
                # 更新数据库
                cursor.execute(
                    "UPDATE hotel SET price=%s WHERE id=%s",
                    (round(float(price), 2), hotel_id)
                )
                conn.commit()
                updated += 1
                print(f"✓ {price}元 ({info})")
            else:
                failed += 1
                print(f"✗ {info}")

            time.sleep(1)  # 避免请求过快

    cursor.close()
    conn.close()

    print(f"\n\n=== 完成 ===")
    print(f"成功更新: {updated} 条")
    print(f"失败: {failed} 条")


if __name__ == '__main__':
    main()
