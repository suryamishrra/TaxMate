package taxmate_backend.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class JwtServiceTests {

    private static final String SECURE_TEST_SECRET = "test-suite-signing-key-with-at-least-thirty-two-characters";

    @Test
    void rejectsMissingSecretOutsideDevProfile() {
        assertThrows(IllegalStateException.class,
                () -> new JwtService("", 60_000, new MockEnvironment()));
    }

    @Test
    void rejectsDevelopmentSecretOutsideDevProfile() {
        assertThrows(IllegalStateException.class,
                () -> new JwtService("taxmate-dev-only-local-signing-key-not-for-production", 60_000,
                        new MockEnvironment()));
    }

    @Test
    void allowsDevelopmentSecretOnlyInDevProfile() {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("dev");

        assertDoesNotThrow(() -> new JwtService(
                "taxmate-dev-only-local-signing-key-not-for-production", 60_000, environment));
    }

    @Test
    void acceptsConfiguredSecretAndCreatesVerifiableToken() {
        JwtService service = new JwtService(SECURE_TEST_SECRET, 60_000, new MockEnvironment());

        String token = service.create("user@example.com");

        org.junit.jupiter.api.Assertions.assertEquals("user@example.com", service.subject(token));
    }
}
