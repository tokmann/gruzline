package ru.tms.identity.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "companies")
public class Company {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, length = 12, unique = true)
    private String inn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private CompanyType type;

    private String address;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Company() {
    }

    public Company(String name, String inn, CompanyType type, String address) {
        this.name = name;
        this.inn = inn;
        this.type = type;
        this.address = address;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getInn() { return inn; }
    public CompanyType getType() { return type; }
    public String getAddress() { return address; }
    public Instant getCreatedAt() { return createdAt; }
}
