package pl.pizzaflow.client.auth;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import pl.pizzaflow.client.user.Account;
import pl.pizzaflow.client.user.AccountRepository;
import pl.pizzaflow.client.user.User;
import pl.pizzaflow.client.user.UserRepository;
import pl.pizzaflow.client.user.UserRole;

@Service
public class AuthenticationService {

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Duration tokenLifetime;

    public AuthenticationService(
            AccountRepository accountRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder,
            @Value("${app.security.jwt.expiration}") Duration tokenLifetime) {
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.tokenLifetime = tokenLifetime;
    }

    @Transactional
    public AuthResponse register(RegistrationRequest request) {
        String login = normalize(request.login());
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hasło może mieć maksymalnie 72 bajty UTF-8");
        }
        if (accountRepository.existsByLoginIgnoreCase(login) || userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Login lub adres e-mail jest już zajęty");
        }

        User user = new User(request.fullName().trim(), email, normalizeOptional(request.phone()));
        Account account = new Account(login, passwordEncoder.encode(request.password()), UserRole.CUSTOMER, true, user);
        userRepository.save(user);
        return createToken(account);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        Account account = accountRepository.findByLoginIgnoreCase(normalize(request.login()))
                .filter(Account::isEnabled)
                .filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Nieprawidłowy login lub hasło"));
        return createToken(account);
    }

    private AuthResponse createToken(Account account) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(tokenLifetime);
        User user = account.getUser();
        String role = account.getRole().name();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("pizzaflow")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(user.getId().toString())
                .claim("userId", user.getId())
                .claim("role", role)
                .claim("email", user.getEmail())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).type("JWT").build(),
                claims)).getTokenValue();

        return new AuthResponse(token, "Bearer", expiresAt, user.getId(), role, user.getFullName(), user.getEmail());
    }

    private static String normalize(String value) {
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
