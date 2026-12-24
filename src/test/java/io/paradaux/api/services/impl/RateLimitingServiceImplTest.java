package io.paradaux.api.services.impl;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RateLimitingServiceImplTest {

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final RateLimitingServiceImpl rateLimiter = new RateLimitingServiceImpl(redis);

    @Test
    void allowsUpToTheLimitAndBlocksBeyondIt() {
        counterReturns(1L);
        assertThat(rateLimiter.isAllowed("203.0.113.9")).isTrue();

        counterReturns((long) RateLimitingServiceImpl.MAX_REQUESTS);
        assertThat(rateLimiter.isAllowed("203.0.113.9")).isTrue();

        counterReturns(RateLimitingServiceImpl.MAX_REQUESTS + 1L);
        assertThat(rateLimiter.isAllowed("203.0.113.9")).isFalse();
    }

    @Test
    void countsEachClientUnderItsOwnKeyWithTheWindowAsExpiry() {
        when(redis.execute(any(RedisScript.class), eq(List.of("rate:203.0.113.9")), eq("60000"))).thenReturn(76L);
        when(redis.execute(any(RedisScript.class), eq(List.of("rate:203.0.113.10")), eq("60000"))).thenReturn(1L);

        assertThat(rateLimiter.isAllowed("203.0.113.9")).isFalse();
        assertThat(rateLimiter.isAllowed("203.0.113.10")).isTrue();
    }

    @Test
    void allowsRequestsWhenRedisIsUnavailable() {
        when(redis.execute(any(RedisScript.class), any(List.class), any(Object[].class)))
                .thenThrow(new RedisConnectionFailureException("connection refused"));

        assertThat(rateLimiter.isAllowed("203.0.113.9")).isTrue();
    }

    private void counterReturns(Long count) {
        when(redis.execute(any(RedisScript.class), any(List.class), any(Object[].class))).thenReturn(count);
    }
}
