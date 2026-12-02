package cl.teqruta.backend.security;

import java.time.Instant;

import cl.teqruta.backend.dto.LoginRespuesta;
import cl.teqruta.backend.entity.Usuario;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;

@Component
@Profile("!crear-usuario")
public class TokensJwt {
    public static final String EMISOR = "teqruta-backend";
    private static final long DURACION_SEGUNDOS = 900;

    private final JwtEncoder encoder;

    public TokensJwt(JwtEncoder encoder) {
        this.encoder = encoder;
    }

    public LoginRespuesta emitir(Usuario usuario) {
        Instant ahora = Instant.now();
        var claims = JwtClaimsSet.builder()
                .issuer(EMISOR)
                .subject(usuario.getId().toString())
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(DURACION_SEGUNDOS))
                .claim("rol", usuario.getRol().name())
                .build();
        var headers = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(headers, claims)).getTokenValue();
        return new LoginRespuesta(token, "Bearer", DURACION_SEGUNDOS, usuario.getRol());
    }
}
