-- ============================================================
-- 酒店表扩展字段 + 种子数据
-- 对应 wenlv_tourism.hotel 表（02_create_tourism_db.sql 已建基础字段）
-- 本脚本幂等：字段存在则跳过，数据按 name 去重
-- ============================================================

USE `wenlv_tourism`;

-- ---------- 1. 扩展字段 ----------
-- 评分（0-5）
SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND COLUMN_NAME='rating');
SET @sql := IF(@col=0, 'ALTER TABLE `hotel` ADD COLUMN `rating` DECIMAL(2,1) DEFAULT 4.5 COMMENT ''用户评分'' AFTER `phone`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 月销量
SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND COLUMN_NAME='sales');
SET @sql := IF(@col=0, 'ALTER TABLE `hotel` ADD COLUMN `sales` INT DEFAULT 0 COMMENT ''月销量'' AFTER `rating`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 原价（展示折扣）
SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND COLUMN_NAME='original_price');
SET @sql := IF(@col=0, 'ALTER TABLE `hotel` ADD COLUMN `original_price` DECIMAL(10,2) DEFAULT 0.00 COMMENT ''原价'' AFTER `sales`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 美团预订链接
SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND COLUMN_NAME='meituan_url');
SET @sql := IF(@col=0, 'ALTER TABLE `hotel` ADD COLUMN `meituan_url` VARCHAR(500) DEFAULT NULL COMMENT ''美团预订链接'' AFTER `original_price`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 标签
SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND COLUMN_NAME='tags');
SET @sql := IF(@col=0, 'ALTER TABLE `hotel` ADD COLUMN `tags` VARCHAR(255) DEFAULT NULL COMMENT ''标签，逗号分隔'' AFTER `meituan_url`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 距景区距离
SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND COLUMN_NAME='distance');
SET @sql := IF(@col=0, 'ALTER TABLE `hotel` ADD COLUMN `distance` DECIMAL(6,2) DEFAULT NULL COMMENT ''距景区距离km'' AFTER `tags`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 加索引
SET @idx := (SELECT COUNT(*) FROM information_schema.STATISTICS
             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND INDEX_NAME='idx_rating');
SET @sql := IF(@idx=0, 'ALTER TABLE `hotel` ADD KEY `idx_rating` (`rating`)', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ---------- 2. 种子数据 ----------
-- 按 name 去重插入。覆盖广州、上海、北京、杭州、成都、三亚、西安、丽江等热门文旅城市。
INSERT INTO `hotel` (`name`,`city`,`address`,`star`,`price`,`original_price`,`cover_image`,`description`,`phone`,`rating`,`sales`,`meituan_url`,`tags`,`distance`)
SELECT * FROM (
  SELECT '长隆酒店(广州)' AS n,'广州' AS c,'番禺区长隆旅游度假区' AS a,5 AS s,1280.00 AS p,1580.00 AS op,NULL AS ci,'紧邻长隆欢乐世界与野生动物世界，含双早+无限次入园' AS d,'020-39939933' AS ph,4.8 AS r,326 AS sa,'https://hotel.meituan.com/guangzhou/' AS mu,'含早餐,免费停车,近景区,无限次入园' AS tg,0.5 AS di
  UNION ALL SELECT '广州番禺万豪度假酒店','广州','番禺区汉溪大道东9号',5,980.00,1280.00,NULL,'距长隆度假区1.5km，室外恒温泳池','020-39338888',4.7,512,'https://hotel.meituan.com/guangzhou/','含早餐,泳池,免费停车',1.5
  UNION ALL SELECT '广州长隆熊猫酒店','广州','番禺区长隆旅游度假区',4,680.00,880.00,NULL,'熊猫主题亲子酒店，含双早+大马戏门票','020-39933333',4.6,689,'https://hotel.meituan.com/guangzhou/','亲子,含早餐,含门票',0.3
  UNION ALL SELECT '广州番禺希尔顿欢朋酒店','广州','番禺区市广路1号',4,520.00,680.00,NULL,'距长隆3km，性价比之选','020-39198888',4.5,421,'https://hotel.meituan.com/guangzhou/','含早餐,免费停车',3.0
  UNION ALL SELECT '广州维也纳国际酒店(长隆店)','广州','番禺区大石街朝阳东路',3,358.00,458.00,NULL,'经济连锁，距长隆4km','020-84888888',4.3,892,'https://hotel.meituan.com/guangzhou/','免费停车,近地铁',4.0
  UNION ALL SELECT '上海外滩茂悦大酒店','上海','黄浦区中山东一路',5,1680.00,2280.00,NULL,'外滩一线江景，步行可达南京路','021-63216666',4.9,278,'https://hotel.meituan.com/shanghai/','江景,含早餐,地标',0.0
  UNION ALL SELECT '上海迪士尼乐园酒店','上海','浦东新区川沙镇',5,1980.00,2580.00,NULL,'迪士尼主题，含提前入园特权','021-20998001',4.8,432,'https://hotel.meituan.com/shanghai/','亲子,含早餐,含门票',0.0
  UNION ALL SELECT '上海锦江都城经典(南京路店)','上海','黄浦区南京东路',4,580.00,780.00,NULL,'南京路步行街，地铁2号线','021-63226666',4.5,653,'https://hotel.meituan.com/shanghai/','近地铁,含早餐',0.5
  UNION ALL SELECT '北京故宫角楼智选假日酒店','北京','东城区南河沿大街',4,780.00,980.00,NULL,'步行5分钟到故宫东华门','010-65259999',4.7,389,'https://hotel.meituan.com/beijing/','近景区,含早餐',0.3
  UNION ALL SELECT '北京前门建国饭店','北京','朝阳区建国门外大街',4,680.00,880.00,NULL,'近天安门与前门大街','010-65007777',4.6,445,'https://hotel.meituan.com/beijing/','含早餐,免费停车',1.0
  UNION ALL SELECT '北京胡同里四合院酒店','北京','东城区南锣鼓巷',4,880.00,1180.00,NULL,'南锣鼓巷四合院体验','010-64008888',4.7,234,'https://hotel.meituan.com/beijing/','特色,近景区',0.5
  UNION ALL SELECT '杭州西湖国宾馆','杭州','西湖区杨公堤',5,1280.00,1880.00,NULL,'西湖边国宾馆，步行可达苏堤','0571-87968888',4.9,198,'https://hotel.meituan.com/hangzhou/','湖景,含早餐,近景区',0.2
  UNION ALL SELECT '杭州西溪悦榕庄','杭州','西湖区西溪湿地',5,2380.00,3180.00,NULL,'西溪湿地内，私密度假','0571-89898888',4.8,156,'https://hotel.meituan.com/hangzhou/','含早餐,泳池,湿地',0.0
  UNION ALL SELECT '杭州如家精选(西湖店)','杭州','上城区南山路',3,388.00,488.00,NULL,'经济连锁，距西湖800米','0571-87654321',4.4,765,'https://hotel.meituan.com/hangzhou/','近景区,近地铁',0.8
  UNION ALL SELECT '成都太古里博舍酒店','成都','锦江区中纱帽街',5,1880.00,2580.00,NULL,'太古里核心，设计型奢华酒店','028-66338888',4.8,267,'https://hotel.meituan.com/chengdu/','含早餐,地标,设计',0.0
  UNION ALL SELECT '成都春熙路亚朵S酒店','成都','锦江区春熙路',4,580.00,780.00,NULL,'春熙路核心，近太古里与宽窄巷子','028-86666666',4.6,543,'https://hotel.meituan.com/chengdu/','近地铁,含早餐',0.5
  UNION ALL SELECT '成都熊猫基地亚朵酒店','成都','成华区熊猫大道',4,520.00,680.00,NULL,'距大熊猫繁育基地1km','028-84333333',4.5,412,'https://hotel.meituan.com/chengdu/','近景区,含早餐',1.0
  UNION ALL SELECT '三亚亚特兰蒂斯酒店','三亚','海棠湾海棠北路',5,3280.00,4280.00,NULL,'水世界+水族馆无限次畅玩','0898-88988888',4.9,389,'https://hotel.meituan.com/sanya/','含早餐,水世界,亲子',0.0
  UNION ALL SELECT '三亚海棠湾天房洲际度假酒店','三亚','海棠湾海棠路',5,1880.00,2580.00,NULL,'海棠湾一线海景，含双早','0898-88788888',4.8,278,'https://hotel.meituan.com/sanya/','海景,含早餐,泳池',0.0
  UNION ALL SELECT '三亚湾红树林度假世界','三亚','三亚湾路',4,780.00,1080.00,NULL,'性价比海景度假，含早餐','0898-88555555',4.5,678,'https://hotel.meituan.com/sanya/','海景,含早餐,泳池',2.0
  UNION ALL SELECT '西安钟楼亚朵S酒店','西安','碑林区东大街',4,680.00,880.00,NULL,'钟楼核心，近回民街与古城墙','029-87358888',4.7,456,'https://hotel.meituan.com/xian/','近地铁,含早餐,近景区',0.2
  UNION ALL SELECT '西安大雁塔假日酒店','西安','雁塔区大雁塔北广场',4,580.00,780.00,NULL,'大雁塔旁，步行可达大唐不夜城','029-85558888',4.6,389,'https://hotel.meituan.com/xian/','近景区,含早餐',0.3
  UNION ALL SELECT '丽江古城英迪格酒店','丽江','古城区七星街',5,980.00,1380.00,NULL,'古城内纳西庭院，步行四方街','0888-5188888',4.8,234,'https://hotel.meituan.com/lijiang/','特色,近景区,含早餐',0.1
  UNION ALL SELECT '丽江束河悦榕庄','丽江','束河古镇',5,2380.00,3180.00,NULL,'束河古镇旁，雪山景观','0888-5138888',4.9,156,'https://hotel.meituan.com/lijiang/','雪山,含早餐,私密',0.5
  UNION ALL SELECT '丽江古城客栈(纳西人家)','丽江','古城区新华街',3,288.00,388.00,NULL,'古城内纳西特色客栈','0888-5123456',4.5,567,'https://hotel.meituan.com/lijiang/','特色,近景区',0.0
  UNION ALL SELECT '厦门鼓浪屿海上花园酒店','厦门','思明区鼓浪屿',4,880.00,1180.00,NULL,'鼓浪屿岛上，海景房','0592-2066666',4.7,345,'https://hotel.meituan.com/xiamen/','海景,近景区,特色',0.0
  UNION ALL SELECT '厦门曾厝垵文创村客栈','厦门','思明区曾厝垵',3,358.00,458.00,NULL,'文艺渔村，近环岛路与海滩','0592-2088888',4.5,478,'https://hotel.meituan.com/xiamen/','近海滩,特色',0.5
  UNION ALL SELECT '桂林阳朔西街酒店','桂林','阳朔县西街',4,468.00,588.00,NULL,'西街核心，漓江步行10分钟','0773-8888888',4.6,389,'https://hotel.meituan.com/guilin/','近景区,含早餐',0.1
  UNION ALL SELECT '桂林漓江大瀑布饭店','桂林','秀峰区漓江路',4,580.00,780.00,NULL,'漓江边，象山公园旁','0773-2888888',4.5,267,'https://hotel.meituan.com/guilin/','江景,近景区',0.5
) AS src
WHERE NOT EXISTS (SELECT 1 FROM `hotel` WHERE `hotel`.`name` = src.n AND `hotel`.`deleted` = 0);

-- ---------- 3. 验证 ----------
SELECT COUNT(*) AS hotel_seed_count FROM `hotel` WHERE `deleted` = 0;
