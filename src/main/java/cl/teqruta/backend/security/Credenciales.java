package cl.teqruta.backend.security;

import java.nio.charset.StandardCharsets;

public final class Credenciales {
    private Credenciales() {}

    public static boolean passwordAdmiteBCrypt(String password) {
        return !password.isEmpty() && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
