package cl.teqruta.backend.service;

import cl.teqruta.backend.dto.ViajeSolicitud;
import cl.teqruta.backend.entity.EstadoViaje;
import cl.teqruta.backend.exception.ApiException;
import org.springframework.http.HttpStatus;

final class ReglasViaje {
    private ReglasViaje() {}

    static Cierre validarYCalcular(ViajeSolicitud datos) {
        if (datos.modificadoUtc() < datos.inicioUtc()) {
            throw invalido("modificadoUtc debe ser mayor o igual a inicioUtc");
        }
        if (datos.estado() == EstadoViaje.EN_CURSO) {
            if (datos.odometroFin() != null || datos.peajes() != null || datos.finUtc() != null) {
                throw invalido("Un viaje EN_CURSO debe tener los campos de cierre nulos");
            }
            return new Cierre(null, null);
        }
        if (datos.finUtc() == null || datos.finUtc() < datos.inicioUtc()
                || datos.finUtc() > datos.modificadoUtc()) {
            throw invalido("finUtc debe estar entre inicioUtc y modificadoUtc");
        }
        if (datos.odometroFin() == null || datos.odometroFin() < datos.odometroInicio()) {
            throw invalido("odometroFin debe ser mayor o igual a odometroInicio");
        }
        int distancia = datos.odometroFin() - datos.odometroInicio();
        long costo = (long) distancia * datos.vehiculo().tarifa()
                + (datos.peajes() == null ? 0 : datos.peajes());
        if (costo > Integer.MAX_VALUE) {
            throw invalido("El costo provisional excede el rango de Android");
        }
        return new Cierre(distancia, (int) costo);
    }

    private static ApiException invalido(String mensaje) {
        return new ApiException(HttpStatus.BAD_REQUEST, mensaje);
    }

    record Cierre(Integer distancia, Integer costo) {}
}
