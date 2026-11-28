package taxmate_backend.config;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

    private static final int MIN_SECRET_LENGTH = 32;
    private static final String DEVELOPMENT_SECRET_PREFIX = "taxmate-dev-only-";

    private final SecretKey key;
    private final long expiration;

    public JwtService(
            @Value("${taxmate.jwt.secret:}") String secret,
            @Value("${taxmate.jwt.expiration-ms}") long expiration,
            Environment environment
    ) {
        validateSecret(secret, environment);
        if (expiration <= 0) {
            throw new IllegalStateException("JWT expiration must be positive");
        }
        key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiration = expiration;
    }

    private void validateSecret(String secret, Environment environment) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be configured outside the dev profile");
        }
        if (secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalStateException("JWT secret must be at least " + MIN_SECRET_LENGTH + " characters");
        }
        if (secret.startsWith(DEVELOPMENT_SECRET_PREFIX)
                && !environment.matchesProfiles("dev")) {
            throw new IllegalStateException("The development JWT secret is only allowed with the dev profile");
        }
    }

    public String create(String email) {
        return Jwts.builder()
                .subject(email)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(key)
                .compact();
    }

    public String subject(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload().getSubject();
    }
}
