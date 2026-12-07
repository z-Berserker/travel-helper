import json, re, urllib.parse, urllib.request
from io import BytesIO
from PIL import Image

PHOTOS_JS = r'D:/文旅系统开发/wenlv-demo-main/dataset/china-5a/scenic-photos.js'
PROXY_BASE = 'https://images.weserv.nl/'

with open(PHOTOS_JS, 'r', encoding='utf-8') as f:
    content = f.read()
m = re.search(r'module\.exports=(\{.*\})', content, re.DOTALL)
data = json.loads(m.group(1))

failed_keys = ['4A-1347', '4A-1409', '4A-153', '4A-4089', '4A-4093', '4A-4124']

for key in failed_keys:
    entry = data[key][0]
    src = entry['src']
    title = entry['title']
    print(f'\n=== {key}: {title} ===')
    print(f'src: {src}')

    # Try 1: standard proxy with w/h/fit
    encoded = urllib.parse.quote(src, safe='')
    proxy_url = f'{PROXY_BASE}?url={encoded}&w=800&h=500&fit=cover&output=jpg'
    try:
        req = urllib.request.Request(proxy_url, headers={'User-Agent': 'Mozilla/5.0'})
        resp = urllib.request.urlopen(req, timeout=30)
        data_bytes = resp.read()
        print(f'  Try 1 (w/h/fit): OK, {len(data_bytes)} bytes, CT={resp.headers.get_content_type()}')
        img = Image.open(BytesIO(data_bytes))
        print(f'  Image: size={img.size}, format={img.format}')
        continue
    except Exception as e:
        print(f'  Try 1 (w/h/fit): FAIL - {e}')

    # Try 2: no resize, just output=jpg
    try:
        proxy_url2 = f'{PROXY_BASE}?url={encoded}&output=jpg'
        req = urllib.request.Request(proxy_url2, headers={'User-Agent': 'Mozilla/5.0'})
        resp = urllib.request.urlopen(req, timeout=30)
        data_bytes = resp.read()
        print(f'  Try 2 (no resize): OK, {len(data_bytes)} bytes, CT={resp.headers.get_content_type()}')
        img = Image.open(BytesIO(data_bytes))
        print(f'  Image: size={img.size}, format={img.format}')
        continue
    except Exception as e:
        print(f'  Try 2 (no resize): FAIL - {e}')

    # Try 3: without output=jpg
    try:
        proxy_url3 = f'{PROXY_BASE}?url={encoded}'
        req = urllib.request.Request(proxy_url3, headers={'User-Agent': 'Mozilla/5.0'})
        resp = urllib.request.urlopen(req, timeout=30)
        data_bytes = resp.read()
        print(f'  Try 3 (bare): OK, {len(data_bytes)} bytes, CT={resp.headers.get_content_type()}')
        continue
    except Exception as e:
        print(f'  Try 3 (bare): FAIL - {e}')

    # Try 4: use upload.wikimedia.org instead of thumb.wikimedia.org
    # Convert thumb URL to upload URL
    # thumb: https://thumb.wikimedia.org/wikipedia/commons/thumb/x/yy/.../960px-...
    # upload: https://upload.wikimedia.org/wikipedia/commons/x/yy/...
    upload_src = src.replace('thumb.wikimedia.org/wikipedia/commons/thumb/', 'upload.wikimedia.org/wikipedia/commons/')
    # Remove the 960px- prefix from the filename
    import re as re2
    upload_src = re2.sub(r'/\d+px-', '/', upload_src)
    print(f'  upload_src: {upload_src}')
    encoded4 = urllib.parse.quote(upload_src, safe='')
    proxy_url4 = f'{PROXY_BASE}?url={encoded4}&w=800&h=500&fit=cover&output=jpg'
    try:
        req = urllib.request.Request(proxy_url4, headers={'User-Agent': 'Mozilla/5.0'})
        resp = urllib.request.urlopen(req, timeout=30)
        data_bytes = resp.read()
        print(f'  Try 4 (upload URL): OK, {len(data_bytes)} bytes')
        img = Image.open(BytesIO(data_bytes))
        print(f'  Image: size={img.size}, format={img.format}')
    except Exception as e:
        print(f'  Try 4 (upload URL): FAIL - {e}')