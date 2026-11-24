package ru.tms.identity.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.tms.identity.domain.Company;

import java.util.Optional;
import java.util.UUID;

public interface CompanyRepository extends JpaRepository<Company, UUID> {
    Optional<Company> findByInn(String inn);
}
