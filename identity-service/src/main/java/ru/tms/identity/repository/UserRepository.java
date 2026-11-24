package ru.tms.identity.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.tms.common.security.Role;
import ru.tms.identity.domain.User;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<User> findAllByOrderByCreatedAtDesc();

    List<User> findByCompanyIdAndActiveTrue(UUID companyId);

    List<User> findByRoleAndActiveTrue(Role role);
}
