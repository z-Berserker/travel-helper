# -*- coding: utf-8 -*-
"""
从 4A/3A 景区 JSON 数据生成导入 SQL。

数据来源：
  - 4A: 维基百科《国家4A级旅游景区》(CC BY-SA 4.0)，经 GitHub
    lhai20262/china-scenic-mini-program 整理为 attractions4a.js
  - 3A: SOYOBUS 工具箱《全国旅游景点大全》公开 3A 筛选页，经同一仓库整理为 attractions3a.js
  - 仓库许可：MIT；4A 源数据许可：CC BY-SA 4.0

输入：dataset/china-5a/raw/attractions4a.json, attractions3a.json
      （由 parse-data.js 从 .js 模块导出）
输出：sql/13_import_4a_attractions.sql, sql/14_import_3a_attractions.sql
"""
import json
import os

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW = os.path.join(BASE, "dataset", "china-5a", "raw")
SQL_DIR = os.path.join(BASE, "sql")

# 省份短名 -> 全名（与 06_backfill_province.sql / 5A 数据保持一致）
PROVINCE_FULL = {
    "安徽": "安徽省", "北京": "北京市", "重庆": "重庆市", "福建": "福建省",
    "甘肃": "甘肃省", "广东": "广东省", "广西": "广西壮族自治区", "贵州": "贵州省",
    "海南": "海南省", "河北": "河北省", "河南": "河南省", "黑龙江": "黑龙江省",
    "湖北": "湖北省", "湖南": "湖南省", "吉林": "吉林省", "江苏": "江苏省",
    "江西": "江西省", "辽宁": "辽宁省", "内蒙古": "内蒙古自治区", "宁夏": "宁夏回族自治区",
    "青海": "青海省", "山东": "山东省", "山西": "山西省", "陕西": "陕西省",
    "上海": "上海市", "四川": "四川省", "天津": "天津市", "西藏": "西藏自治区",
    "新疆": "新疆维吾尔自治区", "云南": "云南省", "浙江": "浙江省",
}

# 直辖市：区级城市回退为直辖市名
MUNICIPALITIES = {"北京", "上海", "天津", "重庆"}


def sql_escape(s):
    return s.replace("'", "''")


def normalize_city(city, province_short):
    """去掉末尾'市'，保留 区/县/自治州/盟；空城市回退为省份短名。"""
    city = (city or "").strip()
    if not city:
        return province_short
    if city.endswith("市"):
        return city[:-1]
    return city


def infer_category(name):
    """按名称关键词推断分类，未命中返回 None（调用方用 level+'景区' 兜底）。"""
    # 主题乐园
    for k in ("欢乐", "方特", "乐园", "主题", "游乐", "迪士尼", "水上",
              "影视城", "世界之窗", "海洋王国", "影视"):
        if k in name:
            return "主题乐园"
    # 动物园
    for k in ("动物", "野生动物", "海洋馆", "水族", "熊猫"):
        if k in name:
            return "动物园"
    # 演艺
    for k in ("演艺", "马戏", "剧场", "表演", "剧院", "大戏"):
        if k in name:
            return "演艺"
    # 人文
    for k in ("故居", "古城", "古镇", "寺", "庙", "塔", "窟", "陵", "文化",
              "历史", "博物馆", "纪念", "遗产", "宫", "殿", "园林", "村",
              "寨", "街", "楼", "阁", "桥", "碑", "坊", "馆", "院", "祠",
              "遗址", "红色", "革命", "烈士", "文庙", "书院", "王府", "影城"):
        if k in name:
            return "人文"
    # 自然
    for k in ("山", "湖", "河", "海", "林", "泉", "瀑布", "洞", "峰", "谷",
              "岭", "滩", "岛", "湾", "风景", "自然", "生态", "温泉", "漂流",
              "滑雪", "草原", "湿地", "森林", "峡谷", "江", "溪", "水库"):
        if k in name:
            return "自然"
    return None


def load_json(path):
    with open(path, "r", encoding="utf-8") as f:
        return json.load(f)


def build_rows(records, level):
    """将原始记录转为 SQL 行元组列表。"""
    rows = []
    for r in records:
        name = r["name"].strip()
        prov_short = r["province"].strip()
        city_orig = (r.get("city") or "").strip()
        if not name or not prov_short:
            continue
        prov_full = PROVINCE_FULL.get(prov_short, prov_short)
        city_norm = normalize_city(city_orig, prov_short)
        # 直辖市内的区级城市回退为直辖市名
        if prov_short in MUNICIPALITIES and city_norm != prov_short and city_norm.endswith("区"):
            city_norm = prov_short
        category = infer_category(name) or (level + "景区")
        # 描述与地址使用原始城市（带后缀）
        desc = "%s%s的国家%s级旅游景区：%s" % (prov_full, city_orig, level, name)
        address = prov_full + city_orig
        rows.append((
            name, city_norm, prov_full, level, category, desc, address,
        ))
    return rows


