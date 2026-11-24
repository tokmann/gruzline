package ru.tms.identity.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Первичный администратор системы — регистрация роли ADMIN через API запрещена. */
@Component
public class AdminInitializer implements ApplicationRunner {
    private final AuthService auth;
    private final String email;
    private final String password;

    public AdminInitializer(AuthService auth,
                            @Value("${tms.admin.email:admin@demo.ru}") String email,
                            @Value("${tms.admin.password:Demo1234!}") String password) {
        this.auth = auth;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        auth.ensureAdmin(email, password, "Козлов Дмитрий Андреевич");
    }
}
