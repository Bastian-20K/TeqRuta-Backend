package cl.teqruta.backend.config;

import java.io.Console;
import java.util.Arrays;

import cl.teqruta.backend.entity.Rol;
import cl.teqruta.backend.entity.Usuario;
import cl.teqruta.backend.repository.UsuarioRepository;
import cl.teqruta.backend.security.Credenciales;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("crear-usuario")
public class CrearUsuario implements ApplicationRunner {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;

    public CrearUsuario(UsuarioRepository usuarios, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.encoder = encoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        Console consola = System.console();
        if (consola == null) {
            throw new IllegalStateException("Ejecuta el JAR desde una consola interactiva");
        }
        String username = consola.readLine("Usuario: ");
        if (username == null || !username.matches("[a-z0-9][a-z0-9._-]{0,63}")) {
            throw new IllegalArgumentException("Nombre de usuario inválido");
        }
        Rol rol = Rol.valueOf(consola.readLine("Rol (ADMIN o TECNICO): "));
        if (rol != Rol.ADMIN && rol != Rol.TECNICO) {
            throw new IllegalArgumentException("Rol inválido para el aprovisionamiento inicial");
        }
        char[] inicial = consola.readPassword("Contraseña: ");
        char[] confirmacion = consola.readPassword("Repite la contraseña: ");
        try {
            if (inicial == null || !Arrays.equals(inicial, confirmacion) || inicial.length < 14) {
                throw new IllegalArgumentException("Las contraseñas deben coincidir y tener al menos 14 caracteres");
            }
            String password = new String(inicial);
            if (!Credenciales.passwordAdmiteBCrypt(password)) {
                throw new IllegalArgumentException("La contraseña admite hasta 72 bytes UTF-8");
            }
            if (usuarios.findByUsername(username).isPresent()) {
                throw new IllegalArgumentException("El usuario ya existe");
            }
            usuarios.saveAndFlush(new Usuario(username, encoder.encode(password), rol));
            consola.printf("Usuario creado.%n");
        } finally {
            if (inicial != null) {
                Arrays.fill(inicial, '\0');
            }
            if (confirmacion != null) {
                Arrays.fill(confirmacion, '\0');
            }
        }
    }
}
