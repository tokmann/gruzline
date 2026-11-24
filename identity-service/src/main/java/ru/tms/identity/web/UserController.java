package ru.tms.identity.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import ru.tms.common.security.Role;
import ru.tms.common.security.UserContext;
import ru.tms.identity.dto.IdentityDtos.*;
import ru.tms.identity.service.UserService;

import java.util.List;
import java.util.UUID;

@Tag(name = "Пользователи")
@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @Operation(summary = "Профиль текущего пользователя")
    @GetMapping("/me")
    public UserResponse me(UserContext ctx) {
        return users.me(ctx);
    }

    @Operation(summary = "Все учётные записи (администратор)")
    @GetMapping
    public List<UserResponse> list(UserContext ctx) {
        ctx.requireRole(Role.ADMIN);
        return users.listAll();
    }

    @Operation(summary = "Блокировка или разблокировка учётной записи (администратор)")
    @PatchMapping("/{id}")
    public UserResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateUserRequest req, UserContext ctx) {
        ctx.requireRole(Role.ADMIN);
        return users.setActive(id, req.active(), ctx);
    }
}
