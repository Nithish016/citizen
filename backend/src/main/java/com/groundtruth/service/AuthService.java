package com.groundtruth.service;

import com.groundtruth.config.AppProperties;
import com.groundtruth.dto.AuthDtos;
import com.groundtruth.model.Role;
import com.groundtruth.model.User;
import com.groundtruth.repository.UserRepository;
import com.groundtruth.security.JwtService;
import com.groundtruth.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCKOUT_WINDOW_MS = 5 * 60 * 1000L;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AppProperties appProperties;
    private final Map<String, FailedLoginTracker> loginTrackers = new ConcurrentHashMap<>();

    @Autowired(required = false)
    private MonitoringService monitoringService;

    @Autowired(required = false)
    private Environment environment;

    private void assertDatabaseConfigured() {
        if (environment != null) {
            String appEnv = environment.getProperty("app.env", "dev");
            if (("prod".equalsIgnoreCase(appEnv) || "staging".equalsIgnoreCase(appEnv))
                    && environment.getProperty("app.db-url-provided", "").isBlank()) {
                throw new DataAccessResourceFailureException("Supabase PostgreSQL database is not configured.");
            }
        }
    }

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtService jwtService,
                       AppProperties appProperties) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.appProperties = appProperties;
    }

    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        assertDatabaseConfigured();
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPhone(request.phone() != null ? request.phone().trim() : null);
        user.setCityId(request.cityId() != null && !request.cityId().isBlank()
                ? request.cityId().trim()
                : appProperties.getCity().getDefaultId());
        user.setPreferredLanguage(normalizeLanguage(request.preferredLanguage()));
        if (Boolean.TRUE.equals(request.privacyConsent())) {
            user.setPrivacyConsentAt(Instant.now());
        }
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.CITIZEN);
        user.setActive(true);

        User saved = userRepository.save(user);
        UserPrincipal principal = new UserPrincipal(saved);
        String token = jwtService.generateToken(principal);
        return new AuthDtos.AuthResponse(token, toProfile(saved));
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        assertDatabaseConfigured();
        String normalizedEmail = request.email().trim().toLowerCase();
        if (isAccountTemporarilyLocked(normalizedEmail)) {
            if (monitoringService != null) {
                monitoringService.recordSuspiciousRequest("AUTH_BRUTE_FORCE_LOCKOUT");
            }
            throw new BadCredentialsException("Too many failed login attempts. Please retry after 5 minutes.");
        }
        try {
            var auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
            );
            loginTrackers.remove(normalizedEmail);
            UserPrincipal principal = (UserPrincipal) auth.getPrincipal();
            User user = userRepository.findByEmail(normalizedEmail)
                    .orElseThrow(() -> new IllegalArgumentException("Account not found."));
            String token = jwtService.generateToken(principal);
            return new AuthDtos.AuthResponse(token, toProfile(user));
        } catch (InternalAuthenticationServiceException ex) {
            if (monitoringService != null) {
                monitoringService.recordApiError(503, "/api/v1/auth/login");
            }
            throw ex;
        } catch (AuthenticationException ex) {
            recordFailedLogin(normalizedEmail);
            if (monitoringService != null) {
                monitoringService.recordAuthFailure();
            }
            throw ex;
        }
    }

    private boolean isAccountTemporarilyLocked(String email) {
        FailedLoginTracker tracker = loginTrackers.get(email);
        if (tracker == null) return false;
        long now = System.currentTimeMillis();
        if (tracker.lockedUntilMs > now) {
            return true;
        }
        if (tracker.lockedUntilMs > 0) {
            loginTrackers.remove(email);
        }
        return false;
    }

    private void recordFailedLogin(String email) {
        if (loginTrackers.size() > 4096) {
            loginTrackers.clear();
        }
        long now = System.currentTimeMillis();
        loginTrackers.compute(email, (k, existing) -> {
            if (existing == null || now - existing.lastAttemptMs > LOCKOUT_WINDOW_MS) {
                return new FailedLoginTracker(1, now, 0L);
            }
            int nextCount = existing.attempts + 1;
            long lockedUntil = nextCount >= MAX_FAILED_ATTEMPTS ? now + LOCKOUT_WINDOW_MS : 0L;
            return new FailedLoginTracker(nextCount, now, lockedUntil);
        });
    }

    private record FailedLoginTracker(int attempts, long lastAttemptMs, long lockedUntilMs) {}

    private String normalizeLanguage(String lang) {
        if (lang == null) return "en";
        return switch (lang.trim().toLowerCase()) {
            case "te", "hi", "ta", "kn", "mr", "bn", "ml" -> lang.trim().toLowerCase();
            default -> "en";
        };
    }

    public AuthDtos.UserProfileDto toProfile(User user) {
        return new AuthDtos.UserProfileDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole(),
                user.getCityId(),
                user.getPreferredLanguage()
        );
    }

    public AuthDtos.UserProfileDto toProfile(UserPrincipal principal) {
        return new AuthDtos.UserProfileDto(
                principal.getId(),
                principal.getFullName(),
                principal.getEmail(),
                null,
                principal.getRole(),
                principal.getCityId(),
                "en"
        );
    }
}
