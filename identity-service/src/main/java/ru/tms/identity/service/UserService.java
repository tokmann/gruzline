package ru.tms.identity.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;
import ru.tms.common.security.Role;
import ru.tms.common.security.UserContext;
import ru.tms.identity.domain.Company;
import ru.tms.identity.domain.User;
import ru.tms.identity.dto.IdentityDtos.*;
import ru.tms.identity.repository.CompanyRepository;
import ru.tms.identity.repository.UserRepository;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class UserService {
    private final UserRepository users;
    private final CompanyRepository companies;
    private final IdentityMapper mapper;

    public UserService(UserRepository users, CompanyRepository companies, IdentityMapper mapper) {
        this.users = users;
        this.companies = companies;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public UserResponse me(UserContext ctx) {
        User user = users.findById(ctx.userId()).orElseThrow(() -> ApiException.notFound("Пользователь"));
        Company company = user.getCompanyId() == null ? null : companies.findById(user.getCompanyId()).orElse(null);
        return mapper.user(user, company);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listAll() {
        Map<UUID, Company> byId = companies.findAll().stream().collect(Collectors.toMap(Company::getId, Function.identity()));
        return users.findAllByOrderByCreatedAtDesc().stream()
                .map(u -> mapper.user(u, u.getCompanyId() == null ? null : byId.get(u.getCompanyId())))
                .toList();
    }

    @Transactional
    public UserResponse setActive(UUID id, boolean active, UserContext ctx) {
        if (id.equals(ctx.userId())) {
            throw new ApiException(ErrorCode.CONFLICT, "Нельзя заблокировать собственную учётную запись");
        }
        User user = users.findById(id).orElseThrow(() -> ApiException.notFound("Пользователь"));
        user.setActive(active);
        Company company = user.getCompanyId() == null ? null : companies.findById(user.getCompanyId()).orElse(null);
        return mapper.user(user, company);
    }

    @Transactional(readOnly = true)
    public List<InternalUser> find(UUID companyId, Role role) {
        List<User> result = companyId != null ? users.findByCompanyIdAndActiveTrue(companyId)
                : role != null ? users.findByRoleAndActiveTrue(role) : List.of();
        return result.stream().filter(u -> role == null || u.getRole() == role).map(mapper::internalUser).toList();
    }

    @Transactional(readOnly = true)
    public CompanyResponse company(UUID id) {
        return mapper.company(companies.findById(id).orElseThrow(() -> ApiException.notFound("Компания")));
    }
}
