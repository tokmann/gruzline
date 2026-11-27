package ru.tms.document.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;
import ru.tms.common.outbox.OutboxService;
import ru.tms.common.security.Role;
import ru.tms.common.security.UserContext;
import ru.tms.document.domain.*;
import ru.tms.document.dto.DocumentDtos.*;
import ru.tms.document.repository.DocumentFileRepository;
import ru.tms.document.repository.DocumentRepository;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class DocumentService {
    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);
    private static final Set<String> ALLOWED_TYPES = Set.of("application/pdf", "image/jpeg", "image/png");
    private static final long MAX_SIZE = 5L * 1024 * 1024;

    private final DocumentRepository documents;
    private final DocumentFileRepository files;
    private final OutboxService outbox;
    private final boolean failWaybillCreation;

    public DocumentService(DocumentRepository documents, DocumentFileRepository files, OutboxService outbox,
                           @Value("${tms.demo.fail-waybill-creation:false}") boolean failWaybillCreation) {
        this.documents = documents;
        this.files = files;
        this.outbox = outbox;
        this.failWaybillCreation = failWaybillCreation;
    }

    /** Шаг 3 саги назначения: черновик транспортной накладной. Идемпотентно по offerId. */
    @Transactional
    public Document createWaybill(CreateWaybillCommand c) {
        if (failWaybillCreation) {
            // режим демонстрации компенсаций саги (переменная окружения FAIL_WAYBILL_CREATION=true)
            log.warn("демонстрационный сбой: накладная для рейса {} не создана", c.tripId());
            throw new ApiException(ErrorCode.SERVICE_UNAVAILABLE, "Document Service: демонстрационный сбой создания накладной");
        }
        return documents.findByOfferIdAndType(c.offerId(), DocumentType.WAYBILL)
                .orElseGet(() -> documents.save(new Document(c.tripId(), c.offerId(), c.shipperCompanyId(),
                        c.carrierCompanyId(), DocumentType.WAYBILL, c.orderNumber().replace("ORD-", "ТН-"))));
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> list(UUID tripId, UserContext ctx) {
        List<Document> list = documents.findByTripIdOrderByCreatedAt(tripId);
        if (!list.isEmpty()) {
            checkAccess(list.getFirst(), ctx);
        }
        Map<UUID, DocumentFileRepository.FileMeta> meta = files.findByIdIn(
                        list.stream().map(Document::getFileId).filter(java.util.Objects::nonNull).toList())
                .stream().collect(Collectors.toMap(DocumentFileRepository.FileMeta::getId, Function.identity()));
        return list.stream().map(d -> toResponse(d, meta.get(d.getFileId()))).toList();
    }

    /** Загрузка скана: для накладной файл прикрепляется к черновику, остальные документы создаются заново. */
    @Transactional
    public DocumentResponse upload(UUID tripId, DocumentType type, MultipartFile file, UserContext ctx) {
        ctx.requireRole(Role.CARRIER, Role.DISPATCHER);
        Document waybill = documents.findFirstByTripIdAndType(tripId, DocumentType.WAYBILL)
                .orElseThrow(() -> ApiException.notFound("Рейс с транспортной накладной"));
        checkAccess(waybill, ctx);
        if (ctx.hasRole(Role.CARRIER)) {
            ctx.requireCompany(waybill.getCarrierCompanyId());
        }
        if (file == null || file.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Файл не передан");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Размер файла превышает 5 МБ");
        }
        if (!ALLOWED_TYPES.contains(file.getContentType())) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Допустимые форматы: PDF, JPEG, PNG");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Не удалось прочитать файл");
        }
        DocumentFile stored = files.save(new DocumentFile(file.getOriginalFilename(), file.getContentType(), bytes, sha256(bytes)));
        Document doc = type == DocumentType.WAYBILL ? waybill
                : documents.save(new Document(tripId, null, waybill.getShipperCompanyId(), waybill.getCarrierCompanyId(), type, null));
        doc.attachFile(stored.getId(), ctx.userId());
        outbox.publish(doc.getId(), "DocumentUploaded", event(doc));
        return toResponse(doc, new FileInfo(stored.getId(), stored.getFileName(), stored.getContentType(),
                stored.getSizeBytes(), stored.getUploadedAt()));
    }

    /** Подписание накладной диспетчером; событие DocumentSigned снимает ограничение на начало перевозки. */
    @Transactional
    public DocumentResponse sign(UUID documentId, UserContext ctx) {
        ctx.requireRole(Role.DISPATCHER);
        Document doc = find(documentId);
        doc.sign(ctx.userId(), ctx.userName());
        outbox.publish(doc.getId(), "DocumentSigned", event(doc));
        return toResponse(doc, doc.getFileId() == null ? null
                : files.findByIdIn(List.of(doc.getFileId())).stream().findFirst().orElse(null));
    }

    @Transactional(readOnly = true)
    public DocumentFile file(UUID documentId, UserContext ctx) {
        Document doc = find(documentId);
        checkAccess(doc, ctx);
        if (doc.getFileId() == null) {
            throw ApiException.notFound("Файл документа");
        }
        DocumentFile f = files.findById(doc.getFileId()).orElseThrow(() -> ApiException.notFound("Файл документа"));
        f.getContent();   // загрузка ленивого столбца bytea внутри транзакции
        return f;
    }

    private Document find(UUID id) {
        return documents.findById(id).orElseThrow(() -> ApiException.notFound("Документ"));
    }

    private void checkAccess(Document doc, UserContext ctx) {
        if (!ctx.hasRole(Role.DISPATCHER, Role.ADMIN) && !doc.isParticipant(ctx.companyId())) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Нет доступа к документам рейса");
        }
    }

    private static Map<String, Object> event(Document d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("documentId", d.getId());
        m.put("tripId", d.getTripId());
        m.put("type", d.getType());
        m.put("number", d.getNumber());
        m.put("shipperCompanyId", d.getShipperCompanyId());
        m.put("carrierCompanyId", d.getCarrierCompanyId());
        return m;
    }

    private DocumentResponse toResponse(Document d, DocumentFileRepository.FileMeta m) {
        return toResponse(d, m == null ? null : new FileInfo(m.getId(), m.getFileName(), m.getContentType(), m.getSizeBytes(), m.getUploadedAt()));
    }

    private DocumentResponse toResponse(Document d, FileInfo file) {
        return new DocumentResponse(d.getId(), d.getTripId(), d.getType(), d.getNumber(), d.getStatus(), file,
                d.getSignedByName(), d.getSignedAt(), d.getCreatedAt());
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
