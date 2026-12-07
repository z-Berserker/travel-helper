package com.wenlv.ai.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * AI 对话请求。
 */
public record ChatRequest(
        Long sessionId,
        @NotBlank(message = "请输入对话内容") String message) {
}