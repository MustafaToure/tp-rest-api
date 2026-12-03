package sn.isep.tprest.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = randomSecret(32);
    private final JwtService service = new JwtService(SECRET, 900);

    private static String randomSecret(int bytes) {
        byte[] b = new byte[bytes];
        new SecureRandom().nextBytes(b);
        return Base64.getEncoder().encodeToString(b);
    }

    private static SecretKey key() {
        return Keys.hmacShaKeyFor(Base64.getDecoder().decode(SECRET));
    }

    @Test
    void validTokenRoundTrip() {
        assertThat(service.parseUserId(service.generateToken(42L))).contains(42L);
    }

    @Test
    void refusesShortOrInvalidSecretAndBadTtl() {
        assertThatThrownBy(() -> new JwtService(randomSecret(16), 900)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtService("pas-du-base64!!", 900)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtService("", 900)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtService(SECRET, 0)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refusesExpiredTamperedUnsignedAndMalformedTokens() {
        Instant now = Instant.now();
        String expired = Jwts.builder().subject("1")
                .issuedAt(Date.from(now.minusSeconds(120))).expiration(Date.from(now.minusSeconds(60)))
                .signWith(key(), Jwts.SIG.HS256).compact();
        assertThat(service.parseUserId(expired)).isEmpty();

        String unsigned = Jwts.builder().subject("1").expiration(Date.from(now.plusSeconds(60))).compact();
        assertThat(service.parseUserId(unsigned)).isEmpty();

        String[] parts = service.generateToken(1L).split("\\.");
        String forged = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"2\",\"exp\":9999999999}".getBytes(StandardCharsets.UTF_8));
        assertThat(service.parseUserId(parts[0] + "." + forged + "." + parts[2])).isEmpty();

        String otherKey = Jwts.builder().subject("1").expiration(Date.from(now.plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(randomSecret(32))), Jwts.SIG.HS256).compact();
        assertThat(service.parseUserId(otherKey)).isEmpty();

        assertThat(service.parseUserId("n'importe quoi")).isEmpty();
        assertThat(service.parseUserId("")).isEmpty();
    }
}
