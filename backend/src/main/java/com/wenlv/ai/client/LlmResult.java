package com.wenlv.ai.client;

/**
 * LLM 调用结果。
 */
public record LlmResult(String content, int tokens) {
}