package ru.tms.identity.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.tms.identity.security.TokenService;

import java.util.Map;

/** Открытый ключ проверки подписи JWT для API Gateway (RFC 7517). */
@RestController
public class JwksController {
    private final TokenService tokens;

    public JwksController(TokenService tokens) {
        this.tokens = tokens;
    }

    @GetMapping("/.well-known/jwks.json")
    public Map<String, Object> jwks() {
        return tokens.jwks();
    }
}
