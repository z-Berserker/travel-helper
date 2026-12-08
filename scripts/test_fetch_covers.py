#!/usr/bin/env python
"""小批量测试：只处理前 3 个条目，验证下载+缩放+入库流程"""

import json, re, os, sys, urllib.parse, urllib.request
from io import BytesIO
import pymysql
from PIL import Image

PHOTOS_JS = r'D:/文旅系统开发/wenlv-demo-main/dataset/china-5a/scenic-photos.js'
COVERS_DIR = r'D:/文旅系统开发/wenlv-demo-main/frontend/public/covers'
PROXY_BASE = 'https://images.weserv.nl/'
IMG_W, IMG_H = 800, 500

with open(PHOTOS_JS, 'r', encoding='utf-8') as f:
    content = f.read()
m = re.search(r'module\.exports=(\{.*\})', content, re.DOTALL)
data = json.loads(m.group(1))

entries = []
for key in sorted(data.keys()):
    prefix = key.split('-')[0]
    if prefix not in ('4A', '3A'):
        continue
    entries.append({'key': key, 'level': prefix, **data[key][0]})
    if len(entries) >= 3:
        break

conn = pymysql.connect(host='127.0.0.1', port=3306, user='root', password='123456',
                       database='wenlv_tourism', charset='utf8mb4')
cur = conn.cursor()

for e in entries:
    key = e['key']
    title = e['title']
    level = e['level']
    src = e['src']
    print(f'\n--- {key}: {title} ({level}) ---')
    print(f'  src: {src[:100]}...')
    print(f'  license: {e.get("license","")}, author: {e.get("author","")}')

    # 匹配数据库
    cur.execute("SELECT id, name, level, cover_image FROM attraction WHERE name = %s AND level = %s AND deleted = 0",
                (title, level))
    rows = cur.fetchall()
    if not rows:
        print(f'  [FAIL] 数据库未匹配!')
        continue
    for r in rows:
        db_id = r[0]
        db_cover = r[3]
        print(f'  DB match: id={db_id}, name={r[1]}, cover={db_cover}')

        # 下载
        encoded = urllib.parse.quote(src, safe='')
        proxy_url = f'{PROXY_BASE}?url={encoded}&w={IMG_W}&h={IMG_H}&fit=cover&output=jpg'
        try:
            req = urllib.request.Request(proxy_url, headers={'User-Agent': 'Mozilla/5.0'})
            resp = urllib.request.urlopen(req, timeout=30)
            img_data = resp.read()
            img = Image.open(BytesIO(img_data))
            img = img.convert('RGB')
            if img.size != (IMG_W, IMG_H):
                img = img.resize((IMG_W, IMG_H), Image.LANCZOS)
            # 保存
            path = os.path.join(COVERS_DIR, f'{db_id}.jpg')
            img.save(path, 'JPEG', quality=90)
            # 更新DB
            cover_path = f'/covers/{db_id}.jpg'
            cur.execute("UPDATE attraction SET cover_image = %s, update_time = NOW() WHERE id = %s",
                        (cover_path, db_id))
            conn.commit()
            # 验证
            file_size = os.path.getsize(path)
            verify_img = Image.open(path)
            print(f'  [OK] 已保存: {path} ({file_size} bytes, size={verify_img.size})')
            print(f'  [OK] DB已更新: cover_image={cover_path}')
        except Exception as ex:
            conn.rollback()
            print(f'  [FAIL] {ex}')

cur.close()
conn.close()
print(f'\n=== 测试完成 ===')