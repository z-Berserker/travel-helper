package com.wenlv.audit;

/**
 * 【华为云接入-内容审核预留】本地用敏感词，云端预留 Moderation。
 */
public interface ContentAuditService {

    /**
     * 文本是否安全。
     */
    boolean isSafe(String text);
}