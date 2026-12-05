import json, re
from collections import Counter

with open(r'D:/文旅系统开发/wenlv-demo-main/dataset/china-5a/scenic-photos.js', 'r', encoding='utf-8') as f:
    content = f.read()

m = re.search(r'module\.exports=(\{.*\})', content, re.DOTALL)
data = json.loads(m.group(1))
keys = list(data.keys())

prefixes = Counter(k.split('-')[0] for k in keys)
print('Entries by level:', dict(prefixes))
print()

for k in keys:
    prefix = k.split('-')[0]
    if prefix in ('4A', '3A'):
        entry = data[k][0]
        print(f'{k}: title={entry.get("title","")}, license={entry.get("license","")}, author={entry.get("author","")}')