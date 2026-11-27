package ru.tms.notification;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/** Notification Service: уведомления в приложении и по e-mail на основе доменных событий. */
@OpenAPIDefinition(info = @Info(title = "Notification Service API", version = "1.0.0",
        description = "Уведомления пользователей"))
@SpringBootApplication(scanBasePackages = "ru.tms")
@EntityScan("ru.tms")
@EnableJpaRepositories("ru.tms")
public class NotificationApplication {
    public static void main(String[] args) {
        SpringApplication.run(NotificationApplication.class, args);
    }
}
