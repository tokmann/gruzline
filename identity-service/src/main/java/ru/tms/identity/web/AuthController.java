package ru.tms.identity.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.tms.common.security.UserContext;
import ru.tms.identity.dto.IdentityDtos.*;
import ru.tms.identity.security.TokenRevocationService;
import ru.tms.identity.service.AuthService;

@Tag(name = "Аутентификация")
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    private final TokenRevocationService revocation;

    public AuthController(AuthService auth, TokenRevocationService revocation) {
        this.auth = auth;
        this.revocation = revocation;
    }

    @Operation(summary = "Регистрация пользователя и его компании")
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(auth.register(req));
    }

    @Operation(summary = "Вход: проверка пароля и выдача JWT")
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }

    @Operation(summary = "Выход: отзыв текущего токена")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(UserContext ctx) {
        revocation.revoke(ctx.tokenId(), ctx.tokenExpiresAt());
        return ResponseEntity.noContent().build();
    }
}
