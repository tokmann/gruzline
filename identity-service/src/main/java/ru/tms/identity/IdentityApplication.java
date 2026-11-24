package ru.tms.identity;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/** Identity Service: регистрация, аутентификация, выпуск JWT, компании и автопарк. */
@OpenAPIDefinition(info = @Info(title = "Identity Service API", version = "1.0.0",
        description = "Пользователи, компании, автопарк, выпуск JWT"))
@SpringBootApplication(scanBasePackages = "ru.tms")
@EntityScan("ru.tms")
@EnableJpaRepositories("ru.tms")
public class IdentityApplication {
    public static void main(String[] args) {
        SpringApplication.run(IdentityApplication.class, args);
    }
}
