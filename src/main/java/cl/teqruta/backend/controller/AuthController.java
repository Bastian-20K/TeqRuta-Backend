package cl.teqruta.backend.controller;

import cl.teqruta.backend.dto.LoginRespuesta;
import cl.teqruta.backend.dto.LoginSolicitud;
import cl.teqruta.backend.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("!crear-usuario")
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginRespuesta> login(@Valid @RequestBody LoginSolicitud solicitud) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(auth.login(solicitud));
    }
}
