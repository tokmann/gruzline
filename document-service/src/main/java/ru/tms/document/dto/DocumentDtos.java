package ru.tms.document.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ru.tms.document.domain.DocumentStatus;
import ru.tms.document.domain.DocumentType;

import java.time.Instant;
import java.util.UUID;

public final class DocumentDtos {
    private DocumentDtos() {
    }

    public record FileInfo(UUID id, String fileName, String contentType, long sizeBytes, Instant uploadedAt) {
    }

    public record DocumentResponse(UUID id, UUID tripId, DocumentType type, String number, DocumentStatus status,
                                   FileInfo file, String signedByName, Instant signedAt, Instant createdAt) {
    }

    /** Команда шага 3 саги: черновик транспортной накладной. */
    public record CreateWaybillCommand(@NotNull UUID tripId, @NotNull UUID offerId, @NotBlank String orderNumber,
                                       @NotNull UUID shipperCompanyId, @NotNull UUID carrierCompanyId) {
    }

    public record DocumentRef(UUID id, String number, DocumentStatus status) {
    }
}
