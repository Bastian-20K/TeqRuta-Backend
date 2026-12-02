package cl.teqruta.backend.controller;

import java.util.List;
import java.util.UUID;

import cl.teqruta.backend.dto.ViajeRespuesta;
import cl.teqruta.backend.dto.ViajeSolicitud;
import cl.teqruta.backend.exception.ApiException;
import cl.teqruta.backend.service.ViajeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/viajes")
public class ViajeController {
    private final ViajeService viajes;

    public ViajeController(ViajeService viajes) {
        this.viajes = viajes;
    }

    @GetMapping
    public List<ViajeRespuesta> listar(@AuthenticationPrincipal Jwt jwt) {
        return viajes.listar(Long.valueOf(jwt.getSubject()));
    }

    @GetMapping("/{id}")
    public ViajeRespuesta obtener(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        return viajes.obtener(Long.valueOf(jwt.getSubject()), uuidCanonico(id));
    }

    @PutMapping("/{id}")
    public ViajeRespuesta guardar(@AuthenticationPrincipal Jwt jwt, @PathVariable String id,
                                  @Valid @RequestBody ViajeSolicitud solicitud) {
        return viajes.guardar(Long.valueOf(jwt.getSubject()), uuidCanonico(id), solicitud);
    }

    private static String uuidCanonico(String id) {
        try {
            if (UUID.fromString(id).toString().equals(id)) {
                return id;
            }
        } catch (IllegalArgumentException ignored) {
            // El formato inválido recibe la misma respuesta que un UUID no canónico.
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "El UUID debe estar en formato canónico en minúsculas");
    }
}
