package ru.tms.identity.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import ru.tms.identity.domain.User;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

/** Выпуск JWT (RS256). Шлюз проверяет подпись по открытому ключу из набора JWKS. */
@Service
public class TokenService {
    public static final String ISSUER = "tms-identity";
    public static final String AUDIENCE = "tms";

    private final JwtKeyProvider keys;
    private final Duration ttl;

    public TokenService(JwtKeyProvider keys, @Value("${tms.jwt.ttl:8h}") Duration ttl) {
        this.keys = keys;
        this.ttl = ttl;
    }

    public record IssuedToken(String token, Instant expiresAt) {
    }

    public IssuedToken issue(User user) {
        Instant now = Instant.now();
        Instant exp = now.plus(ttl);
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(ISSUER)
                .audience(AUDIENCE)
                .subject(user.getId().toString())
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(exp))
                .claim("role", user.getRole().name())
                .claim("companyId", user.getCompanyId() == null ? null : user.getCompanyId().toString())
                .claim("name", user.getFullName())
                .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(keys.key().getKeyID()).build(), claims);
            jwt.sign(new RSASSASigner(keys.key()));
            return new IssuedToken(jwt.serialize(), exp);
        } catch (JOSEException e) {
            throw new IllegalStateException("не удалось подписать JWT", e);
        }
    }

    /** Открытая часть ключа в формате JWK Set. */
    public Map<String, Object> jwks() {
        return new JWKSet(keys.key().toPublicJWK()).toJSONObject();
    }
}
