package cl.teqruta.backend.controller;

import java.util.List;
import java.util.UUID;

import cl.teqruta.backend.dto.ViajeRespuesta;
import cl.teqruta.backend.dto.ViajeSolicitud;
import cl.teqruta.backend.exception.ApiException;
import cl.teqruta.backend.service.BoletaService;
import cl.teqruta.backend.service.ViajeService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/viajes")
public class ViajeController {
    private static final String REVISION_BOLETA = "X-Revision-Local";
    private final ViajeService viajes;
    private final BoletaService boletas;

    public ViajeController(ViajeService viajes, BoletaService boletas) {
        this.viajes = viajes;
        this.boletas = boletas;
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

    @PutMapping(path = "/{viajeId}/boleta", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> guardarBoleta(@AuthenticationPrincipal Jwt jwt, @PathVariable String viajeId,
                                             @RequestPart("foto") MultipartFile foto,
                                             @RequestPart("revisionLocal") String revisionLocal) {
        long guardada = boletas.guardar(Long.valueOf(jwt.getSubject()), uuidCanonico(viajeId),
                revisionBoleta(revisionLocal), foto);
        return ResponseEntity.noContent().header(REVISION_BOLETA, Long.toString(guardada)).build();
    }

    @GetMapping("/{viajeId}/boleta")
    public ResponseEntity<byte[]> obtenerBoleta(@AuthenticationPrincipal Jwt jwt, @PathVariable String viajeId) {
        var boleta = boletas.obtener(Long.valueOf(jwt.getSubject()), uuidCanonico(viajeId));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(boleta.getTipoMime()))
                .contentLength(boleta.getImagen().length)
                .cacheControl(CacheControl.noStore())
                .header(REVISION_BOLETA, Long.toString(boleta.getRevisionLocal()))
                .body(boleta.getImagen());
    }

    private static long revisionBoleta(String texto) {
        if (texto.matches("[0-9]{1,19}")) {
            try {
                long revision = Long.parseLong(texto);
                if (revision > 0) {
                    return revision;
                }
            } catch (NumberFormatException ignored) {
                // Una cadena de 19 dígitos puede exceder Long.MAX_VALUE.
            }
        }
        throw new ApiException(HttpStatus.BAD_REQUEST, "La revisión de boleta debe ser un entero positivo de 64 bits");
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
