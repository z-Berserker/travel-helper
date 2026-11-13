package com.wenlv.voice;

/**
 * 【华为云接入-语音预留】语音交互 SIS 的 TTS/ASR 接口。
 * 本期只定义接口，不提供实现；V1 接入 SIS 后再补实现类。
 */
public interface AiVoiceService {

    /**
     * 文本转语音，返回音频 URL。
     */
    String synthesize(String text);

    /**
     * 语音转文本。
     */
    String recognize(byte[] audio);
}