package ru.tms.identity.security;

import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import ru.tms.common.security.Role;
import ru.tms.identity.domain.User;

import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Выпуск JWT")
class TokenServiceTest {

    @Test
    @DisplayName("токен подписан RS256 и проверяется открытым ключом из JWKS; закрытая часть ключа не публикуется")
    void signedAndVerifiable(@TempDir Path dir) throws Exception {
        TokenService tokens = new TokenService(new JwtKeyProvider("", dir.resolve("key.json").toString()), Duration.ofHours(8));
        User user = new User(UUID.randomUUID(), "carrier@demo.ru", "hash", "Иванов", null, Role.CARRIER);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());

        SignedJWT jwt = SignedJWT.parse(tokens.issue(user).token());
        RSAKey publicKey = (RSAKey) JWKSet.parse(tokens.jwks()).getKeys().getFirst();

        assertThat(publicKey.isPrivate()).isFalse();
        assertThat(jwt.verify(new RSASSAVerifier(publicKey))).isTrue();
        assertThat(jwt.getJWTClaimsSet().getSubject()).isEqualTo(user.getId().toString());
        assertThat(jwt.getJWTClaimsSet().getStringClaim("role")).isEqualTo("CARRIER");
        assertThat(jwt.getJWTClaimsSet().getIssuer()).isEqualTo(TokenService.ISSUER);
        assertThat(jwt.getJWTClaimsSet().getAudience()).containsExactly(TokenService.AUDIENCE);
    }

    @Test
    @DisplayName("ключ сохраняется в файл и переживает перезапуск сервиса")
    void keyPersisted(@TempDir Path dir) throws Exception {
        String file = dir.resolve("key.json").toString();
        String kid1 = new JwtKeyProvider("", file).key().getKeyID();
        String kid2 = new JwtKeyProvider("", file).key().getKeyID();
        assertThat(kid1).isEqualTo(kid2);
    }
}
