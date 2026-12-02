package cl.teqruta.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class TeqRutaApplication {
    public static void main(String[] args) {
        var context = SpringApplication.run(TeqRutaApplication.class, args);
        if (context.getEnvironment().matchesProfiles("crear-usuario")) {
            context.close();
        }
    }
}
