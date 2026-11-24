package ru.tms.identity.service;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.tms.common.error.ApiException;
import ru.tms.common.error.ErrorCode;
import ru.tms.common.security.Role;
import ru.tms.identity.domain.Company;
import ru.tms.identity.domain.CompanyType;
import ru.tms.identity.domain.User;
import ru.tms.identity.dto.IdentityDtos.*;
import ru.tms.identity.repository.CompanyRepository;
import ru.tms.identity.repository.UserRepository;
import ru.tms.identity.security.TokenService;

/** Регистрация и вход. Пароли хранятся только в виде хеша BCrypt. */
@Service
public class AuthService {
    private final UserRepository users;
    private final CompanyRepository companies;
    private final TokenService tokens;
    private final IdentityMapper mapper;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthService(UserRepository users, CompanyRepository companies, TokenService tokens, IdentityMapper mapper) {
        this.users = users;
        this.companies = companies;
        this.tokens = tokens;
        this.mapper = mapper;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (req.role() == Role.ADMIN) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Учётную запись администратора нельзя зарегистрировать самостоятельно");
        }
        if (users.existsByEmailIgnoreCase(req.email())) {
            throw new ApiException(ErrorCode.CONFLICT, "Пользователь с таким e-mail уже зарегистрирован");
        }
        Company company = null;
        if (req.role() == Role.SHIPPER || req.role() == Role.CARRIER) {
            if (req.company() == null) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Для грузовладельца и перевозчика укажите компанию");
            }
            CompanyType type = req.role() == Role.SHIPPER ? CompanyType.SHIPPER : CompanyType.CARRIER;
            company = companies.findByInn(req.company().inn())
                    .map(existing -> {
                        if (existing.getType() != type) {
                            throw new ApiException(ErrorCode.CONFLICT, "Компания с этим ИНН зарегистрирована с другой ролью");
                        }
                        return existing;
                    })
                    .orElseGet(() -> companies.save(new Company(req.company().name(), req.company().inn(), type,
                            req.company().address())));
        }
        User user = users.save(new User(company == null ? null : company.getId(), req.email().toLowerCase(),
                encoder.encode(req.password()), req.fullName(), req.phone(), req.role()));
        TokenService.IssuedToken token = tokens.issue(user);
        return new AuthResponse(token.token(), token.expiresAt(), mapper.user(user, company));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        User user = users.findByEmailIgnoreCase(req.email())
                .filter(u -> encoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED, "Неверный e-mail или пароль"));
        if (!user.isActive()) {
            throw new ApiException(ErrorCode.FORBIDDEN, "Учётная запись заблокирована администратором");
        }
        Company company = user.getCompanyId() == null ? null : companies.findById(user.getCompanyId()).orElse(null);
        TokenService.IssuedToken token = tokens.issue(user);
        return new AuthResponse(token.token(), token.expiresAt(), mapper.user(user, company));
    }

    /** Создание первой учётной записи администратора (если её ещё нет). */
    @Transactional
    public void ensureAdmin(String email, String password, String fullName) {
        if (!users.existsByEmailIgnoreCase(email)) {
            users.save(new User(null, email, encoder.encode(password), fullName, null, Role.ADMIN));
        }
    }
}
