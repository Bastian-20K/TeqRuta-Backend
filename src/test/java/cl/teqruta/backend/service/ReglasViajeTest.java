package cl.teqruta.backend.service;

import cl.teqruta.backend.dto.ViajeSolicitud;
import cl.teqruta.backend.entity.EstadoViaje;
import cl.teqruta.backend.entity.Vehiculo;
import cl.teqruta.backend.exception.ApiException;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import static cl.teqruta.backend.entity.EstadoViaje.*;
import static org.junit.jupiter.api.Assertions.*;

class ReglasViajeTest {
    @Test
    void calculaDistanciaYPeajesEnAmbasTarifas() {
        assertEquals(new ReglasViaje.Cierre(10, 1550),
                ReglasViaje.validarYCalcular(viaje(Vehiculo.Empresa, 110, 50, 1500L, FINALIZADO)));
        assertEquals(new ReglasViaje.Cierre(10, 3000),
                ReglasViaje.validarYCalcular(viaje(Vehiculo.Particular, 110, null, 1500L, FINALIZADO)));
    }

    @Test
    void mantieneNulosLosCamposCalculadosDeUnViajeActivo() {
        assertEquals(new ReglasViaje.Cierre(null, null),
                ReglasViaje.validarYCalcular(viaje(Vehiculo.Empresa, null, null, null, EN_CURSO)));
        assertThrows(ApiException.class,
                () -> ReglasViaje.validarYCalcular(viaje(Vehiculo.Empresa, null, 0, null, EN_CURSO)));
    }

    @Test
    void rechazaOdometroMenorFechasInvalidasYDesbordamiento() {
        assertThrows(ApiException.class,
                () -> ReglasViaje.validarYCalcular(viaje(Vehiculo.Empresa, 99, null, 1500L, FINALIZADO)));
        assertThrows(ApiException.class,
                () -> ReglasViaje.validarYCalcular(viaje(Vehiculo.Empresa, 100, null, 999L, FINALIZADO)));
        assertThrows(ApiException.class,
                () -> ReglasViaje.validarYCalcular(viaje(Vehiculo.Empresa, 100, null, 2001L, FINALIZADO)));
        assertThrows(ApiException.class,
                () -> ReglasViaje.validarYCalcular(viaje(Vehiculo.Empresa, Integer.MAX_VALUE, 1, 1500L, FINALIZADO)));
    }

    @Test
    void validaCamposObligatoriosYNegativos() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var datos = new ViajeSolicitud("", null, null, "A", "B", -1, -1L, null,
                    -1, -1, -1L, null, 0L);
            assertEquals(11, factory.getValidator().validate(datos).size());
        }
    }

    private ViajeSolicitud viaje(Vehiculo tipo, Integer fin, Integer peajes, Long fecha, EstadoViaje estado) {
        return new ViajeSolicitud("Técnico", "ABCD12", tipo, "A", "B", 100, 1000L, 2000L,
                fin, peajes, fecha, estado, 1L);
    }
}
