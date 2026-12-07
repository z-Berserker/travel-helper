-- ============================================================
-- 30_景区评论与打卡.sql
-- 新增景区评论表 + 打卡足迹表（建在 tourism 主数据源所在的库，与 attraction 同库）
-- 执行方式：mysql -u<user> -p <database> < 30_景区评论与打卡.sql
-- ============================================================

-- 景区评论表
CREATE TABLE IF NOT EXISTS `attraction_review` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `attraction_id` BIGINT       NOT NULL                COMMENT '景区ID',
    `user_id`       BIGINT       NOT NULL                COMMENT '评论人用户ID',
    `user_name`     VARCHAR(64)  DEFAULT NULL            COMMENT '评论人昵称（展示用）',
    `rating`        DECIMAL(2,1) NOT NULL DEFAULT 5.0    COMMENT '评分 0~5',
    `content`       TEXT                                  COMMENT '评论内容',
    `create_time`   DATETIME     DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `deleted`       TINYINT      NOT NULL DEFAULT 0      COMMENT '逻辑删除 0/1',
    PRIMARY KEY (`id`),
    KEY `idx_attraction_review_attr` (`attraction_id`),
    KEY `idx_attraction_review_user` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '景区评论表';

-- 打卡足迹表：同一用户同一景区仅一条（取消打卡为物理删除，无逻辑删除字段）
CREATE TABLE IF NOT EXISTS `attraction_visit` (
    `id`            BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`       BIGINT      NOT NULL                COMMENT '用户ID',
    `attraction_id` BIGINT      NOT NULL                COMMENT '景区ID',
    `visit_date`    DATE        DEFAULT NULL            COMMENT '打卡日期',
    `create_time`   DATETIME    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_attraction` (`user_id`, `attraction_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = '景区打卡足迹表';