def write_sql(path, level, rows, header):
    """生成多行 INSERT IGNORE SQL 文件，每批 500 行。"""
    BATCH = 500
    with open(path, "w", encoding="utf-8") as f:
        f.write(header)
        f.write("USE `wenlv_tourism`;\n\n")
        f.write("INSERT IGNORE INTO `attraction`\n")
        f.write("(`name`, `city`, `province`, `level`, `category`, `description`, "
                "`open_time`, `ticket_price`, `latitude`, `longitude`, `cover_image`, "
                "`address`, `rating`, `heat`, `status`, `create_time`, `update_time`, `deleted`)\n")
        f.write("VALUES\n")
        for i, row in enumerate(rows):
            name, city, prov, lvl, cat, desc, addr = row
            vals = "('%s','%s','%s','%s','%s','%s',NULL,0.00,NULL,NULL,NULL,'%s',NULL,NULL,1,NOW(),NOW(),0)" % (
                sql_escape(name), sql_escape(city), sql_escape(prov), lvl,
                sql_escape(cat), sql_escape(desc), sql_escape(addr),
            )
            if (i + 1) % BATCH == 0 or i == len(rows) - 1:
                f.write(vals + ";\n")
            else:
                f.write(vals + ",\n")
            if (i + 1) % BATCH == 0 and i != len(rows) - 1:
                f.write("\nINSERT IGNORE INTO `attraction`\n")
                f.write("(`name`, `city`, `province`, `level`, `category`, `description`, "
                        "`open_time`, `ticket_price`, `latitude`, `longitude`, `cover_image`, "
                        "`address`, `rating`, `heat`, `status`, `create_time`, `update_time`, `deleted`)\n")
                f.write("VALUES\n")
    return len(rows)


def main():
    # 4A
    recs4 = load_json(os.path.join(RAW, "attractions4a.json"))
    rows4 = build_rows(recs4, "4A")
    # 去重 (name, city) 内部
    seen = set()
    dedup4 = []
    for r in rows4:
        k = (r[0], r[1])
        if k not in seen:
            seen.add(k)
            dedup4.append(r)
    header4 = (
        "-- ============================================================\n"
        "-- 4A 景区导入数据\n"
        "-- 来源：维基百科《国家4A级旅游景区》(CC BY-SA 4.0)\n"
        "-- 整理：GitHub lhai20262/china-scenic-mini-program (MIT)\n"
        "-- 原始记录：%d，去重后：%d\n"
        "-- 说明：cover_image/open_time/票价/坐标等缺失字段按确认策略处理；\n"
        "--       province 为全名，city 去掉末尾'市'，分类按名称关键词推断。\n"
        "-- ============================================================\n"
    ) % (len(recs4), len(dedup4))
    n4 = write_sql(os.path.join(SQL_DIR, "13_import_4a_attractions.sql"),
                   "4A", dedup4, header4)
    print("4A: 原始 %d -> 去重 %d -> 写入 %d 行" % (len(recs4), len(dedup4), n4))

    # 3A
    recs3 = load_json(os.path.join(RAW, "attractions3a.json"))
    rows3 = build_rows(recs3, "3A")
    seen = set()
    dedup3 = []
    for r in rows3:
        k = (r[0], r[1])
        if k not in seen:
            seen.add(k)
            dedup3.append(r)
    header3 = (
        "-- ============================================================\n"
        "-- 3A 景区导入数据\n"
        "-- 来源：SOYOBUS 工具箱《全国旅游景点大全》公开 3A 筛选页\n"
        "-- 整理：GitHub lhai20262/china-scenic-mini-program (MIT)\n"
        "-- 原始记录：%d，去重后：%d\n"
        "-- 说明：cover_image/open_time/票价/坐标等缺失字段按确认策略处理；\n"
        "--       province 为全名，city 去掉末尾'市'，分类按名称关键词推断。\n"
        "-- ============================================================\n"
    ) % (len(recs3), len(dedup3))
    n3 = write_sql(os.path.join(SQL_DIR, "14_import_3a_attractions.sql"),
                   "3A", dedup3, header3)
    print("3A: 原始 %d -> 去重 %d -> 写入 %d 行" % (len(recs3), len(dedup3), n3))

    # 分类分布
    from collections import Counter
    cat4 = Counter(r[4] for r in dedup4)
    cat3 = Counter(r[4] for r in dedup3)
    print("4A 分类分布:", dict(cat4))
    print("3A 分类分布:", dict(cat3))
    print("4A 唯一城市数:", len(set(r[1] for r in dedup4)))
    print("3A 唯一城市数:", len(set(r[1] for r in dedup3)))


if __name__ == "__main__":
    main()