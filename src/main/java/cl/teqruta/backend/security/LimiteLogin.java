package cl.teqruta.backend.security;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

public final class LimiteLogin {
    private final int porCuenta;
    private final int global;
    private final long ventanaNanos;
    private final LongSupplier reloj;
    private final ArrayDeque<Intento> intentos = new ArrayDeque<>();
    private final Map<String, ArrayDeque<Intento>> cuentas = new HashMap<>();

    public LimiteLogin(int porCuenta, int global, int ventanaSegundos) {
        this(porCuenta, global, ventanaSegundos, System::nanoTime);
    }

    LimiteLogin(int porCuenta, int global, int ventanaSegundos, LongSupplier reloj) {
        if (porCuenta < 1 || porCuenta > global || global > 10_000) {
            throw new IllegalArgumentException("Los límites de login deben cumplir 1 <= por-cuenta <= global <= 10000");
        }
        if (ventanaSegundos < 1 || ventanaSegundos > 3_600) {
            throw new IllegalArgumentException("La ventana de login debe durar entre 1 y 3600 segundos");
        }
        this.porCuenta = porCuenta;
        this.global = global;
        this.ventanaNanos = TimeUnit.SECONDS.toNanos(ventanaSegundos);
        this.reloj = reloj;
    }

    /**
     * Reserva un intento o devuelve los segundos de espera. Cero indica que fue admitido.
     */
    public synchronized long reservar(String username) {
        long ahora = reloj.getAsLong();
        retirarVencidos(ahora);

        var cuenta = cuentas.get(username);
        long esperaGlobal = intentos.size() == global ? restante(intentos.getFirst(), ahora) : 0;
        long esperaCuenta = cuenta != null && cuenta.size() == porCuenta ? restante(cuenta.getFirst(), ahora) : 0;
        long espera = Math.max(esperaGlobal, esperaCuenta);
        if (espera > 0) {
            return TimeUnit.NANOSECONDS.toSeconds(espera - 1) + 1;
        }

        var intento = new Intento(username, ahora);
        intentos.addLast(intento);
        cuentas.computeIfAbsent(username, clave -> new ArrayDeque<>()).addLast(intento);
        return 0;
    }

    private void retirarVencidos(long ahora) {
        while (!intentos.isEmpty() && restante(intentos.getFirst(), ahora) <= 0) {
            var vencido = intentos.removeFirst();
            var cuenta = cuentas.get(vencido.username());
            cuenta.removeFirst();
            if (cuenta.isEmpty()) {
                cuentas.remove(vencido.username());
            }
        }
    }

    private long restante(Intento intento, long ahora) {
        return ventanaNanos - (ahora - intento.instante());
    }

    private record Intento(String username, long instante) {}
}
