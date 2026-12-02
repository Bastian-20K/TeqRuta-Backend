package cl.teqruta.backend.config;

import java.util.List;

import cl.teqruta.backend.security.LimiteLogin;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
@Profile("!crear-usuario")
public class SecurityConfig {
    @Bean
    LimiteLogin limiteLogin(@Value("${teqruta.login.por-cuenta}") int porCuenta,
                            @Value("${teqruta.login.global}") int global,
                            @Value("${teqruta.login.ventana-segundos}") int ventanaSegundos) {
        return new LimiteLogin(porCuenta, global, ventanaSegundos);
    }

    @Bean
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/viajes", "/api/viajes/*", "/api/viajes/*/boleta").hasRole("TECNICO")
                        .requestMatchers(HttpMethod.PUT, "/api/viajes/*", "/api/viajes/*/boleta").hasRole("TECNICO")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(token ->
                        new JwtAuthenticationToken(token,
                                List.of(new SimpleGrantedAuthority("ROLE_" + token.getClaimAsString("rol")))))))
                .build();
    }
}
