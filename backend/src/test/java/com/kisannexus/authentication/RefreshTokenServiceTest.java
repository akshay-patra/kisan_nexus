package com.kisannexus.authentication;

import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.security.RefreshCookieService;
import com.kisannexus.security.RefreshProperties;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import org.junit.jupiter.api.Test;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.ResponseCookie;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Instant;
import java.util.Base64;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class RefreshTokenServiceTest {

    private RefreshProperties defaultProps() {
        RefreshProperties props = new RefreshProperties();
        props.setRollingExpirationMs(1_209_600_000L);
        props.setAbsoluteExpirationMs(2_592_000_000L);
        props.setCookieName("KISAN_REFRESH_TOKEN");
        props.setCookiePath("/api/auth");
        props.setCookieSecure(true);
        props.setCookieSameSite("Lax");
        return props;
    }

    private PlatformTransactionManager stubTxManager() {
        PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
        when(txManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        return txManager;
    }

    @Test
    void opaqueTokenHasAtLeast256BitsEntropyIsUrlSafeAndNeverRepeats() {
        RefreshTokenService service = new RefreshTokenService(
                mock(RefreshTokenRepository.class),
                mock(AuditLogRepository.class),
                mock(UserRepository.class),
                defaultProps(),
                stubTxManager()
        );

        Set<String> generated = new HashSet<>();
        for (int i = 0; i < 50; i++) {
            String raw = service.generateOpaqueToken();
            assertFalse(raw.contains("="), "Base64URL token must have no padding");
            assertTrue(service.isWellFormedOpaqueToken(raw));
            byte[] decoded = Base64.getUrlDecoder().decode(raw);
            assertTrue(decoded.length >= 32, "Expected >= 256 bits of entropy");
            assertTrue(generated.add(raw));
        }

        String hashA = service.sha256Hex("sample-token-value");
        assertEquals(64, hashA.length());
        assertNotEquals("sample-token-value", hashA);
    }

    @Test
    void rotationFailureWhenSavingReplacementPropagatesExceptionBeforeLinking() {
        RefreshTokenRepository repo = mock(RefreshTokenRepository.class);
        AuditLogRepository auditRepo = mock(AuditLogRepository.class);
        UserRepository userRepo = mock(UserRepository.class);
        RefreshTokenService service = new RefreshTokenService(repo, auditRepo, userRepo, defaultProps(), stubTxManager());

        User user = new User();
        org.springframework.test.util.ReflectionTestUtils.setField(user, "id", 10L);
        user.setIdentityStatus(IdentityStatus.ACTIVE);

        RoleAccount roleAccount = new RoleAccount();
        org.springframework.test.util.ReflectionTestUtils.setField(roleAccount, "id", 20L);
        roleAccount.setUser(user);
        roleAccount.setRole(UserRole.FARMER);
        roleAccount.setRoleStatus(RoleStatus.ACTIVE);

        String raw = service.generateOpaqueToken();
        RefreshToken existing = new RefreshToken();
        org.springframework.test.util.ReflectionTestUtils.setField(existing, "id", 100L);
        existing.setUser(user);
        existing.setRoleAccount(roleAccount);
        existing.setTokenFamilyId(UUID.randomUUID());
        existing.setTokenHash(service.sha256Hex(raw));
        existing.setExpiresAt(Instant.now().plusSeconds(3600));
        existing.setAbsoluteExpiresAt(Instant.now().plusSeconds(7200));

        when(repo.findWithUserAndRoleByTokenHash(existing.getTokenHash())).thenReturn(Optional.of(existing));
        when(repo.consumeIfActive(eq(100L), any(), eq(RefreshTokenService.REASON_ROTATED))).thenReturn(1);
        when(repo.saveAndFlush(any(RefreshToken.class)))
                .thenThrow(new DataAccessResourceFailureException("Simulated DB write failure"));

        assertThrows(DataAccessResourceFailureException.class, () -> service.rotateToken(raw));
        verify(repo, never()).linkReplacement(any(), any());
    }

    @Test
    void cookieServiceProducesStrictProductionAttributesAndClearsIdentically() {
        RefreshProperties props = defaultProps();
        RefreshCookieService cookieService = new RefreshCookieService(props);

        ResponseCookie issued = cookieService.createRefreshCookie("opaque-token-123", 1209600L);
        assertEquals("KISAN_REFRESH_TOKEN", issued.getName());
        assertEquals("/api/auth", issued.getPath());
        assertNull(issued.getDomain());
        assertTrue(issued.isHttpOnly());
        assertTrue(issued.isSecure());
        assertEquals("Lax", issued.getSameSite());
        assertEquals(1209600L, issued.getMaxAge().getSeconds());

        ResponseCookie cleared = cookieService.clearRefreshCookie();
        assertEquals("KISAN_REFRESH_TOKEN", cleared.getName());
        assertEquals("", cleared.getValue());
        assertEquals("/api/auth", cleared.getPath());
        assertNull(cleared.getDomain());
        assertTrue(cleared.isHttpOnly());
        assertTrue(cleared.isSecure());
        assertEquals("Lax", cleared.getSameSite());
        assertEquals(0L, cleared.getMaxAge().getSeconds());

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new jakarta.servlet.http.Cookie("KISAN_REFRESH_TOKEN", "  abc123token  "));
        assertEquals(Optional.of("abc123token"), cookieService.extractRefreshToken(request));
    }
}
