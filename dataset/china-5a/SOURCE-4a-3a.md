# 4A / 3A 景区数据来源说明

本目录新增 4A、3A 景区数据集，与既有 5A 数据集同属本项目学习 Demo 数据。

## 数据来源

| 项目 | 4A 名录 | 3A 名录 |
| --- | --- | --- |
| 文件 | `sql/13_import_4a_attractions.sql` | `sql/14_import_3a_attractions.sql` |
| 原始整理仓库 | [lhai20262/china-scenic-mini-program](https://github.com/lhai20262/china-scenic-mini-program) | 同左 |
| 仓库许可 | MIT License | MIT License |
| 原始来源 | 维基百科《国家4A级旅游景区》 | SOYOBUS 工具箱《全国旅游景点大全》公开 3A 筛选页 |
| 来源页面 | https://zh.wikipedia.org/wiki/国家4A级旅游景区 | https://www.soyobus.com/tool/scenic/search?level=3 |
| 来源数据许可 | CC BY-SA 4.0 | 来源页面公开数据 |
| 获取日期 | 2026-10-21 | 2026-10-21 |
| 原始记录数 | 5,089 | 9,435 |
| 本次导入数 | 5,089 | 9,435 |

## 字段映射

| 目标字段 | 来源 / 处理 |
| --- | --- |
| name | 来源 name 字段 |
| city | 来源 city 字段，去掉末尾"市"；直辖市内区级城市回退为直辖市名；空值回退为省份短名 |
| province | 来源 province 短名映射为全名（与 `06_backfill_province.sql` 一致） |
| level | grade（4A / 3A） |
| category | 按名称关键词推断：主题乐园 / 动物园 / 演艺 / 人文 / 自然；未命中兜底为 `4A景区` / `3A景区` |
| description | 事实性模板："省份+城市的国家X级旅游景区：名称" |
| open_time | 留空（NULL） |
| ticket_price | 0.00，前端标注"票价以景区官方为准" |
| latitude / longitude | 留空（NULL），来源未提供坐标 |
| cover_image | 留空（NULL），前端显示"暂无封面" |
| address | 省份全名 + 原始城市（带后缀） |
| rating | 5.0 |
| heat | 0 |
| status | 1（上架） |
| create_time / update_time | NOW() |
| deleted | 0 |

## 去重与幂等

- 导入使用 `INSERT IGNORE`，受 `uk_name_city (name, city)` 唯一约束保护，重复记录自动跳过，脚本幂等。
- 4A 数据已在来源仓库去除与 5A 同名记录；3A 数据已去除与 5A/4A 同省同名记录。
- 直辖市内区级城市统一回退为直辖市名，避免与 5A 数据的城市口径不一致导致漏去重。

## 使用与署名

本项目仅作学习 Demo 使用。按 CC BY-SA 4.0 要求，使用 4A 维基百科来源数据时需保留本说明并署名，并以相同方式共享衍生数据。3A 数据来自 SOYOBUS 工具箱公开页面，仅保留名称、省份、城市、等级事实字段，不复制介绍、图片或攻略。

实际景区等级以各地文旅部门公告为准；本数据集为公开名录快照，不承诺覆盖全国全部现行 4A/3A 景区。

## 生成脚本

- 原始数据解析：`dataset/china-5a/raw/parse-data.js`（Node require 加载 CommonJS 模块）
- SQL 生成：`scripts/gen_4a_3a_sql.py`
- 静态校验：`scripts/validate_sql.py`、`scripts/validate_sql_batch.py`