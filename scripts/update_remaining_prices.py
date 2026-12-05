# -*- coding: utf-8 -*-
"""用美团旅行助手 CLI 查询剩余城市酒店价格"""
import subprocess, json, re, pymysql, time, sys, os

CLI_PATH = r"C:\Users\zs\AppData\Roaming\codearts\npm-prefix\mttravel.cmd"
DB_CONFIG = {'host': 'localhost', 'port': 3306, 'user': 'root',
             'password': '123456', 'database': 'wenlv_tourism', 'charset': 'utf8mb4'}

# 只处理这些城市
REMAINING_CITIES = ['杭州', '桂林', '深圳', '苏州', '西安', '重庆', '青岛']
PER_CITY = 5

def query_hotel_price(city, hotel_name):
    cmd = [CLI_PATH, city, f"{hotel_name}酒店价格"]
    env = os.environ.copy()
    env['MEITUAN_RAW_JSON'] = '1'
    env['NODE_TLS_REJECT_UNAUTHORIZED'] = '0'
    try:
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=30,
                                env=env, encoding='utf-8', errors='replace')
        output = result.stdout + result.stderr
    except subprocess.TimeoutExpired:
        return None, "超时"
    except Exception as e:
        return None, f"错误: {e}"

    json_match = re.search(r'\{[^{}]*"result"[^{}]*\}', output, re.DOTALL)
    if not json_match:
        return None, "无JSON"
    try:
        data = json.loads(json_match.group())
        text = data.get('data', '')
    except json.JSONDecodeError:
        return None, "JSON解析失败"

    all_prices = []
    for p in re.findall(r'约?(\d{3,5})元', text):
        all_prices.append(int(p))
    for low, high in re.findall(r'(\d{3,5})元至(\d{3,5})元', text):
        all_prices.extend([int(low), int(high)])
    for p in re.findall(r'约(\d{3,5})元起', text):
        all_prices.append(int(p))

    if all_prices:
        return min(all_prices), f"{min(all_prices)}-{max(all_prices)}元"
    return None, "未提取到价格"

def main():
    conn = pymysql.connect(**DB_CONFIG)
    cursor = conn.cursor()
    updated, failed = 0, 0
    for city in REMAINING_CITIES:
        cursor.execute("SELECT id, name FROM hotel WHERE city=%s ORDER BY id LIMIT %s",
                       (city, PER_CITY))
        hotels = cursor.fetchall()
        print(f"\n=== {city} ({len(hotels)}家) ===", flush=True)
        for hid, hname in hotels:
            print(f"  {hname} ...", end=" ", flush=True)
            price, info = query_hotel_price(city, hname)
            if price and price > 0:
                cursor.execute("UPDATE hotel SET price=%s WHERE id=%s",
                               (round(float(price), 2), hid))
                conn.commit()
                updated += 1
                print(f"✓ {price}元")
            else:
                failed += 1
                print(f"✗ {info}")
            time.sleep(1)
    cursor.close()
    conn.close()
    print(f"\n完成: 更新{updated}条, 失败{failed}条")

if __name__ == '__main__':
    main()
