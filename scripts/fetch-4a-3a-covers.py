#!/usr/bin/env python
"""
fetch-4a-3a-covers.py
从 Wikimedia Commons 通过 images.weserv.nl 代理下载 4A/3A 景区开源封面图，
缩放为 800×500 JPEG，保存到 frontend/public/covers/{id}.jpg，
并更新 attraction 表的 cover_image 字段。

数据来源: dataset/china-5a/scenic-photos.js (lhai20262/china-scenic-mini-program, MIT)
图片许可: CC BY-SA / CC0 / Public Domain / CC BY 等开源许可
"""

import json
import re
import os
import sys
import urllib.parse
import urllib.request
from io import BytesIO

import pymysql
from PIL import Image

# === 配置 ===
PHOTOS_JS = r'D:/文旅系统开发/wenlv-demo-main/dataset/china-5a/scenic-photos.js'
COVERS_DIR = r'D:/文旅系统开发/wenlv-demo-main/frontend/public/covers'
DB_HOST = '127.0.0.1'
DB_PORT = 3306
DB_USER = 'root'
DB_PASSWORD = '123456'
DB_NAME = 'wenlv_tourism'
PROXY_BASE = 'https://images.weserv.nl/'
IMG_W = 800
IMG_H = 500
USER_AGENT = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36'

# 排除列表：图片内容与景区名称不匹配的条目（经图像分析验证）
EXCLUDE_KEYS = {'3A-294'}


def parse_photos():
    """解析 scenic-photos.js，返回 4A/3A 条目列表"""
    with open(PHOTOS_JS, 'r', encoding='utf-8') as f:
        content = f.read()
    m = re.search(r'module\.exports=(\{.*\})', content, re.DOTALL)
    data = json.loads(m.group(1))
    entries = []
    for key in sorted(data.keys()):
        prefix = key.split('-')[0]
        if prefix not in ('4A', '3A'):
            continue
        if key in EXCLUDE_KEYS:
            print(f'  [EXCLUDE] {key}: 图片内容与景区不匹配，跳过')
            continue
        entry = data[key][0]
        entries.append({
            'key': key,
            'level': prefix,
            'title': entry.get('title', ''),
            'src': entry.get('src', ''),
            'author': entry.get('author', ''),
            'license': entry.get('license', ''),
            'sourceUrl': entry.get('sourceUrl', ''),
        })
    return entries


def match_to_db(cur, entries):
    """将每个条目匹配到数据库中的景区，返回匹配列表"""
    matched = []
    for e in entries:
        cur.execute(
            "SELECT id, name, level, cover_image FROM attraction "
            "WHERE name = %s AND level = %s AND deleted = 0",
            (e['title'], e['level'])
        )
        rows = cur.fetchall()
        if rows:
            for r in rows:
                matched.append({
                    **e,
                    'db_id': r[0],
                    'db_name': r[1],
                    'db_cover': r[3],
                })
    return matched


def download_image(src_url, timeout=30):
    """通过 weserv.nl 代理下载图片，返回 PIL Image 对象"""
    encoded = urllib.parse.quote(src_url, safe='')
    proxy_url = f'{PROXY_BASE}?url={encoded}&w={IMG_W}&h={IMG_H}&fit=cover&output=jpg'
    req = urllib.request.Request(proxy_url, headers={'User-Agent': USER_AGENT})
    resp = urllib.request.urlopen(req, timeout=timeout)
    data = resp.read()
    img = Image.open(BytesIO(data))
    img = img.convert('RGB')
    return img


def save_cover(img, db_id):
    """保存封面图到 covers 目录"""
    path = os.path.join(COVERS_DIR, f'{db_id}.jpg')
    img.save(path, 'JPEG', quality=90)
    return path


def update_db(cur, db_id):
    """更新数据库 cover_image 字段"""
    cover_path = f'/covers/{db_id}.jpg'
    cur.execute(
        "UPDATE attraction SET cover_image = %s, update_time = NOW() WHERE id = %s",
        (cover_path, db_id)
    )


def main():
    # 1. 解析照片数据
    entries = parse_photos()
    print(f'解析到 {len(entries)} 个 4A/3A 照片条目')

    # 2. 连接数据库
    conn = pymysql.connect(
        host=DB_HOST, port=DB_PORT, user=DB_USER,
        password=DB_PASSWORD, database=DB_NAME, charset='utf8mb4'
    )
    cur = conn.cursor()

    # 3. 匹配数据库
    matched = match_to_db(cur, entries)
    print(f'匹配到 {len(matched)} 个景区')

    # 4. 下载并更新
    success = 0
    fail = 0
    failures = []

    for m in matched:
        db_id = m['db_id']
        name = m['db_name']
        key = m['key']
        try:
            # 检查是否已存在封面
            if m['db_cover'] is not None:
                print(f'  [SKIP] {key} id={db_id} {name}: 已有封面 {m["db_cover"]}')
                continue

            # 下载图片
            img = download_image(m['src'])

            # 确保尺寸为 800x500
            if img.size != (IMG_W, IMG_H):
                img = img.resize((IMG_W, IMG_H), Image.LANCZOS)

            # 保存
            save_cover(img, db_id)

            # 更新数据库
            update_db(cur, db_id)
            conn.commit()

            print(f'  [OK] {key} id={db_id} {name}: 封面已保存')
            success += 1
        except Exception as e:
            conn.rollback()
            print(f'  [FAIL] {key} id={db_id} {name}: {e}')
            fail += 1
            failures.append({'key': key, 'id': db_id, 'name': name, 'error': str(e)})

    # 5. 汇总
    cur.close()
    conn.close()

    print(f'\n=== 汇总 ===')
    print(f'成功: {success}')
    print(f'失败: {fail}')
    if failures:
        print(f'\n失败列表:')
        for f in failures:
            print(f'  {f["key"]} id={f["id"]} {f["name"]}: {f["error"]}')


if __name__ == '__main__':
    main()