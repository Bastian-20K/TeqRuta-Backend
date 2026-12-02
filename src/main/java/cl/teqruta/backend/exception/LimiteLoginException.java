package cl.teqruta.backend.exception;

import org.springframework.http.HttpStatus;

public final class LimiteLoginException extends ApiException {
    private final long esperaSegundos;

    public LimiteLoginException(long esperaSegundos) {
        super(HttpStatus.TOO_MANY_REQUESTS, "Demasiados intentos de inicio de sesión");
        this.esperaSegundos = esperaSegundos;
    }

    public long esperaSegundos() {
        return esperaSegundos;
    }
}
