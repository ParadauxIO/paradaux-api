package io.paradaux.api.services.impl;

import io.paradaux.api.services.RateLimitingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RateLimitingServiceImpl implements RateLimitingService {

    static final long TIME_WINDOW_MS = 60_000; // 1 min
    static final int MAX_REQUESTS = 75;

    /**
     * Fixed-window counter. INCR and the expiry are applied in one script so a
     * key can never be left without a TTL (which would block a client forever),
     * and memory per client stays constant however many requests it sends.
     */
    private static final RedisScript<Long> INCREMENT = new DefaultRedisScript<>("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then
                redis.call('PEXPIRE', KEYS[1], ARGV[1])
            end
            return count
            """, Long.class);

    private final StringRedisTemplate redisTemplate;

    @Override
    public boolean isAllowed(String key) {
        try {
            Long count = redisTemplate.execute(INCREMENT, List.of("rate:" + key), String.valueOf(TIME_WINDOW_MS));
            log.debug("Rate limiter check for key: {}, count: {}", key, count);
            return count == null || count <= MAX_REQUESTS;
        } catch (RuntimeException e) {
            // Fail open: a Redis outage must not take the whole API down with it.
            log.warn("Rate limiter unavailable, allowing request: {}", e.toString());
            return true;
        }
    }
}
