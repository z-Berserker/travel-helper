-- ============================================================
-- 携程酒店 ID / 预订直达链接补充（自动匹配 + 标题校验）
-- 生成时间: 2026-12-05 12:52:14
-- 数据来源: 携程 H5 联想接口 m.ctrip.com/restapi/h5api/globalsearch（无需登录）
-- 匹配: 高德POI坐标 ↔ 携程坐标 距离为硬约束，名称相似度佐证，再用详情页 title 逐条校验
--   A  同名同城 ≤500m                185
--   A2 同点位 ≤150m（携程改名）      21
--   A3 同点位 ≤50m（挂牌名不同）     5
--   R2 二轮多关键词召回补充           9
--   合计采用                          220 / 255
--   待人工复核/未收录   5 + 30 = 35
-- 本脚本幂等，可重复执行
-- ============================================================

USE `wenlv_tourism`;

-- ---------- 1. 新增携程字段 ----------
SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND COLUMN_NAME='ctrip_id');
SET @sql := IF(@col=0, 'ALTER TABLE `hotel` ADD COLUMN `ctrip_id` VARCHAR(32) DEFAULT NULL COMMENT ''携程酒店ID'' AFTER `meituan_url`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @col := (SELECT COUNT(*) FROM information_schema.COLUMNS
             WHERE TABLE_SCHEMA='wenlv_tourism' AND TABLE_NAME='hotel' AND COLUMN_NAME='ctrip_url');
