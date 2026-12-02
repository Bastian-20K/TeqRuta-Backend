package cl.teqruta.backend.config;

import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import cl.teqruta.backend.entity.Rol;
import cl.teqruta.backend.security.TokensJwt;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

@Configuration(proxyBeanMethods = false)
@Profile("!crear-usuario")
public class JwtConfig {
    @Bean
    SecretKey jwtKey(@Value("${teqruta.jwt.secret-base64}") String base64) {
        byte[] key;
        try {
            key = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("TEQRUTA_JWT_SECRET_BASE64 debe usar Base64 estándar");
        }
        if (key.length < 32) {
            throw new IllegalArgumentException("La clave JWT debe tener al menos 32 bytes aleatorios");
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtKey) {
        var decoder = NimbusJwtDecoder.withSecretKey(jwtKey).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ZERO),
                new JwtIssuerValidator(TokensJwt.EMISOR),
                JwtConfig::validarIdentidad));
        return decoder;
    }

    private static OAuth2TokenValidatorResult validarIdentidad(Jwt jwt) {
        try {
            if (jwt.getExpiresAt() != null && Long.parseLong(jwt.getSubject()) > 0) {
                Rol.valueOf(jwt.getClaimAsString("rol"));
                return OAuth2TokenValidatorResult.success();
            }
        } catch (IllegalArgumentException | NullPointerException ignored) {
            // Claims sin identidad válida.
        }
        return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
    }
}
