package cl.teqruta.backend.config;

import java.time.Instant;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import static org.junit.jupiter.api.Assertions.*;

class JwtTest {
    private final JwtConfig config = new JwtConfig();

    @Test
    void verificaFirmaEmisorYExpiracion() {
        byte[] bytes = new byte[32];
        var key = config.jwtKey(Base64.getEncoder().encodeToString(bytes));
        var encoder = config.jwtEncoder(key);
        var decoder = config.jwtDecoder(key);
        Instant ahora = Instant.now();
        assertEquals("1", decoder.decode(token(encoder, "teqruta-backend", ahora.plusSeconds(60))).getSubject());
        assertThrows(JwtException.class,
                () -> decoder.decode(token(encoder, "teqruta-backend", ahora.minusSeconds(1))));
        assertThrows(JwtException.class,
                () -> decoder.decode(token(encoder, "otro", ahora.plusSeconds(60))));
        bytes[0] = 1;
        var otraKey = config.jwtKey(Base64.getEncoder().encodeToString(bytes));
        assertThrows(JwtException.class,
                () -> config.jwtDecoder(otraKey).decode(token(encoder, "teqruta-backend", ahora.plusSeconds(60))));
    }

    private String token(JwtEncoder encoder, String issuer, Instant expiracion) {
        var claims = JwtClaimsSet.builder().issuer(issuer).subject("1").claim("rol", "TECNICO")
                .expiresAt(expiracion).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
