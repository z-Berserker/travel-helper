package com.wenlv.ai.dto;

/**
 * AI 对话响应。
 */
public record ChatResponse(Long sessionId, String answer, boolean degraded, String model) {
}