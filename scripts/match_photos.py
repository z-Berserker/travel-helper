import json, re, pymysql

with open(r'D:/文旅系统开发/wenlv-demo-main/dataset/china-5a/scenic-photos.js', 'r', encoding='utf-8') as f:
    content = f.read()

m = re.search(r'module\.exports=(\{.*\})', content, re.DOTALL)
data = json.loads(m.group(1))

conn = pymysql.connect(host='127.0.0.1', port=3306, user='root', password='123456',
                       database='wenlv_tourism', charset='utf8mb4')
cur = conn.cursor()

matched = []
unmatched = []

for key in sorted(data.keys()):
    prefix = key.split('-')[0]
    if prefix not in ('4A', '3A'):
        continue
    entry = data[key][0]
    title = entry.get('title', '')
    level = prefix
    cur.execute("SELECT id, name, level, cover_image FROM attraction WHERE name = %s AND level = %s AND deleted = 0",
                (title, level))
    rows = cur.fetchall()
    if rows:
        for r in rows:
            matched.append({
                'key': key,
                'db_id': r[0],
                'db_name': r[1],
                'db_level': r[2],
                'db_cover': r[3],
                'photo_title': title,
                'license': entry.get('license', ''),
                'author': entry.get('author', ''),
                'src': entry.get('src', ''),
                'sourceUrl': entry.get('sourceUrl', ''),
            })
    else:
        unmatched.append({'key': key, 'title': title, 'level': level})

cur.close()
conn.close()

print(f'=== MATCHED: {len(matched)} ===')
for m_item in matched:
    print(f'  {m_item["key"]} -> DB id={m_item["db_id"]}, name={m_item["db_name"]}, level={m_item["db_level"]}, cover={m_item["db_cover"]}')
    print(f'    license={m_item["license"]}, author={m_item["author"]}')

print(f'\n=== UNMATCHED: {len(unmatched)} ===')
for u in unmatched:
    print(f'  {u["key"]}: title="{u["title"]}" level={u["level"]}')

print(f'\nSummary: {len(matched)} matched, {len(unmatched)} unmatched, {len(matched)+len(unmatched)} total')