package ru.tms.trip;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/** Trip Service: рейсы, смена статусов по диаграмме состояний, контрольные точки маршрута. */
@OpenAPIDefinition(info = @Info(title = "Trip Service API", version = "1.0.0",
        description = "Рейсы, смена статусов, контрольные точки маршрута"))
@SpringBootApplication(scanBasePackages = "ru.tms")
@EntityScan("ru.tms")
@EnableJpaRepositories("ru.tms")
public class TripApplication {
    public static void main(String[] args) {
        SpringApplication.run(TripApplication.class, args);
    }
}
