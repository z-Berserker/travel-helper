# -*- coding: utf-8 -*-
"""执行 sql/15_ctrip_hotels.sql（按分号切分逐条执行）"""
import re
import sys
from pathlib import Path

import pymysql

# 项目根：跟随脚本位置，不依赖绝对路径
SQL_FILE = str(Path(__file__).resolve().parent.parent / "sql" / "15_ctrip_hotels.sql")
DB = dict(host="localhost", user="root", password="123456", database="wenlv_tourism", charset="utf8mb4")

raw = open(SQL_FILE, encoding="utf-8").read()

# 去掉整行注释（-- 开头），注释里可能有分号
lines = []
for ln in raw.splitlines():
    if ln.strip().startswith("--"):
        continue
    lines.append(ln)
body = "\n".join(lines)

stmts = [s.strip() for s in body.split(";") if s.strip()]
print(f"语句数: {len(stmts)}")

conn = pymysql.connect(**DB)
conn.autocommit(False)
cur = conn.cursor()
ok = err = 0
for i, s in enumerate(stmts, 1):
    head = re.sub(r"\s+", " ", s)[:70]
    try:
        cur.execute(s)
        ok += 1
        if s.upper().startswith("SELECT"):
            print(f"  [{i}] {head} -> {cur.fetchall()}")
    except Exception as e:
        err += 1
        print(f"  [{i}] FAIL {head} :: {e}")
conn.commit()
print(f"成功 {ok} / 失败 {err}")

cur.execute("SELECT COUNT(*) total, SUM(ctrip_id IS NOT NULL) with_ctrip FROM hotel")
print("校验:", cur.fetchone())
cur.execute("SELECT ROUND(SUM(meituan_url LIKE '%ctrip%')/COUNT(*)*100,1) FROM hotel")
print("meituan_url 已是携程详情页占比:", cur.fetchone()[0], "%")
conn.close()
