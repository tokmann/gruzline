package ru.tms.identity.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.ParseException;
import java.util.UUID;

/**
 * Ключ подписи JWT (RSA 2048). В Kubernetes закрытый ключ передаётся через Secret
 * (переменная TMS_JWT_PRIVATE_JWK); при локальной разработке ключ создаётся при первом запуске
 * и сохраняется в файл, чтобы выданные токены переживали перезапуск сервиса.
 */
@Component
public class JwtKeyProvider {
    private static final Logger log = LoggerFactory.getLogger(JwtKeyProvider.class);
    private final RSAKey key;

    public JwtKeyProvider(@Value("${tms.jwt.private-jwk:}") String privateJwk,
                          @Value("${tms.jwt.key-file}") String keyFile) throws Exception {
        this.key = load(privateJwk, Path.of(keyFile));
    }

    private static RSAKey load(String privateJwk, Path file) throws IOException, ParseException, JOSEException {
        if (privateJwk != null && !privateJwk.isBlank()) {
            return RSAKey.parse(privateJwk);
        }
        if (Files.exists(file)) {
            return RSAKey.parse(Files.readString(file, StandardCharsets.UTF_8));
        }
        RSAKey generated = new RSAKeyGenerator(2048).keyID(UUID.randomUUID().toString()).generate();
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.writeString(file, generated.toJSONString(), StandardCharsets.UTF_8);
        log.info("создан новый ключ подписи JWT: {}", file.toAbsolutePath());
        return generated;
    }

    public RSAKey key() {
        return key;
    }
}
