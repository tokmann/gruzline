package ru.tms.document.web;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import ru.tms.document.domain.Document;
import ru.tms.document.dto.DocumentDtos.CreateWaybillCommand;
import ru.tms.document.dto.DocumentDtos.DocumentRef;
import ru.tms.document.service.DocumentService;

@Hidden
@RestController
public class InternalDocumentController {
    private final DocumentService documents;

    public InternalDocumentController(DocumentService documents) {
        this.documents = documents;
    }

    @PostMapping("/internal/documents/waybills")
    public ResponseEntity<DocumentRef> createWaybill(@Valid @RequestBody CreateWaybillCommand command) {
        Document d = documents.createWaybill(command);
        return ResponseEntity.status(HttpStatus.CREATED).body(new DocumentRef(d.getId(), d.getNumber(), d.getStatus()));
    }
}
