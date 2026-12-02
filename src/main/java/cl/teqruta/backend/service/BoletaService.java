package cl.teqruta.backend.service;

import java.util.Arrays;

import cl.teqruta.backend.entity.Boleta;
import cl.teqruta.backend.exception.ApiException;
import cl.teqruta.backend.repository.BoletaRepository;
import cl.teqruta.backend.repository.UsuarioRepository;
import cl.teqruta.backend.repository.ViajeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class BoletaService {
    private final UsuarioRepository usuarios;
    private final ViajeRepository viajes;
    private final BoletaRepository boletas;

    public BoletaService(UsuarioRepository usuarios, ViajeRepository viajes, BoletaRepository boletas) {
        this.usuarios = usuarios;
        this.viajes = viajes;
        this.boletas = boletas;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long guardar(Long usuarioId, String viajeId, long revisionLocal, MultipartFile archivo) {
        // Comparte el bloqueo de ViajeService incluso cuando la fila de boleta aún no existe.
        ViajeService.verificarTecnico(usuarios.bloquearPorId(usuarioId).orElse(null));
        verificarViajePropio(usuarioId, viajeId);

        Boleta boleta = boletas.findById(viajeId).orElseGet(() -> new Boleta(viajeId));
        if (revisionLocal < boleta.getRevisionLocal()) {
            throw new ApiException(HttpStatus.CONFLICT, "Revisión de boleta obsoleta");
        }
        ImagenBoleta imagen = ImagenBoleta.leer(archivo);
        if (revisionLocal == boleta.getRevisionLocal()) {
            if (!Arrays.equals(imagen.bytes(), boleta.getImagen())) {
                throw new ApiException(HttpStatus.CONFLICT, "La revisión de boleta ya existe con otra imagen");
            }
            return boleta.getRevisionLocal();
        }
        boleta.aplicar(imagen.bytes(), imagen.tipoMime(), revisionLocal, System.currentTimeMillis());
        boletas.saveAndFlush(boleta);
        return revisionLocal;
    }

    @Transactional(readOnly = true)
    public Boleta obtener(Long usuarioId, String viajeId) {
        ViajeService.verificarTecnico(usuarios.findById(usuarioId).orElse(null));
        verificarViajePropio(usuarioId, viajeId);
        return boletas.findById(viajeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Boleta no encontrada"));
    }

    private void verificarViajePropio(Long usuarioId, String viajeId) {
        if (viajes.findByIdAndUsuario_Id(viajeId, usuarioId).isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Viaje no encontrado");
        }
    }
}
