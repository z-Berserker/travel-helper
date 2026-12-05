import json, re, urllib.parse, urllib.request
from io import BytesIO
import pymysql
from PIL import Image
import os

PHOTOS_JS = r'D:/文旅系统开发/wenlv-demo-main/dataset/china-5a/scenic-photos.js'
COVERS_DIR = r'D:/文旅系统开发/wenlv-demo-main/frontend/public/covers'
PROXY_BASE = 'https://images.weserv.nl/'
IMG_W, IMG_H = 800, 500

with open(PHOTOS_JS, 'r', encoding='utf-8') as f:
    content = f.read()
m = re.search(r'module\.exports=(\{.*\})', content, re.DOTALL)
data = json.loads(m.group(1))

# Only 4A-4124 娄山关
key = '4A-4124'
entry = data[key][0]
src = entry['src']
title = entry['title']

conn = pymysql.connect(host='127.0.0.1', port=3306, user='root', password='123456',
                       database='wenlv_tourism', charset='utf8mb4')
cur = conn.cursor()

# Find DB ID
cur.execute("SELECT id, name, level, cover_image FROM attraction WHERE name = %s AND level = '4A' AND deleted = 0",
            (title,))
rows = cur.fetchall()
for r in rows:
    db_id = r[0]
    print(f'DB match: id={db_id}, name={r[1]}, cover={r[3]}')

    # Download without resize
    encoded = urllib.parse.quote(src, safe='')
    proxy_url = f'{PROXY_BASE}?url={encoded}&output=jpg'
    req = urllib.request.Request(proxy_url, headers={'User-Agent': 'Mozilla/5.0'})
    resp = urllib.request.urlopen(req, timeout=30)
    img_data = resp.read()
    img = Image.open(BytesIO(img_data))
    img = img.convert('RGB')
    print(f'Downloaded: size={img.size}, format={img.format}')

    # Resize to 800x500 with cover fit
    # Calculate crop to maintain aspect ratio
    target_ratio = IMG_W / IMG_H
    src_ratio = img.width / img.height
    if src_ratio > target_ratio:
        # Too wide - crop sides
        new_w = int(img.height * target_ratio)
        left = (img.width - new_w) // 2
        img = img.crop((left, 0, left + new_w, img.height))
    else:
        # Too tall - crop top/bottom
        new_h = int(img.width / target_ratio)
        top = (img.height - new_h) // 2
        img = img.crop((0, top, img.width, top + new_h))
    img = img.resize((IMG_W, IMG_H), Image.LANCZOS)

    # Save
    path = os.path.join(COVERS_DIR, f'{db_id}.jpg')
    img.save(path, 'JPEG', quality=90)
    print(f'Saved: {path}, size={os.path.getsize(path)} bytes')

    # Update DB
    cover_path = f'/covers/{db_id}.jpg'
    cur.execute("UPDATE attraction SET cover_image = %s, update_time = NOW() WHERE id = %s",
                (cover_path, db_id))
    conn.commit()
    print(f'DB updated: cover_image={cover_path}')

cur.close()
conn.close()
print('Done!')