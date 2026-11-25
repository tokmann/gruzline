package ru.tms.order;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/** Order Service: заявки, отклики перевозчиков, оркестратор саги назначения перевозчика. */
@OpenAPIDefinition(info = @Info(title = "Order Service API", version = "1.0.0",
        description = "Заявки, отклики перевозчиков, биржа заявок, сага назначения перевозчика"))
@SpringBootApplication(scanBasePackages = "ru.tms")
@EntityScan("ru.tms")
@EnableJpaRepositories("ru.tms")
@EnableFeignClients
@EnableCaching
public class OrderApplication {
    public static void main(String[] args) {
        SpringApplication.run(OrderApplication.class, args);
    }
}
