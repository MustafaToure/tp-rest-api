package sn.isep.tprest.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Optional;

/** Emission et verification des JWT (HS256). La cle vient exclusivement de JWT_SECRET_BASE64. */
@Service
public class JwtService {

    private static final int MIN_KEY_BYTES = 32;

    private final SecretKey key;
    private final long ttlSeconds;
    private final JwtParser parser;

    public JwtService(@Value("${app.jwt.secret-base64}") String secretBase64,
                      @Value("${app.jwt.ttl-seconds}") long ttlSeconds) {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(secretBase64.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("JWT_SECRET_BASE64 n'est pas du Base64 valide");
        }
        if (bytes.length < MIN_KEY_BYTES) {
            throw new IllegalStateException("JWT_SECRET_BASE64 doit décoder au moins " + MIN_KEY_BYTES
                    + " octets (générez-la avec 'openssl rand -base64 32')");
        }
        if (ttlSeconds <= 0) {
            throw new IllegalStateException("JWT_TTL_SECONDS doit être strictement positif");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.ttlSeconds = ttlSeconds;
        this.parser = Jwts.parser().verifyWith(key).build();
    }

    public long getTtlSeconds() { return ttlSeconds; }

    public String generateToken(Long userId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttlSeconds)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /** Renvoie l'id utilisateur si le token est signe (HS256), non modifie et non expire. */
    public Optional<Long> parseUserId(String token) {
        try {
            Jws<Claims> jws = parser.parseSignedClaims(token);   // refuse les tokens non signes
            if (!"HS256".equals(jws.getHeader().getAlgorithm())) return Optional.empty();
            Claims claims = jws.getPayload();
            if (claims.getSubject() == null || claims.getExpiration() == null) return Optional.empty();
            return Optional.of(Long.parseLong(claims.getSubject()));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