SET @sql := IF(@col=0, 'ALTER TABLE `hotel` ADD COLUMN `ctrip_url` VARCHAR(500) DEFAULT NULL COMMENT ''携程预订直达链接'' AFTER `ctrip_id`', 'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ---------- 2. 备份原预订链接（仅首次） ----------
CREATE TABLE IF NOT EXISTS `hotel_booking_url_backup` AS
  SELECT `id`, `name`, `city`, `meituan_url` AS `old_url`, NOW() AS `backup_time` FROM `hotel`;

-- ---------- 3. 回填携程 ID 与直达链接 ----------
-- 按 名称 + 城市 定向更新，避免同名跨城错配
UPDATE `hotel` SET `ctrip_id`='918492', `ctrip_url`='https://hotels.ctrip.com/hotels/918492.html' WHERE `name`='广州富缘宾馆(番禺市桥地铁站店)' AND `city`='广州';
UPDATE `hotel` SET `ctrip_id`='102993925', `ctrip_url`='https://hotels.ctrip.com/hotels/102993925.html' WHERE `name`='星都酒店(广州珠江医院宝岗大道地铁站店)' AND `city`='广州';
UPDATE `hotel` SET `ctrip_id`='95059801', `ctrip_url`='https://hotels.ctrip.com/hotels/95059801.html' WHERE `name`='广州逸米轻享公寓(朱村地铁站店)' AND `city`='广州';
UPDATE `hotel` SET `ctrip_id`='58265381', `ctrip_url`='https://hotels.ctrip.com/hotels/58265381.html' WHERE `name`='莫奈花园酒店(新白云国际机场朗汇体验店)' AND `city`='广州';
UPDATE `hotel` SET `ctrip_id`='64022863', `ctrip_url`='https://hotels.ctrip.com/hotels/64022863.html' WHERE `name`='广州华盈酒店(新塘太阳城店)' AND `city`='广州';
UPDATE `hotel` SET `ctrip_id`='4828413', `ctrip_url`='https://hotels.ctrip.com/hotels/4828413.html' WHERE `name`='1号商务式公寓(新塘公园新塘广场店)' AND `city`='广州';
UPDATE `hotel` SET `ctrip_id`='134675926', `ctrip_url`='https://hotels.ctrip.com/hotels/134675926.html' WHERE `name`='真心求职公寓' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='6873322', `ctrip_url`='https://hotels.ctrip.com/hotels/6873322.html' WHERE `name`='广州汇贤酒店' AND `city`='广州';
UPDATE `hotel` SET `ctrip_id`='1432982', `ctrip_url`='https://hotels.ctrip.com/hotels/1432982.html' WHERE `name`='开蔓酒店(上海延吉中路地铁站店)' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='480176', `ctrip_url`='https://hotels.ctrip.com/hotels/480176.html' WHERE `name`='绘家宾馆' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='123310900', `ctrip_url`='https://hotels.ctrip.com/hotels/123310900.html' WHERE `name`='凯乐宾馆(西藏北路地铁站店)' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='770004', `ctrip_url`='https://hotels.ctrip.com/hotels/770004.html' WHERE `name`='博华时尚酒店(世博村店)' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='1867841', `ctrip_url`='https://hotels.ctrip.com/hotels/1867841.html' WHERE `name`='海上小屋酒店(上海野生动物园惠南地铁站店)' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='9558301', `ctrip_url`='https://hotels.ctrip.com/hotels/9558301.html' WHERE `name`='登巴客栈(上海长寿路店)' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='5930394', `ctrip_url`='https://hotels.ctrip.com/hotels/5930394.html' WHERE `name`='云欣汇居(上海中环百联梅川路店)' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='1575976', `ctrip_url`='https://hotels.ctrip.com/hotels/1575976.html' WHERE `name`='上海新茸宾馆' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='5848938', `ctrip_url`='https://hotels.ctrip.com/hotels/5848938.html' WHERE `name`='宿适精品酒店(上海松江火车站店)' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='85074145', `ctrip_url`='https://hotels.ctrip.com/hotels/85074145.html' WHERE `name`='松顺旅馆(虹梅路地铁站店)' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='133974680', `ctrip_url`='https://hotels.ctrip.com/hotels/133974680.html' WHERE `name`='迷家青年酒店(上海财经大学店)' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='120308860', `ctrip_url`='https://hotels.ctrip.com/hotels/120308860.html' WHERE `name`='上海船长五号青年酒店(莘庄地铁站店)' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='136300178', `ctrip_url`='https://hotels.ctrip.com/hotels/136300178.html' WHERE `name`='wohkoon者行孙酒店(北京小米未来产业园朱辛庄地铁站店)' AND `city`='北京';
UPDATE `hotel` SET `ctrip_id`='132702577', `ctrip_url`='https://hotels.ctrip.com/hotels/132702577.html' WHERE `name`='北京艺栈青年酒店(燕莎亮马桥地铁站店)' AND `city`='北京';
UPDATE `hotel` SET `ctrip_id`='2303372', `ctrip_url`='https://hotels.ctrip.com/hotels/2303372.html' WHERE `name`='99旅馆连锁(上海莲花路地铁站复旦儿科医院店)' AND `city`='上海';
UPDATE `hotel` SET `ctrip_id`='132846720', `ctrip_url`='https://hotels.ctrip.com/hotels/132846720.html' WHERE `name`='wohkoon者行孙精选酒店(北京朝阳路十里堡店)' AND `city`='北京';
UPDATE `hotel` SET `ctrip_id`='134737374', `ctrip_url`='https://hotels.ctrip.com/hotels/134737374.html' WHERE `name`='自几·全女酒店(北京三元桥燕莎使馆区店)' AND `city`='北京';
UPDATE `hotel` SET `ctrip_id`='131828454', `ctrip_url`='https://hotels.ctrip.com/hotels/131828454.html' WHERE `name`='wohkoon者行孙酒店(北京鸟巢北苑地铁站店)' AND `city`='北京';
UPDATE `hotel` SET `ctrip_id`='72873187', `ctrip_url`='https://hotels.ctrip.com/hotels/72873187.html' WHERE `name`='青年树共享酒店(国贸店)' AND `city`='北京';
UPDATE `hotel` SET `ctrip_id`='1221265', `ctrip_url`='https://hotels.ctrip.com/hotels/1221265.html' WHERE `name`='北京海淀永泰福朋喜来登酒店服务公寓' AND `city`='北京';
UPDATE `hotel` SET `ctrip_id`='134393455', `ctrip_url`='https://hotels.ctrip.com/hotels/134393455.html' WHERE `name`='住啦啦HOSTEL(北京798艺术区将台地铁站店)' AND `city`='北京';
UPDATE `hotel` SET `ctrip_id`='135692122', `ctrip_url`='https://hotels.ctrip.com/hotels/135692122.html' WHERE `name`='自几·全女酒店(北京学清路学知园地铁站店)' AND `city`='北京';
UPDATE `hotel` SET `ctrip_id`='135854703', `ctrip_url`='https://hotels.ctrip.com/hotels/135854703.html' WHERE `name`='自几·全女酒店(北京农业展览馆枣营地铁站店)' AND `city`='北京';
UPDATE `hotel` SET `ctrip_id`='123334820', `ctrip_url`='https://hotels.ctrip.com/hotels/123334820.html' WHERE `name`='住小叮酒店(北京798艺术区望京南地铁站店)' AND `city`='北京';
UPDATE `hotel` SET `ctrip_id`='4333533', `ctrip_url`='https://hotels.ctrip.com/hotels/4333533.html' WHERE `name`='易佰连锁旅店(北京大兴枣园地铁站北大医院店)' AND `city`='北京';
UPDATE `hotel` SET `ctrip_id`='6357057', `ctrip_url`='https://hotels.ctrip.com/hotels/6357057.html' WHERE `name`='京康隆酒店(北京二外南门二店)' AND `city`='北京';
UPDATE `hotel` SET `ctrip_id`='1645746', `ctrip_url`='https://hotels.ctrip.com/hotels/1645746.html' WHERE `name`='三亚威阁大酒店' AND `city`='三亚';
UPDATE `hotel` SET `ctrip_id`='1444937', `ctrip_url`='https://hotels.ctrip.com/hotels/1444937.html' WHERE `name`='三亚南都商务酒店' AND `city`='三亚';
UPDATE `hotel` SET `ctrip_id`='6781451', `ctrip_url`='https://hotels.ctrip.com/hotels/6781451.html' WHERE `name`='三亚科宝酒店(解放路步行街店)' AND `city`='三亚';
UPDATE `hotel` SET `ctrip_id`='1687393', `ctrip_url`='https://hotels.ctrip.com/hotels/1687393.html' WHERE `name`='清雅主题酒店(三亚湾凤凰岛胜利购物广场店)' AND `city`='三亚';
UPDATE `hotel` SET `ctrip_id`='6503543', `ctrip_url`='https://hotels.ctrip.com/hotels/6503543.html' WHERE `name`='江南百悦商务大酒店(千古情店)' AND `city`='三亚';
UPDATE `hotel` SET `ctrip_id`='2877660', `ctrip_url`='https://hotels.ctrip.com/hotels/2877660.html' WHERE `name`='三亚金兰湾豪宅海景度假公寓(中海路分店)' AND `city`='三亚';
UPDATE `hotel` SET `ctrip_id`='1486657', `ctrip_url`='https://hotels.ctrip.com/hotels/1486657.html' WHERE `name`='三亚星悦度假酒店(千古情店)' AND `city`='三亚';
UPDATE `hotel` SET `ctrip_id`='1480855', `ctrip_url`='https://hotels.ctrip.com/hotels/1480855.html' WHERE `name`='三亚凯帝海景酒店' AND `city`='三亚';
UPDATE `hotel` SET `ctrip_id`='97132085', `ctrip_url`='https://hotels.ctrip.com/hotels/97132085.html' WHERE `name`='赣江之星快捷酒店(千古情店)' AND `city`='三亚';
UPDATE `hotel` SET `ctrip_id`='1497550', `ctrip_url`='https://hotels.ctrip.com/hotels/1497550.html' WHERE `name`='三亚君豪商务快捷酒店(商品街店)' AND `city`='三亚';
UPDATE `hotel` SET `ctrip_id`='783168', `ctrip_url`='https://hotels.ctrip.com/hotels/783168.html' WHERE `name`='虎跳峡大酒店' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='1716698', `ctrip_url`='https://hotels.ctrip.com/hotels/1716698.html' WHERE `name`='三亚悦访酒店(三亚湾椰梦长廊店)' AND `city`='三亚';
UPDATE `hotel` SET `ctrip_id`='1910980', `ctrip_url`='https://hotels.ctrip.com/hotels/1910980.html' WHERE `name`='爱丽思大酒店' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='1217153', `ctrip_url`='https://hotels.ctrip.com/hotels/1217153.html' WHERE `name`='丽江金威酒店' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='110242302', `ctrip_url`='https://hotels.ctrip.com/hotels/110242302.html' WHERE `name`='丽江古城聚源宾馆(古城区七星街店)' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='76379506', `ctrip_url`='https://hotels.ctrip.com/hotels/76379506.html' WHERE `name`='福瑞达酒店' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='106592557', `ctrip_url`='https://hotels.ctrip.com/hotels/106592557.html' WHERE `name`='雅纳时尚酒店' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='6975913', `ctrip_url`='https://hotels.ctrip.com/hotels/6975913.html' WHERE `name`='丽江和家宾馆(丽江古城大水车店)' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='755093', `ctrip_url`='https://hotels.ctrip.com/hotels/755093.html' WHERE `name`='华天大酒店' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='127797435', `ctrip_url`='https://hotels.ctrip.com/hotels/127797435.html' WHERE `name`='束河古镇见明月民宿' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='105722167', `ctrip_url`='https://hotels.ctrip.com/hotels/105722167.html' WHERE `name`='玉龙蓝天酒店(丽江高铁站店)' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='2088772', `ctrip_url`='https://hotels.ctrip.com/hotels/2088772.html' WHERE `name`='丽江双福酒店' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='2802714', `ctrip_url`='https://hotels.ctrip.com/hotels/2802714.html' WHERE `name`='民航蓝天酒店(福慧路)' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='874281', `ctrip_url`='https://hotels.ctrip.com/hotels/874281.html' WHERE `name`='多米连锁酒店(花马街店)' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='783157', `ctrip_url`='https://hotels.ctrip.com/hotels/783157.html' WHERE `name`='一品居客栈' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='1488582', `ctrip_url`='https://hotels.ctrip.com/hotels/1488582.html' WHERE `name`='雅悦酒店(成都锦华万达店)' AND `city`='成都';
UPDATE `hotel` SET `ctrip_id`='2299306', `ctrip_url`='https://hotels.ctrip.com/hotels/2299306.html' WHERE `name`='城市便捷酒店(成都西华店)' AND `city`='成都';
UPDATE `hotel` SET `ctrip_id`='2078016', `ctrip_url`='https://hotels.ctrip.com/hotels/2078016.html' WHERE `name`='丽江古城泉龙别院休闲客栈(木府店)' AND `city`='丽江';
UPDATE `hotel` SET `ctrip_id`='2037950', `ctrip_url`='https://hotels.ctrip.com/hotels/2037950.html' WHERE `name`='凯宾连锁酒店(成都青白江万达店)' AND `city`='成都';
UPDATE `hotel` SET `ctrip_id`='768559', `ctrip_url`='https://hotels.ctrip.com/hotels/768559.html' WHERE `name`='熊猫王子M酒店(成都新南门地铁站店)' AND `city`='成都';
UPDATE `hotel` SET `ctrip_id`='481100', `ctrip_url`='https://hotels.ctrip.com/hotels/481100.html' WHERE `name`='布丁严选酒店(火车东站牛市口地铁站店)' AND `city`='成都';
UPDATE `hotel` SET `ctrip_id`='1430980', `ctrip_url`='https://hotels.ctrip.com/hotels/1430980.html' WHERE `name`='99旅馆连锁(成都营门口店)' AND `city`='成都';
UPDATE `hotel` SET `ctrip_id`='2042974', `ctrip_url`='https://hotels.ctrip.com/hotels/2042974.html' WHERE `name`='天来花园酒店(成都国际商贸城店)' AND `city`='成都';
UPDATE `hotel` SET `ctrip_id`='803591', `ctrip_url`='https://hotels.ctrip.com/hotels/803591.html' WHERE `name`='OYO七里香大酒店(站北东街店)' AND `city`='成都';
UPDATE `hotel` SET `ctrip_id`='1525057', `ctrip_url`='https://hotels.ctrip.com/hotels/1525057.html' WHERE `name`='捷客酒店' AND `city`='成都';
UPDATE `hotel` SET `ctrip_id`='70861959', `ctrip_url`='https://hotels.ctrip.com/hotels/70861959.html' WHERE `name`='成都青柚共享酒店(文殊院骡马市地铁站店)' AND `city`='成都';
UPDATE `hotel` SET `ctrip_id`='8552458', `ctrip_url`='https://hotels.ctrip.com/hotels/8552458.html' WHERE `name`='成都万兴宾馆' AND `city`='成都';
UPDATE `hotel` SET `ctrip_id`='2315528', `ctrip_url`='https://hotels.ctrip.com/hotels/2315528.html' WHERE `name`='蓉港酒店(成都双流机场店)' AND `city`='成都';
UPDATE `hotel` SET `ctrip_id`='1432148', `ctrip_url`='https://hotels.ctrip.com/hotels/1432148.html' WHERE `name`='成都泓宇酒店' AND `city`='成都';
UPDATE `hotel` SET `ctrip_id`='133959087', `ctrip_url`='https://hotels.ctrip.com/hotels/133959087.html' WHERE `name`='江河青年旅社' AND `city`='杭州';
UPDATE `hotel` SET `ctrip_id`='12779723', `ctrip_url`='https://hotels.ctrip.com/hotels/12779723.html' WHERE `name`='蜂窝酒店(西湖南星桥地铁站店)' AND `city`='杭州';
UPDATE `hotel` SET `ctrip_id`='1308259', `ctrip_url`='https://hotels.ctrip.com/hotels/1308259.html' WHERE `name`='柠莱酒店(杭州店)' AND `city`='杭州';
UPDATE `hotel` SET `ctrip_id`='481282', `ctrip_url`='https://hotels.ctrip.com/hotels/481282.html' WHERE `name`='布丁酒店(杭州萧山博奥地铁站店)' AND `city`='杭州';
UPDATE `hotel` SET `ctrip_id`='2296968', `ctrip_url`='https://hotels.ctrip.com/hotels/2296968.html' WHERE `name`='杭州大众宾馆' AND `city`='杭州';
UPDATE `hotel` SET `ctrip_id`='6407628', `ctrip_url`='https://hotels.ctrip.com/hotels/6407628.html' WHERE `name`='时运商务酒店' AND `city`='杭州';
UPDATE `hotel` SET `ctrip_id`='25224996', `ctrip_url`='https://hotels.ctrip.com/hotels/25224996.html' WHERE `name`='杭州韵家酒店' AND `city`='杭州';
UPDATE `hotel` SET `ctrip_id`='1471020', `ctrip_url`='https://hotels.ctrip.com/hotels/1471020.html' WHERE `name`='泰至宾馆(杭州桂花西路地铁站店)' AND `city`='杭州';
UPDATE `hotel` SET `ctrip_id`='124714299', `ctrip_url`='https://hotels.ctrip.com/hotels/124714299.html' WHERE `name`='桥西有莳·美居公寓(杭州西湖区学院路地铁站店)' AND `city`='杭州';
UPDATE `hotel` SET `ctrip_id`='1434348', `ctrip_url`='https://hotels.ctrip.com/hotels/1434348.html' WHERE `name`='驿达精品酒店' AND `city`='杭州';
UPDATE `hotel` SET `ctrip_id`='1519312', `ctrip_url`='https://hotels.ctrip.com/hotels/1519312.html' WHERE `name`='杭州果派酒店' AND `city`='杭州';
UPDATE `hotel` SET `ctrip_id`='11087013', `ctrip_url`='https://hotels.ctrip.com/hotels/11087013.html' WHERE `name`='記憶旅行酒店(西湖店)' AND `city`='杭州';
UPDATE `hotel` SET `ctrip_id`='1397663', `ctrip_url`='https://hotels.ctrip.com/hotels/1397663.html' WHERE `name`='西安北站秦海公寓宾馆' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='1990662', `ctrip_url`='https://hotels.ctrip.com/hotels/1990662.html' WHERE `name`='西安润家宾馆(丈八北路地铁站店)' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='112901048', `ctrip_url`='https://hotels.ctrip.com/hotels/112901048.html' WHERE `name`='西安鑫怡宾馆(付村花园店)' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='1476015', `ctrip_url`='https://hotels.ctrip.com/hotels/1476015.html' WHERE `name`='杭州尼可城市酒店' AND `city`='杭州';
UPDATE `hotel` SET `ctrip_id`='73666410', `ctrip_url`='https://hotels.ctrip.com/hotels/73666410.html' WHERE `name`='西安丰阳宾馆(三桥地铁站店)' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='1253549', `ctrip_url`='https://hotels.ctrip.com/hotels/1253549.html' WHERE `name`='西安大林宾馆' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='435118', `ctrip_url`='https://hotels.ctrip.com/hotels/435118.html' WHERE `name`='長·安丨Boutique·铁通精品商务酒店(西安小寨电子科技大学店)' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='6755838', `ctrip_url`='https://hotels.ctrip.com/hotels/6755838.html' WHERE `name`='西安金悦宾馆' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='134670830', `ctrip_url`='https://hotels.ctrip.com/hotels/134670830.html' WHERE `name`='考拉青年旅舍(文艺路地铁站店)' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='100334377', `ctrip_url`='https://hotels.ctrip.com/hotels/100334377.html' WHERE `name`='西安聚华宾馆(太白南路地铁站店)' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='44228833', `ctrip_url`='https://hotels.ctrip.com/hotels/44228833.html' WHERE `name`='OYO西安雅鑫宾馆' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='2204740', `ctrip_url`='https://hotels.ctrip.com/hotels/2204740.html' WHERE `name`='西安雅安宾馆(付村站地铁站店)' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='1051619', `ctrip_url`='https://hotels.ctrip.com/hotels/1051619.html' WHERE `name`='西安高新芙蓉宾馆(付村花园店)' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='4070164', `ctrip_url`='https://hotels.ctrip.com/hotels/4070164.html' WHERE `name`='西安华庭宾馆(西安火车站店)' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='2023107', `ctrip_url`='https://hotels.ctrip.com/hotels/2023107.html' WHERE `name`='祥云宾馆(西安凤城一路店)' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='4823013', `ctrip_url`='https://hotels.ctrip.com/hotels/4823013.html' WHERE `name`='厦门闽祥公寓' AND `city`='厦门';
UPDATE `hotel` SET `ctrip_id`='1463504', `ctrip_url`='https://hotels.ctrip.com/hotels/1463504.html' WHERE `name`='金意酒店(西工程大·西科大临潼校区地铁站店)' AND `city`='西安';
UPDATE `hotel` SET `ctrip_id`='2582476', `ctrip_url`='https://hotels.ctrip.com/hotels/2582476.html' WHERE `name`='厦门筱金酒店' AND `city`='厦门';
UPDATE `hotel` SET `ctrip_id`='2309440', `ctrip_url`='https://hotels.ctrip.com/hotels/2309440.html' WHERE `name`='易夏公寓(厦门后埔地铁站店)' AND `city`='厦门';
UPDATE `hotel` SET `ctrip_id`='2301227', `ctrip_url`='https://hotels.ctrip.com/hotels/2301227.html' WHERE `name`='锦江之星(厦门集美杏林店)' AND `city`='厦门';
UPDATE `hotel` SET `ctrip_id`='107220908', `ctrip_url`='https://hotels.ctrip.com/hotels/107220908.html' WHERE `name`='和星公寓(厦门高崎国际机场湖里创新园地铁站店)' AND `city`='厦门';
UPDATE `hotel` SET `ctrip_id`='800277', `ctrip_url`='https://hotels.ctrip.com/hotels/800277.html' WHERE `name`='7天酒店(厦门同安乐海城市广场店)' AND `city`='厦门';
UPDATE `hotel` SET `ctrip_id`='1877465', `ctrip_url`='https://hotels.ctrip.com/hotels/1877465.html' WHERE `name`='厦门欣来宾馆(厦门火车站万象城店)' AND `city`='厦门';
UPDATE `hotel` SET `ctrip_id`='1860911', `ctrip_url`='https://hotels.ctrip.com/hotels/1860911.html' WHERE `name`='锐枫酒店(厦门同安城南BRT站店)' AND `city`='厦门';
UPDATE `hotel` SET `ctrip_id`='118025698', `ctrip_url`='https://hotels.ctrip.com/hotels/118025698.html' WHERE `name`='厦门铂曼海景酒店' AND `city`='厦门';
UPDATE `hotel` SET `ctrip_id`='85588963', `ctrip_url`='https://hotels.ctrip.com/hotels/85588963.html' WHERE `name`='双湖民宿(厦门北站店)' AND `city`='厦门';
UPDATE `hotel` SET `ctrip_id`='6882784', `ctrip_url`='https://hotels.ctrip.com/hotels/6882784.html' WHERE `name`='OYO全洲商务酒店(祥平街道店)' AND `city`='厦门';
UPDATE `hotel` SET `ctrip_id`='37893643', `ctrip_url`='https://hotels.ctrip.com/hotels/37893643.html' WHERE `name`='厦门君临致远旅社' AND `city`='厦门';
UPDATE `hotel` SET `ctrip_id`='2107442', `ctrip_url`='https://hotels.ctrip.com/hotels/2107442.html' WHERE `name`='星豪鸿精品酒店(英利国际时代天街店)' AND `city`='重庆';
UPDATE `hotel` SET `ctrip_id`='135677617', `ctrip_url`='https://hotels.ctrip.com/hotels/135677617.html' WHERE `name`='安厦轻居(厦门翔安国际机场店)' AND `city`='厦门';
UPDATE `hotel` SET `ctrip_id`='1747628', `ctrip_url`='https://hotels.ctrip.com/hotels/1747628.html' WHERE `name`='重庆金阳光宾馆' AND `city`='重庆';
UPDATE `hotel` SET `ctrip_id`='1512027', `ctrip_url`='https://hotels.ctrip.com/hotels/1512027.html' WHERE `name`='江畔假日酒店' AND `city`='重庆';
UPDATE `hotel` SET `ctrip_id`='6826709', `ctrip_url`='https://hotels.ctrip.com/hotels/6826709.html' WHERE `name`='杰友酒店(开州新世纪百货店)' AND `city`='重庆';
UPDATE `hotel` SET `ctrip_id`='83128507', `ctrip_url`='https://hotels.ctrip.com/hotels/83128507.html' WHERE `name`='扬际悦朋酒店(解放碑店)' AND `city`='重庆';
UPDATE `hotel` SET `ctrip_id`='1353686', `ctrip_url`='https://hotels.ctrip.com/hotels/1353686.html' WHERE `name`='黔江金港湾商务酒店' AND `city`='重庆';
UPDATE `hotel` SET `ctrip_id`='1402376', `ctrip_url`='https://hotels.ctrip.com/hotels/1402376.html' WHERE `name`='金鼓楼酒店' AND `city`='重庆';
UPDATE `hotel` SET `ctrip_id`='2302160', `ctrip_url`='https://hotels.ctrip.com/hotels/2302160.html' WHERE `name`='双星宾馆(双星大道)' AND `city`='重庆';
UPDATE `hotel` SET `ctrip_id`='680137', `ctrip_url`='https://hotels.ctrip.com/hotels/680137.html' WHERE `name`='斯普兰精品酒店(江北国际机场店渝北广场地铁站店)' AND `city`='重庆';
UPDATE `hotel` SET `ctrip_id`='106583865', `ctrip_url`='https://hotels.ctrip.com/hotels/106583865.html' WHERE `name`='绿梦酒店(重庆江北国际机场双龙地铁站店)' AND `city`='重庆';
UPDATE `hotel` SET `ctrip_id`='1892132', `ctrip_url`='https://hotels.ctrip.com/hotels/1892132.html' WHERE `name`='简遇·JianYu星澜美宿(尖顶坡地铁站龙湖U城店)' AND `city`='重庆';
UPDATE `hotel` SET `ctrip_id`='134547538', `ctrip_url`='https://hotels.ctrip.com/hotels/134547538.html' WHERE `name`='安于海青年公寓(海港大厦店)' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='1908754', `ctrip_url`='https://hotels.ctrip.com/hotels/1908754.html' WHERE `name`='凯风商务酒店(重庆南坪步行街店)' AND `city`='重庆';
UPDATE `hotel` SET `ctrip_id`='134016299', `ctrip_url`='https://hotels.ctrip.com/hotels/134016299.html' WHERE `name`='锦瑞·高奢青年旅舍' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='130510593', `ctrip_url`='https://hotels.ctrip.com/hotels/130510593.html' WHERE `name`='可欣客家公寓(深圳北站店)' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='70779356', `ctrip_url`='https://hotels.ctrip.com/hotels/70779356.html' WHERE `name`='深圳龙兴宾馆' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='133845963', `ctrip_url`='https://hotels.ctrip.com/hotels/133845963.html' WHERE `name`='星屿青年旅舍(南油地铁站店)' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='4356414', `ctrip_url`='https://hotels.ctrip.com/hotels/4356414.html' WHERE `name`='深圳乐福宾馆' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='134172647', `ctrip_url`='https://hotels.ctrip.com/hotels/134172647.html' WHERE `name`='红苹果舍友帮青年公寓(翻身地铁站店)' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='5641829', `ctrip_url`='https://hotels.ctrip.com/hotels/5641829.html' WHERE `name`='深诚青年公寓(园岭地铁站店)' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='4331084', `ctrip_url`='https://hotels.ctrip.com/hotels/4331084.html' WHERE `name`='深圳华昌时尚宾馆' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='2364540', `ctrip_url`='https://hotels.ctrip.com/hotels/2364540.html' WHERE `name`='深圳天泉宾馆' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='134280240', `ctrip_url`='https://hotels.ctrip.com/hotels/134280240.html' WHERE `name`='温庭里青年旅社' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='1102779', `ctrip_url`='https://hotels.ctrip.com/hotels/1102779.html' WHERE `name`='新辉宾馆(盐田中英街店)' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='104816747', `ctrip_url`='https://hotels.ctrip.com/hotels/104816747.html' WHERE `name`='深圳沙井黄埔平价旅馆' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='6053097', `ctrip_url`='https://hotels.ctrip.com/hotels/6053097.html' WHERE `name`='深圳云中天商务宾馆' AND `city`='深圳';
UPDATE `hotel` SET `ctrip_id`='132382470', `ctrip_url`='https://hotels.ctrip.com/hotels/132382470.html' WHERE `name`='南京柚柚民宿(雨花台吾悦广场店)' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='992920', `ctrip_url`='https://hotels.ctrip.com/hotels/992920.html' WHERE `name`='南京顺心宾馆(镇北路店)' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='127001823', `ctrip_url`='https://hotels.ctrip.com/hotels/127001823.html' WHERE `name`='欧凯大酒店(高淳店)' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='60623312', `ctrip_url`='https://hotels.ctrip.com/hotels/60623312.html' WHERE `name`='天福宾馆(溧水地铁站店)' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='2469281', `ctrip_url`='https://hotels.ctrip.com/hotels/2469281.html' WHERE `name`='南京丽强宾馆(通济街商业广场店)' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='1376585', `ctrip_url`='https://hotels.ctrip.com/hotels/1376585.html' WHERE `name`='南京文翠宾馆' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='5376302', `ctrip_url`='https://hotels.ctrip.com/hotels/5376302.html' WHERE `name`='南京君乐宾馆' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='80568153', `ctrip_url`='https://hotels.ctrip.com/hotels/80568153.html' WHERE `name`='旭海宾馆' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='5374784', `ctrip_url`='https://hotels.ctrip.com/hotels/5374784.html' WHERE `name`='文润宾馆(南京文体路店)' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='69473636', `ctrip_url`='https://hotels.ctrip.com/hotels/69473636.html' WHERE `name`='新大新宾馆(镇北路店)' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='892560', `ctrip_url`='https://hotels.ctrip.com/hotels/892560.html' WHERE `name`='登泰宾馆(南京火车站红山动物园店)' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='44186993', `ctrip_url`='https://hotels.ctrip.com/hotels/44186993.html' WHERE `name`='南京茯苓宾馆(夫子庙步行街店)' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='10475121', `ctrip_url`='https://hotels.ctrip.com/hotels/10475121.html' WHERE `name`='星际青年旅舍(南京夫子庙秦淮河店)' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='78350183', `ctrip_url`='https://hotels.ctrip.com/hotels/78350183.html' WHERE `name`='百惠宾馆(东屏街)' AND `city`='南京';
UPDATE `hotel` SET `ctrip_id`='1962465', `ctrip_url`='https://hotels.ctrip.com/hotels/1962465.html' WHERE `name`='常熟佳鑫时尚宾馆' AND `city`='苏州';
UPDATE `hotel` SET `ctrip_id`='1536245', `ctrip_url`='https://hotels.ctrip.com/hotels/1536245.html' WHERE `name`='昆山天伦宾馆' AND `city`='苏州';
UPDATE `hotel` SET `ctrip_id`='6037780', `ctrip_url`='https://hotels.ctrip.com/hotels/6037780.html' WHERE `name`='张家港港城宾馆(曼巴特广场店)' AND `city`='苏州';
UPDATE `hotel` SET `ctrip_id`='4332185', `ctrip_url`='https://hotels.ctrip.com/hotels/4332185.html' WHERE `name`='水乡旅馆' AND `city`='苏州';
UPDATE `hotel` SET `ctrip_id`='1228869', `ctrip_url`='https://hotels.ctrip.com/hotels/1228869.html' WHERE `name`='苏州春秋宾馆' AND `city`='苏州';
UPDATE `hotel` SET `ctrip_id`='1485522', `ctrip_url`='https://hotels.ctrip.com/hotels/1485522.html' WHERE `name`='昆山鑫龙宾馆(青阳北路店)' AND `city`='苏州';
UPDATE `hotel` SET `ctrip_id`='72180373', `ctrip_url`='https://hotels.ctrip.com/hotels/72180373.html' WHERE `name`='金城宾馆' AND `city`='苏州';
UPDATE `hotel` SET `ctrip_id`='6774868', `ctrip_url`='https://hotels.ctrip.com/hotels/6774868.html' WHERE `name`='苏州月古宾馆' AND `city`='苏州';
UPDATE `hotel` SET `ctrip_id`='1542567', `ctrip_url`='https://hotels.ctrip.com/hotels/1542567.html' WHERE `name`='昆山月雅宾馆' AND `city`='苏州';
UPDATE `hotel` SET `ctrip_id`='2080921', `ctrip_url`='https://hotels.ctrip.com/hotels/2080921.html' WHERE `name`='祥瑞宾馆(迎春路店)' AND `city`='苏州';
UPDATE `hotel` SET `ctrip_id`='1681635', `ctrip_url`='https://hotels.ctrip.com/hotels/1681635.html' WHERE `name`='苏州宇鹏酒店(木渎古镇店)' AND `city`='苏州';
UPDATE `hotel` SET `ctrip_id`='80150704', `ctrip_url`='https://hotels.ctrip.com/hotels/80150704.html' WHERE `name`='暖意居' AND `city`='苏州';
UPDATE `hotel` SET `ctrip_id`='824910', `ctrip_url`='https://hotels.ctrip.com/hotels/824910.html' WHERE `name`='大理金港酒店' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='4336189', `ctrip_url`='https://hotels.ctrip.com/hotels/4336189.html' WHERE `name`='大理绿风酒店' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='5244089', `ctrip_url`='https://hotels.ctrip.com/hotels/5244089.html' WHERE `name`='玉龙听海酒店(大关邑村兴盛北路店)' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='1958865', `ctrip_url`='https://hotels.ctrip.com/hotels/1958865.html' WHERE `name`='鹤庆华泰酒店' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='5371722', `ctrip_url`='https://hotels.ctrip.com/hotels/5371722.html' WHERE `name`='梦祥酒店(大理高铁站店)' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='85083738', `ctrip_url`='https://hotels.ctrip.com/hotels/85083738.html' WHERE `name`='朝阳宾馆(鹤阳东路店)' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='105595522', `ctrip_url`='https://hotels.ctrip.com/hotels/105595522.html' WHERE `name`='海川酒店(大理高铁站店)' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='6519909', `ctrip_url`='https://hotels.ctrip.com/hotels/6519909.html' WHERE `name`='鸡足山宾馆' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='123330576', `ctrip_url`='https://hotels.ctrip.com/hotels/123330576.html' WHERE `name`='南涧青年旅舍' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='6740707', `ctrip_url`='https://hotels.ctrip.com/hotels/6740707.html' WHERE `name`='大理云贵酒店' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='1376210', `ctrip_url`='https://hotels.ctrip.com/hotels/1376210.html' WHERE `name`='美伦酒店(风盛路)' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='1371917', `ctrip_url`='https://hotels.ctrip.com/hotels/1371917.html' WHERE `name`='大理印象酒店' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='819627', `ctrip_url`='https://hotels.ctrip.com/hotels/819627.html' WHERE `name`='大理银华酒店(火车站店)' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='6655332', `ctrip_url`='https://hotels.ctrip.com/hotels/6655332.html' WHERE `name`='巍山归去来智能酒店(大仓店)' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='846784', `ctrip_url`='https://hotels.ctrip.com/hotels/846784.html' WHERE `name`='桂林德顺德宾馆(金水湾花园境界店)' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='931896', `ctrip_url`='https://hotels.ctrip.com/hotels/931896.html' WHERE `name`='幸福宾馆(昭州医院西)' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='1308896', `ctrip_url`='https://hotels.ctrip.com/hotels/1308896.html' WHERE `name`='资源鸿福宾馆' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='1327383', `ctrip_url`='https://hotels.ctrip.com/hotels/1327383.html' WHERE `name`='千禧商务宾馆(锦兴名食街)' AND `city`='大理';
UPDATE `hotel` SET `ctrip_id`='917200', `ctrip_url`='https://hotels.ctrip.com/hotels/917200.html' WHERE `name`='桂林源丰宾馆(桂林理工大学屏风校区店)' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='927548', `ctrip_url`='https://hotels.ctrip.com/hotels/927548.html' WHERE `name`='桂林青美宾馆(青禾美邦国际家居店)' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='928017', `ctrip_url`='https://hotels.ctrip.com/hotels/928017.html' WHERE `name`='桂林天景宾馆(七星公园店)' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='1285692', `ctrip_url`='https://hotels.ctrip.com/hotels/1285692.html' WHERE `name`='一家宾馆(桂林电子科技大学金鸡岭校区店)' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='924028', `ctrip_url`='https://hotels.ctrip.com/hotels/924028.html' WHERE `name`='桂林凯旋门宾馆(火车北站店)' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='1292495', `ctrip_url`='https://hotels.ctrip.com/hotels/1292495.html' WHERE `name`='君林宾馆(桂林电子科技大学店)' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='1636925', `ctrip_url`='https://hotels.ctrip.com/hotels/1636925.html' WHERE `name`='兴安友谊宾馆' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='924414', `ctrip_url`='https://hotels.ctrip.com/hotels/924414.html' WHERE `name`='宏发宾馆(桂林北站店)' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='1093236', `ctrip_url`='https://hotels.ctrip.com/hotels/1093236.html' WHERE `name`='灵川灵鸿快捷酒店' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='6843946', `ctrip_url`='https://hotels.ctrip.com/hotels/6843946.html' WHERE `name`='福星宾馆(桂林临桂店)' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='1488720', `ctrip_url`='https://hotels.ctrip.com/hotels/1488720.html' WHERE `name`='青岛馨悦达宾馆' AND `city`='青岛';
UPDATE `hotel` SET `ctrip_id`='1946082', `ctrip_url`='https://hotels.ctrip.com/hotels/1946082.html' WHERE `name`='胶州世博商务宾馆' AND `city`='青岛';
UPDATE `hotel` SET `ctrip_id`='927149', `ctrip_url`='https://hotels.ctrip.com/hotels/927149.html' WHERE `name`='隐月宾馆(桂林东西巷店)' AND `city`='桂林';
UPDATE `hotel` SET `ctrip_id`='5892083', `ctrip_url`='https://hotels.ctrip.com/hotels/5892083.html' WHERE `name`='青岛盛世豪庭商务宾馆(青岛长途汽车站店)' AND `city`='青岛';
UPDATE `hotel` SET `ctrip_id`='1826974', `ctrip_url`='https://hotels.ctrip.com/hotels/1826974.html' WHERE `name`='金海岸宾馆(台东步行街店)' AND `city`='青岛';
UPDATE `hotel` SET `ctrip_id`='2029724', `ctrip_url`='https://hotels.ctrip.com/hotels/2029724.html' WHERE `name`='青岛米澜阳光宾馆' AND `city`='青岛';
UPDATE `hotel` SET `ctrip_id`='994153', `ctrip_url`='https://hotels.ctrip.com/hotels/994153.html' WHERE `name`='如家酒店·neo(青岛北站地铁站店)' AND `city`='青岛';
UPDATE `hotel` SET `ctrip_id`='891096', `ctrip_url`='https://hotels.ctrip.com/hotels/891096.html' WHERE `name`='海邸优舍酒店(青岛北站君峰路地铁站店)' AND `city`='青岛';
UPDATE `hotel` SET `ctrip_id`='8164438', `ctrip_url`='https://hotels.ctrip.com/hotels/8164438.html' WHERE `name`='青岛娈翠旅馆' AND `city`='青岛';
UPDATE `hotel` SET `ctrip_id`='1686773', `ctrip_url`='https://hotels.ctrip.com/hotels/1686773.html' WHERE `name`='青岛悦聚苑商务宾馆' AND `city`='青岛';
UPDATE `hotel` SET `ctrip_id`='1344327', `ctrip_url`='https://hotels.ctrip.com/hotels/1344327.html' WHERE `name`='青岛万豪商务宾馆(台东步行街店)' AND `city`='青岛';
UPDATE `hotel` SET `ctrip_id`='6851497', `ctrip_url`='https://hotels.ctrip.com/hotels/6851497.html' WHERE `name`='青岛亿通商务宾馆' AND `city`='青岛';
UPDATE `hotel` SET `ctrip_id`='1481149', `ctrip_url`='https://hotels.ctrip.com/hotels/1481149.html' WHERE `name`='青岛雅月居宾馆(李村地铁站万年泉路地铁站店)' AND `city`='青岛';
UPDATE `hotel` SET `ctrip_id`='5247594', `ctrip_url`='https://hotels.ctrip.com/hotels/5247594.html' WHERE `name`='时代商务宾馆(常州路)' AND `city`='青岛';
UPDATE `hotel` SET `ctrip_id`='448817', `ctrip_url`='https://hotels.ctrip.com/hotels/448817.html' WHERE `name`='通怡商务酒店(昆明火车站店)' AND `city`='昆明';
UPDATE `hotel` SET `ctrip_id`='6870502', `ctrip_url`='https://hotels.ctrip.com/hotels/6870502.html' WHERE `name`='昆明欣勇宾馆' AND `city`='昆明';
UPDATE `hotel` SET `ctrip_id`='6870489', `ctrip_url`='https://hotels.ctrip.com/hotels/6870489.html' WHERE `name`='昆明如意家酒店(珥季路地铁站店)' AND `city`='昆明';
UPDATE `hotel` SET `ctrip_id`='6824548', `ctrip_url`='https://hotels.ctrip.com/hotels/6824548.html' WHERE `name`='航杰快捷酒店(小屯地铁站店)' AND `city`='昆明';
UPDATE `hotel` SET `ctrip_id`='9586386', `ctrip_url`='https://hotels.ctrip.com/hotels/9586386.html' WHERE `name`='千旺宾馆(昆明经济管理学院海源校区店)' AND `city`='昆明';
UPDATE `hotel` SET `ctrip_id`='2299546', `ctrip_url`='https://hotels.ctrip.com/hotels/2299546.html' WHERE `name`='英伦酒店(云大医院店)' AND `city`='昆明';
UPDATE `hotel` SET `ctrip_id`='1703157', `ctrip_url`='https://hotels.ctrip.com/hotels/1703157.html' WHERE `name`='701快捷酒店(昆明第二附属医院)' AND `city`='昆明';
UPDATE `hotel` SET `ctrip_id`='54648372', `ctrip_url`='https://hotels.ctrip.com/hotels/54648372.html' WHERE `name`='昆明嘉乐佳宾馆' AND `city`='昆明';
UPDATE `hotel` SET `ctrip_id`='746645', `ctrip_url`='https://hotels.ctrip.com/hotels/746645.html' WHERE `name`='明珠智能酒店' AND `city`='昆明';
UPDATE `hotel` SET `ctrip_id`='6843142', `ctrip_url`='https://hotels.ctrip.com/hotels/6843142.html' WHERE `name`='昆明君再来宾馆' AND `city`='昆明';
UPDATE `hotel` SET `ctrip_id`='1319458', `ctrip_url`='https://hotels.ctrip.com/hotels/1319458.html' WHERE `name`='东成宾馆(王家巷)' AND `city`='昆明';
UPDATE `hotel` SET `ctrip_id`='28071538', `ctrip_url`='https://hotels.ctrip.com/hotels/28071538.html' WHERE `name`='高德宾馆(北部汽车客运站店)' AND `city`='昆明';

-- ---------- 4. 兼容旧链路：把已确认的携程详情页写回 meituan_url ----------
-- 前端 utils/ctrip.ts 会识别 /hotels/<id>.html 并直达；未匹配的仍保留美团搜索链接兜底
UPDATE `hotel` SET `meituan_url` = `ctrip_url`
 WHERE `ctrip_url` IS NOT NULL AND (`meituan_url` IS NULL OR `meituan_url` NOT LIKE '%ctrip%');

-- ---------- 5. 校验 ----------
SELECT COUNT(*) AS total,
       SUM(`ctrip_id` IS NOT NULL) AS with_ctrip,
       ROUND(SUM(`ctrip_id` IS NOT NULL)/COUNT(*)*100,1) AS pct
FROM `hotel`;

-- ---------- 附：待人工复核（默认不执行） ----------
-- [名近全同但分店可能不同(1.6km)] 里白酒店(广州上下九彩虹桥地铁站店)(广州) => 里白酒店(广州北京路步行街中山纪念堂店) (1.559km)
-- UPDATE `hotel` SET `ctrip_id`='134622921', `ctrip_url`='https://hotels.ctrip.com/hotels/134622921.html', `meituan_url`='https://hotels.ctrip.com/hotels/134622921.html' WHERE `name`='里白酒店(广州上下九彩虹桥地铁站店)' AND `city`='广州';
-- [1km内名似0.47] 三亚湾海忆时光海景公寓(三亚湾椰梦长廊店)(三亚) => 三亚天涯屿海时光海景公寓(椰梦长廊店) (0.683km)
-- UPDATE `hotel` SET `ctrip_id`='122872779', `ctrip_url`='https://hotels.ctrip.com/hotels/122872779.html', `meituan_url`='https://hotels.ctrip.com/hotels/122872779.html' WHERE `name`='三亚湾海忆时光海景公寓(三亚湾椰梦长廊店)' AND `city`='三亚';
-- [名近全同但分店可能不同(2.5km)] 里白酒店(南京夫子庙愚园景区店)(南京) => 里白酒店(南京夫子庙秦淮风光带店) (2.506km)
-- UPDATE `hotel` SET `ctrip_id`='133397151', `ctrip_url`='https://hotels.ctrip.com/hotels/133397151.html', `meituan_url`='https://hotels.ctrip.com/hotels/133397151.html' WHERE `name`='里白酒店(南京夫子庙愚园景区店)' AND `city`='南京';
-- [1km内名似0.33] 阳朔金豪酒店(千古情西街店)(桂林) => 阳朔墟里酒店(阳朔西街千古情景区店) (0.458km)
-- UPDATE `hotel` SET `ctrip_id`='130101659', `ctrip_url`='https://hotels.ctrip.com/hotels/130101659.html', `meituan_url`='https://hotels.ctrip.com/hotels/130101659.html' WHERE `name`='阳朔金豪酒店(千古情西街店)' AND `city`='桂林';
-- [1km内名似0.40] 如家快捷酒店(青岛栈桥人民会堂地铁站龙口路店)(青岛) => 如家派柏·云酒店(青岛栈桥地铁站店) (0.982km)
-- UPDATE `hotel` SET `ctrip_id`='797452', `ctrip_url`='https://hotels.ctrip.com/hotels/797452.html', `meituan_url`='https://hotels.ctrip.com/hotels/797452.html' WHERE `name`='如家快捷酒店(青岛栈桥人民会堂地铁站龙口路店)' AND `city`='青岛';
