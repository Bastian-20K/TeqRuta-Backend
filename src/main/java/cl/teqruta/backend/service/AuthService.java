package cl.teqruta.backend.service;

import java.util.UUID;

import cl.teqruta.backend.dto.LoginRespuesta;
import cl.teqruta.backend.dto.LoginSolicitud;
import cl.teqruta.backend.exception.ApiException;
import cl.teqruta.backend.exception.LimiteLoginException;
import cl.teqruta.backend.repository.UsuarioRepository;
import cl.teqruta.backend.security.Credenciales;
import cl.teqruta.backend.security.LimiteLogin;
import cl.teqruta.backend.security.TokensJwt;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@Profile("!crear-usuario")
public class AuthService {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder passwords;
    private final TokensJwt tokens;
    private final LimiteLogin limiteLogin;
    private final String hashAuxiliar;

    public AuthService(UsuarioRepository usuarios, PasswordEncoder passwords, TokensJwt tokens,
                       LimiteLogin limiteLogin) {
        this.usuarios = usuarios;
        this.passwords = passwords;
        this.tokens = tokens;
        this.limiteLogin = limiteLogin;
        this.hashAuxiliar = passwords.encode(UUID.randomUUID().toString());
    }

    public LoginRespuesta login(LoginSolicitud datos) {
        long esperaSegundos = limiteLogin.reservar(datos.username());
        if (esperaSegundos > 0) {
            throw new LimiteLoginException(esperaSegundos);
        }
        if (!Credenciales.passwordAdmiteBCrypt(datos.password())) {
            throw credencialesInvalidas();
        }
        var usuario = usuarios.findByUsername(datos.username()).orElse(null);
        String hash = usuario == null ? hashAuxiliar : usuario.getPasswordHash();
        boolean coincide = passwords.matches(datos.password(), hash);
        if (!coincide || usuario == null || !usuario.isHabilitado()) {
            throw credencialesInvalidas();
        }
        return tokens.emitir(usuario);
    }

    private static ApiException credencialesInvalidas() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Credenciales inválidas");
    }
}
