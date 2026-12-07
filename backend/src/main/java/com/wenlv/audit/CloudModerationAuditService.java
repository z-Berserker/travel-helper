package com.wenlv.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * 【华为云接入-Moderation实现】仅在 cloud profile 生效。
 * TODO 接入内容审核 Moderation 的文本检测接口，当前返回安全并记录日志。
 */
@Service
@Profile("cloud")
public class CloudModerationAuditService implements ContentAuditService {

    private static final Logger log = LoggerFactory.getLogger(CloudModerationAuditService.class);

    @Override
    public boolean isSafe(String text) {
        if (text == null || text.isBlank()) {
            return true;
        }
        log.info("Moderation 尚未接入，暂时放行文本长度 {}", text.length());
        return true;
    }
}