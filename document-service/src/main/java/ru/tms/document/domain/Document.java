package ru.tms.document.domain;

import jakarta.persistence.*;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;

import java.time.Instant;
import java.util.UUID;

/** Документ рейса. Реквизиты транспортной накладной — по Правилам перевозок грузов (ПП РФ № 2200). */
@Entity
@Table(name = "documents")
public class Document {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "trip_id", nullable = false)
    private UUID tripId;

    @Column(name = "offer_id")
    private UUID offerId;

    @Column(name = "shipper_company_id", nullable = false)
    private UUID shipperCompanyId;

    @Column(name = "carrier_company_id", nullable = false)
    private UUID carrierCompanyId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private DocumentType type;

    @Column(length = 30)
    private String number;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private DocumentStatus status = DocumentStatus.DRAFT;

    @Column(name = "file_id")
    private UUID fileId;

    @Column(name = "uploaded_by")
    private UUID uploadedBy;

    @Column(name = "signed_by")
    private UUID signedBy;

    @Column(name = "signed_by_name", length = 200)
    private String signedByName;

    @Column(name = "signed_at")
    private Instant signedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Document() {
    }

    public Document(UUID tripId, UUID offerId, UUID shipperCompanyId, UUID carrierCompanyId, DocumentType type, String number) {
        this.tripId = tripId;
        this.offerId = offerId;
        this.shipperCompanyId = shipperCompanyId;
        this.carrierCompanyId = carrierCompanyId;
        this.type = type;
        this.number = number;
    }

    public void attachFile(UUID fileId, UUID userId) {
        if (status == DocumentStatus.SIGNED) {
            throw new ApiException(ErrorCode.CONFLICT, "Документ уже подписан, заменить файл нельзя");
        }
        this.fileId = fileId;
        this.uploadedBy = userId;
        this.status = DocumentStatus.UPLOADED;
    }

    public void sign(UUID userId, String userName) {
        if (status != DocumentStatus.UPLOADED) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION, status == DocumentStatus.SIGNED
                    ? "Документ уже подписан" : "Сначала загрузите скан подписанного документа");
        }
        status = DocumentStatus.SIGNED;
        signedBy = userId;
        signedByName = userName;
        signedAt = Instant.now();
    }

    public boolean isParticipant(UUID companyId) {
        return companyId != null && (companyId.equals(shipperCompanyId) || companyId.equals(carrierCompanyId));
    }

    public UUID getId() { return id; }
    public UUID getTripId() { return tripId; }
    public UUID getOfferId() { return offerId; }
    public UUID getShipperCompanyId() { return shipperCompanyId; }
    public UUID getCarrierCompanyId() { return carrierCompanyId; }
    public DocumentType getType() { return type; }
    public String getNumber() { return number; }
    public DocumentStatus getStatus() { return status; }
    public UUID getFileId() { return fileId; }
    public UUID getUploadedBy() { return uploadedBy; }
    public String getSignedByName() { return signedByName; }
    public Instant getSignedAt() { return signedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
