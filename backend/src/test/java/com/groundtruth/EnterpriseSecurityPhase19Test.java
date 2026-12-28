package com.groundtruth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.groundtruth.config.AppProperties;
import com.groundtruth.dto.AuthDtos;
import com.groundtruth.repository.UserRepository;
import com.groundtruth.security.JwtService;
import com.groundtruth.security.RateLimitingFilter;
import com.groundtruth.service.AuthService;
import com.groundtruth.service.MonitoringService;
import com.groundtruth.service.StorageService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EnterpriseSecurityPhase19Test {

    @Test
    @SuppressWarnings("unchecked")
    void enforcesBruteForceLockoutAndSanitizedAuthFailureTelemetry() {
        AppProperties props = new AppProperties();
        MonitoringService monitoring = new MonitoringService(props, new MockEnvironment());
        AuthenticationManager authMgr = mock(AuthenticationManager.class);
        when(authMgr.authenticate(any())).thenThrow(new BadCredentialsException("Bad credentials"));

        AuthService authService = new AuthService(
                mock(UserRepository.class),
                new BCryptPasswordEncoder(12),
                authMgr,
                new JwtService(props),
                props
        );
        ReflectionTestUtils.setField(authService, "monitoringService", monitoring);

        AuthDtos.LoginRequest badReq = new AuthDtos.LoginRequest("target@citizen.in", "WrongPass99");
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> authService.login(badReq))
                    .isInstanceOf(BadCredentialsException.class);
        }

        // 6th attempt triggers account lockout & suspicious request monitoring without exposing password
        assertThatThrownBy(() -> authService.login(badReq))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("Too many failed login attempts");

        Map<String, Object> snap = monitoring.getSnapshot();
        Map<String, Object> metrics = (Map<String, Object>) snap.get("metrics");
        assertThat(metrics.get("authFailureCount")).isEqualTo(5L);
        assertThat(metrics.get("suspiciousRequestCount")).isEqualTo(1L);
        String serializedEvents = snap.get("recentEvents").toString();
        assertThat(serializedEvents).doesNotContain("WrongPass99").doesNotContain("target@citizen.in");
    }

    @Test
    void enforcesPasswordStrengthPolicyOnRegistrationDto() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

        AuthDtos.RegisterRequest weakReq = new AuthDtos.RegisterRequest(
                "Citizen Name", "citizen@hyd.in", null, "hyd-in", "en", true, "12345678");
        Set<ConstraintViolation<AuthDtos.RegisterRequest>> weakViolations = validator.validate(weakReq);
        assertThat(weakViolations).isNotEmpty();

        AuthDtos.RegisterRequest strongReq = new AuthDtos.RegisterRequest(
                "Citizen Name", "citizen@hyd.in", null, "hyd-in", "en", true, "CivicPass1");
        Set<ConstraintViolation<AuthDtos.RegisterRequest>> strongViolations = validator.validate(strongReq);
        assertThat(strongViolations).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void recordsUploadRejectionsBlocksPathTraversalAndEnforcesRateLimits() throws Exception {
        AppProperties props = new AppProperties();
        props.getRateLimit().setAuthMaxPerMinute(2);
        MonitoringService monitoring = new MonitoringService(props, new MockEnvironment());
        StorageService storage = new StorageService(props, new ObjectMapper());
        ReflectionTestUtils.setField(storage, "monitoringService", monitoring);

        MockMultipartFile scriptUpload = new MockMultipartFile("photo", "evil.txt", "text/plain", "not-an-image".getBytes());
        assertThatThrownBy(() -> storage.storeEvidencePhoto(scriptUpload))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("JPEG, PNG, and WebP");

        assertThat(storage.loadOriginalBytes("../../etc/passwd")).isNull();

        RateLimitingFilter filter = new RateLimitingFilter(props);
        ReflectionTestUtils.setField(filter, "monitoringService", monitoring);

        for (int i = 0; i < 3; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/auth/login");
            req.setRemoteAddr("10.10.0.55");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            if (i < 2) {
                assertThat(res.getStatus()).isEqualTo(200);
            } else {
                assertThat(res.getStatus()).isEqualTo(429);
            }
        }

        Map<String, Object> metrics = (Map<String, Object>) monitoring.getSnapshot().get("metrics");
        assertThat(metrics.get("uploadRejectionCount")).isEqualTo(1L);
        assertThat(metrics.get("rateLimitHitCount")).isEqualTo(1L);
    }
}
