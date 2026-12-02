package cl.teqruta.backend.service;

import java.util.List;
import java.util.Objects;

import cl.teqruta.backend.dto.ViajeRespuesta;
import cl.teqruta.backend.dto.ViajeSolicitud;
import cl.teqruta.backend.entity.EstadoViaje;
import cl.teqruta.backend.entity.Rol;
import cl.teqruta.backend.entity.Usuario;
import cl.teqruta.backend.entity.Viaje;
import cl.teqruta.backend.exception.ApiException;
import cl.teqruta.backend.repository.UsuarioRepository;
import cl.teqruta.backend.repository.ViajeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ViajeService {
    private final UsuarioRepository usuarios;
    private final ViajeRepository viajes;

    public ViajeService(UsuarioRepository usuarios, ViajeRepository viajes) {
        this.usuarios = usuarios;
        this.viajes = viajes;
    }

    @Transactional(readOnly = true)
    public List<ViajeRespuesta> listar(Long usuarioId) {
        verificarTecnico(usuarios.findById(usuarioId).orElse(null));
        return viajes.findAllByUsuario_IdOrderByInicioUtcDescIdAsc(usuarioId).stream()
                .map(ViajeService::respuesta).toList();
    }

    @Transactional(readOnly = true)
    public ViajeRespuesta obtener(Long usuarioId, String id) {
        verificarTecnico(usuarios.findById(usuarioId).orElse(null));
        return viajes.findByIdAndUsuario_Id(id, usuarioId).map(ViajeService::respuesta)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Viaje no encontrado"));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ViajeRespuesta guardar(Long usuarioId, String id, ViajeSolicitud datos) {
        // El bloqueo del propietario serializa sus escrituras, incluso antes de que exista el viaje.
        Usuario propietario = usuarios.bloquearPorId(usuarioId).orElse(null);
        verificarTecnico(propietario);
        Viaje viaje = viajes.findById(id).orElse(null);
        if (viaje == null) {
            if (datos.estado() == EstadoViaje.EN_CURSO
                    && viajes.existsByUsuario_IdAndEstado(usuarioId, EstadoViaje.EN_CURSO)) {
                throw conflicto("Ya existe un viaje en curso");
            }
            viaje = new Viaje(id, propietario);
        } else {
            if (!viaje.getUsuarioId().equals(usuarioId)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Acceso denegado");
            }
            int orden = datos.revisionLocal().compareTo(viaje.getRevisionLocal());
            if (orden < 0) {
                throw conflicto("Revisión obsoleta");
            }
            if (orden == 0) {
                if (!datos.equals(datosRegistrados(viaje))) {
                    throw conflicto("La revisión ya existe con otros datos");
                }
                return respuesta(viaje);
            }
            validarActualizacion(viaje, datos);
        }

        var cierre = ReglasViaje.validarYCalcular(datos);
        viaje.aplicar(datos.tecnico(), datos.matricula(), datos.vehiculo(), datos.origen(),
                datos.destino(), datos.odometroInicio(), datos.inicioUtc(), datos.modificadoUtc(),
                datos.odometroFin(), datos.peajes(), datos.finUtc(), datos.estado(),
                datos.revisionLocal(), cierre.distancia(), cierre.costo());
        return respuesta(viajes.saveAndFlush(viaje));
    }

    private static void verificarTecnico(Usuario usuario) {
        if (usuario == null || !usuario.isHabilitado() || usuario.getRol() != Rol.TECNICO) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Acceso denegado");
        }
    }

    private static void validarActualizacion(Viaje anterior, ViajeSolicitud datos) {
        if (datos.modificadoUtc() < anterior.getModificadoUtc()
                || !datos.inicioUtc().equals(anterior.getInicioUtc())
                || !datos.odometroInicio().equals(anterior.getOdometroInicio())
                || !datos.tecnico().equals(anterior.getTecnico())
                || !datos.matricula().equals(anterior.getMatricula())
                || datos.vehiculo() != anterior.getVehiculo()) {
            throw conflicto("Los datos de inicio son inmutables y modificadoUtc no puede retroceder");
        }
        if (anterior.getEstado() == EstadoViaje.FINALIZADO
                && (datos.estado() != EstadoViaje.FINALIZADO
                || !Objects.equals(datos.finUtc(), anterior.getFinUtc())
                || !Objects.equals(datos.odometroFin(), anterior.getOdometroFin()))) {
            throw conflicto("No se puede reabrir ni cambiar el cierre de un viaje finalizado");
        }
        if (datos.estado() == EstadoViaje.EN_CURSO
                && (!datos.origen().equals(anterior.getOrigen()) || !datos.destino().equals(anterior.getDestino()))) {
            throw conflicto("Solo se pueden editar origen y destino al sincronizar un viaje finalizado");
        }
    }

    private static ViajeSolicitud datosRegistrados(Viaje v) {
        return new ViajeSolicitud(v.getTecnico(), v.getMatricula(), v.getVehiculo(), v.getOrigen(),
                v.getDestino(), v.getOdometroInicio(), v.getInicioUtc(), v.getModificadoUtc(),
                v.getOdometroFin(), v.getPeajes(), v.getFinUtc(), v.getEstado(), v.getRevisionLocal());
    }

    private static ViajeRespuesta respuesta(Viaje v) {
        return new ViajeRespuesta(v.getId(), v.getTecnico(), v.getMatricula(), v.getVehiculo(),
                v.getOrigen(), v.getDestino(), v.getOdometroInicio(), v.getInicioUtc(),
                v.getModificadoUtc(), v.getOdometroFin(), v.getDistancia(), v.getPeajes(),
                v.getCostoProvisional(), v.getFinUtc(), v.getEstado(), v.getRevisionLocal(),
                v.getVersionServidor());
    }

    private static ApiException conflicto(String mensaje) {
        return new ApiException(HttpStatus.CONFLICT, mensaje);
    }
}
