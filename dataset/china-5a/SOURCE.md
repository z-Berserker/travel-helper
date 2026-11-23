# 数据来源说明

- 数据集：China 5A Scenic Areas
- 仓库：https://github.com/tuansuwu/china-5a-scenic-areas
- 提交：49e335839bdea082c9e9e8e887d8d9ec574e9306
- 下载日期：2026-11-23
- 原始许可：CC BY-SA 4.0（见本目录 LICENSE）
- 上游来源：中国文化和旅游部 5A 级景区名单及公开坐标数据
- 原始记录数：373
- 本次导入记录数：362
- 跳过与现有数据重复：11

## 字段映射

| 目标字段 | 来源/处理 |
| --- | --- |
| name | name_zh |
| city | city_zh，去掉末尾“市”，保留自治州/地区 |
| level | grade（5A） |
| category | 按名称关键词推断：主题乐园/自然/人文/5A景区 |
| description | “省份+城市的国家5A级旅游景区：名称”事实性描述 |
| open_time | 留空 |
| ticket_price | 0.00，前端标注“票价以景区官方为准” |
| latitude / longitude | 原始坐标（WGS84） |
| cover_image | 留空，后续分批补图 |
| address | 省份+城市 |
| rating | 5.0 |
| heat | 0 |
| status | 1 |

## 使用与署名

本项目仅作学习 Demo 使用。按 CC BY-SA 4.0 要求，使用该数据集时需保留本说明与 LICENSE，并以相同方式共享衍生数据。

## 封面图片

- 362 条新增景区封面已补齐到 `/covers/{id}.jpg`。
- 来源：360 图片搜索结果，标题需含景区关键词，优先可信来源，MD5 去重。
- 统一压缩为 800×500 JPEG，仅用于 Demo 学习展示。
- 逐条来源记录见 `cover-progress.json`。
