package cl.teqruta.backend.repository;

import java.util.Optional;
import cl.teqruta.backend.entity.Usuario;
import org.springframework.data.jpa.repository.*;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByUsername(String username);

    @Query(value = "SELECT * FROM usuarios WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Usuario> bloquearPorId(@org.springframework.data.repository.query.Param("id") Long id);
}
