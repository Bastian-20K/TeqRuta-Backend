package cl.teqruta.backend.repository;

import java.util.List;
import java.util.Optional;
import cl.teqruta.backend.entity.EstadoViaje;
import cl.teqruta.backend.entity.Viaje;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ViajeRepository extends JpaRepository<Viaje, String> {
    List<Viaje> findAllByUsuario_IdOrderByInicioUtcDescIdAsc(Long usuarioId);
    Optional<Viaje> findByIdAndUsuario_Id(String id, Long usuarioId);
    boolean existsByUsuario_IdAndEstado(Long usuarioId, EstadoViaje estado);
}
