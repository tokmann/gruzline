package ru.tms.document;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/** Document Service: транспортные накладные, сканы и фотографии документов рейса. */
@OpenAPIDefinition(info = @Info(title = "Document Service API", version = "1.0.0",
        description = "Транспортные накладные и файлы документов рейса"))
@SpringBootApplication(scanBasePackages = "ru.tms")
@EntityScan("ru.tms")
@EnableJpaRepositories("ru.tms")
public class DocumentApplication {
    public static void main(String[] args) {
        SpringApplication.run(DocumentApplication.class, args);
    }
}
