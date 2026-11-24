package ru.tms.identity.security;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

/** Отзыв токена при выходе: идентификатор jti хранится в Redis до истечения срока действия токена. */
@Service
public class TokenRevocationService {
    public static final String PREFIX = "auth:revoked:";
    private final StringRedisTemplate redis;

    public TokenRevocationService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void revoke(String tokenId, long expiresAtEpochSeconds) {
        if (tokenId == null) {
            return;
        }
        Duration ttl = Duration.between(Instant.now(), Instant.ofEpochSecond(expiresAtEpochSeconds));
        if (ttl.isNegative() || ttl.isZero()) {
            return;
        }
        redis.opsForValue().set(PREFIX + tokenId, "1", ttl);
    }
}
