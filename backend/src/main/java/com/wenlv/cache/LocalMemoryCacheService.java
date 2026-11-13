package com.wenlv.cache;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 【华为云接入-缓存本地实现】无需 Redis 即可启动，适用于 local profile。
 */
@Service
@Profile("local")
public class LocalMemoryCacheService implements CacheService {

    private final Map<String, Entry> store = new ConcurrentHashMap<>();

    @Override
    public void set(String key, String value, Duration ttl) {
        store.put(key, new Entry(value, Instant.now().plus(ttl)));
    }

    @Override
    public String get(String key) {
        Entry entry = store.get(key);
        if (entry == null) {
            return null;
        }
        if (entry.expireAt.isBefore(Instant.now())) {
            store.remove(key);
            return null;
        }
        return entry.value;
    }

    @Override
    public void delete(String key) {
        store.remove(key);
    }

    @Override
    public boolean exists(String key) {
        return get(key) != null;
    }

    @Override
    public synchronized long increment(String key, long delta) {
        Entry entry = store.get(key);
        long current = 0L;
        Instant expireAt = Instant.now().plus(Duration.ofHours(1));
        if (entry != null && entry.expireAt.isAfter(Instant.now())) {
            current = Long.parseLong(entry.value);
            expireAt = entry.expireAt;
        }
        long next = current + delta;
        store.put(key, new Entry(String.valueOf(next), expireAt));
        return next;
    }

    private static class Entry {
        private final String value;
        private final Instant expireAt;
        private final AtomicLong counter = new AtomicLong();

        private Entry(String value, Instant expireAt) {
            this.value = value;
            this.expireAt = expireAt;
            this.counter.set(0);
        }
    }
}