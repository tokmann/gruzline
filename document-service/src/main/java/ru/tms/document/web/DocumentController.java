package ru.tms.document.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.tms.common.security.UserContext;
import ru.tms.document.domain.DocumentFile;
import ru.tms.document.domain.DocumentType;
import ru.tms.document.dto.DocumentDtos.DocumentResponse;
import ru.tms.document.service.DocumentService;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Tag(name = "Документы рейса")
@RestController
@RequestMapping("/api")
public class DocumentController {
    private final DocumentService documents;

    public DocumentController(DocumentService documents) {
        this.documents = documents;
    }

    @Operation(summary = "Документы рейса")
    @GetMapping("/trips/{tripId}/documents")
    public List<DocumentResponse> list(@PathVariable UUID tripId, UserContext ctx) {
        return documents.list(tripId, ctx);
    }

    @Operation(summary = "Загрузить скан документа (PDF, JPEG, PNG до 5 МБ)")
    @PostMapping(path = "/trips/{tripId}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentResponse> upload(@PathVariable UUID tripId,
                                                   @RequestParam(defaultValue = "WAYBILL") DocumentType type,
                                                   @RequestPart("file") MultipartFile file, UserContext ctx) {
        return ResponseEntity.status(HttpStatus.CREATED).body(documents.upload(tripId, type, file, ctx));
    }

    @Operation(summary = "Скачать файл документа")
    @GetMapping("/documents/{id}/file")
    public ResponseEntity<byte[]> file(@PathVariable UUID id, UserContext ctx) {
        DocumentFile f = documents.file(id, ctx);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(f.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(f.getFileName(), StandardCharsets.UTF_8).build().toString())
                .body(f.getContent());
    }

    @Operation(summary = "Подписать транспортную накладную (диспетчер)")
    @PostMapping("/documents/{id}/sign")
    public DocumentResponse sign(@PathVariable UUID id, UserContext ctx) {
        return documents.sign(id, ctx);
    }
}
