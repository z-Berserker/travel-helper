package com.wenlv.cache;

import java.time.Duration;

/**
 * 【华为云接入-缓存接口】本地用内存实现，云端用 DCS Redis 实现。
 */
public interface CacheService {

    void set(String key, String value, Duration ttl);

    String get(String key);

    void delete(String key);

    boolean exists(String key);

    long increment(String key, long delta);
}