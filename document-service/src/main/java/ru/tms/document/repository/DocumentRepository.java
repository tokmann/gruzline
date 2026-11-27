package ru.tms.document.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.tms.document.domain.Document;
import ru.tms.document.domain.DocumentType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentRepository extends JpaRepository<Document, UUID> {
    List<Document> findByTripIdOrderByCreatedAt(UUID tripId);

    Optional<Document> findByOfferIdAndType(UUID offerId, DocumentType type);

    Optional<Document> findFirstByTripIdAndType(UUID tripId, DocumentType type);
}
