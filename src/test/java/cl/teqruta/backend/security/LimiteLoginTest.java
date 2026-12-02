package cl.teqruta.backend.security;

import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LimiteLoginTest {
    private final AtomicLong reloj = new AtomicLong();

    @Test
    void limitaPorCuentaSinConsumirCupoGlobalNiExtenderElBloqueo() {
        var limite = new LimiteLogin(2, 3, 10, reloj::get);
        assertEquals(0, limite.reservar("ana"));
        avanzar(1_000);
        assertEquals(0, limite.reservar("ana"));
        assertEquals(9, limite.reservar("ana"));
        assertEquals(0, limite.reservar("berta"));
        assertEquals(9, limite.reservar("carla"));
        avanzar(8_999);
        assertEquals(1, limite.reservar("ana"));
        avanzar(1);
        assertEquals(0, limite.reservar("ana"));
    }

    @Test
    void esperaHastaQueHayaCupoEnAmbosLimites() {
        var limite = new LimiteLogin(1, 2, 10, reloj::get);
        assertEquals(0, limite.reservar("ana"));
        avanzar(2_000);
        assertEquals(0, limite.reservar("berta"));
        assertEquals(8, limite.reservar("carla"));
        assertEquals(10, limite.reservar("berta"));
        avanzar(8_000);
        assertEquals(2, limite.reservar("berta"));
        assertEquals(0, limite.reservar("carla"));
    }

    @Test
    void rotaCuentasAlVencerLaVentanaAunqueSeRechacenMuchosNombres() {
        var limite = new LimiteLogin(1, 2, 3, reloj::get);
        for (int ventana = 0; ventana < 10; ventana++) {
            assertEquals(0, limite.reservar("recurrente"));
            assertEquals(0, limite.reservar("admitida-" + ventana));
            for (int intento = 0; intento < 100; intento++) {
                assertEquals(3, limite.reservar("rechazada-" + ventana + "-" + intento));
            }
            avanzar(3_000);
        }
    }

    @Test
    void haceAtomicasLasReservasConcurrentesPorCuentaYGlobales() throws Exception {
        var limite = new LimiteLogin(3, 7, 15, reloj::get);
        try (var executor = Executors.newFixedThreadPool(12)) {
            var porCuenta = IntStream.range(0, 48)
                    .<Callable<Long>>mapToObj(i -> () -> limite.reservar("compartida")).toList();
            var globales = IntStream.range(0, 48)
                    .<Callable<Long>>mapToObj(i -> () -> limite.reservar("cuenta-" + i)).toList();
            for (var grupo : java.util.List.of(porCuenta, globales)) {
                long admitidas = 0;
                for (var resultado : executor.invokeAll(grupo, 5, TimeUnit.SECONDS)) {
                    assertFalse(resultado.isCancelled());
                    long espera = resultado.get();
                    if (espera == 0) {
                        admitidas++;
                    } else {
                        assertEquals(15, espera);
                    }
                }
                assertEquals(grupo == porCuenta ? 3 : 4, admitidas);
            }
        }
    }

    @Test
    void rechazaConfiguracionesInvalidas() {
        assertThrows(IllegalArgumentException.class, () -> new LimiteLogin(0, 2, 10));
        assertThrows(IllegalArgumentException.class, () -> new LimiteLogin(3, 2, 10));
        assertThrows(IllegalArgumentException.class, () -> new LimiteLogin(1, 10_001, 10));
        assertThrows(IllegalArgumentException.class, () -> new LimiteLogin(1, 2, 0));
        assertThrows(IllegalArgumentException.class, () -> new LimiteLogin(1, 2, 3_601));
    }

    private void avanzar(long milisegundos) {
        reloj.addAndGet(TimeUnit.MILLISECONDS.toNanos(milisegundos));
    }
}
