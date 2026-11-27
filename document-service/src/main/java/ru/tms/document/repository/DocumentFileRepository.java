package ru.tms.document.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.tms.document.domain.DocumentFile;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface DocumentFileRepository extends JpaRepository<DocumentFile, UUID> {

    /** Проекция: метаданные файла без загрузки содержимого (столбца bytea). */
    interface FileMeta {
        UUID getId();

        String getFileName();

        String getContentType();

        long getSizeBytes();

        Instant getUploadedAt();
    }

    List<FileMeta> findByIdIn(Collection<UUID> ids);
}
