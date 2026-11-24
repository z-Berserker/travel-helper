# -*- coding: utf-8 -*-
"""从 CSV 生成 province 回填 SQL"""
import csv

csv_path = r"D:\文旅系统开发\文旅项目Demo\dataset\china-5a\cleaned\attractions.csv"
sql_path = r"D:\文旅系统开发\文旅项目Demo\sql\06_backfill_province.sql"

rows = []
city_province = {}
with open(csv_path, "r", encoding="utf-8-sig") as f:
    reader = csv.DictReader(f)
    for row in reader:
        name = row["name"].replace("'", "''")
        province = row["province"].replace("'", "''")
        city = row["city"]
        rows.append((name, province))
        if city not in city_province:
            city_province[city] = province

with open(sql_path, "w", encoding="utf-8") as f:
    f.write("-- ============================================================\n")
    f.write("-- province 字段回填脚本（来源：dataset/china-5a/cleaned/attractions.csv）\n")
    f.write("-- 生成日期：2026-11-24\n")
    f.write("-- 说明：按 name 匹配回填 province\n")
    f.write("-- ============================================================\n")
    f.write("USE `wenlv_tourism`;\n\n")
    f.write("ALTER TABLE `attraction` ADD COLUMN `province` VARCHAR(50) DEFAULT NULL COMMENT '所在省份' AFTER `city`;\n\n")
    for name, province in rows:
        f.write("UPDATE `attraction` SET `province` = '%s' WHERE `name` = '%s' AND `province` IS NULL;\n" % (province, name))

    # 第二部分：按 city 回填种子数据中未匹配的记录
    f.write("\n-- 按 city 回填种子数据（不在 CSV 中的记录）\n")
    # 补充 CSV 中缺失的种子数据城市映射
    extra_city_province = {
        "广州": "广东省",
        "珠海": "广东省",
        "渭南": "陕西省",
        "泰安": "山东省",
        "敦煌": "甘肃省",
        "阿坝": "四川省",
    }
    merged = dict(city_province)
    merged.update(extra_city_province)
    for city, province in sorted(merged.items()):
        c = city.replace("'", "''")
        p = province.replace("'", "''")
        f.write("UPDATE `attraction` SET `province` = '%s' WHERE `city` = '%s' AND `province` IS NULL;\n" % (p, c))

    # 统计回填后仍有 NULL province 的记录
    f.write("\n-- 检查未回填记录\n")
    f.write("SELECT `id`, `name`, `city` FROM `attraction` WHERE `province` IS NULL AND `deleted` = 0;\n")

print("生成 %d 条 name-based UPDATE 语句" % len(rows))
print("生成 %d 条 city-based UPDATE 语句" % len(merged))
print("输出文件: %s" % sql_path)
print("\ncity -> province 映射 (%d 个城市):" % len(city_province))
for city, prov in sorted(city_province.items()):
    print("  %s -> %s" % (city, prov))