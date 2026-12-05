package com.wenlv.audit;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 【华为云接入-内容审核本地实现】简单敏感词校验，保证本地零依赖可用。
 */
@Service
@Profile("local")
public class LocalContentAuditService implements ContentAuditService {

    private static final List<String> BLOCK_WORDS = List.of(
            "赌博", "诈骗", "违法", "暴力", "色情"
    );

    @Override
    public boolean isSafe(String text) {
        if (text == null || text.isBlank()) {
            return true;
        }
        return BLOCK_WORDS.stream().noneMatch(text::contains);
    }
}