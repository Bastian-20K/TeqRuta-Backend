package cl.teqruta.backend.dto;

import cl.teqruta.backend.entity.EstadoViaje;
import cl.teqruta.backend.entity.Vehiculo;

public record ViajeRespuesta(
        String id,
        String tecnico,
        String matricula,
        Vehiculo vehiculo,
        String origen,
        String destino,
        Integer odometroInicio,
        Long inicioUtc,
        Long modificadoUtc,
        Integer odometroFin,
        Integer distancia,
        Integer peajes,
        Integer costoProvisional,
        Long finUtc,
        EstadoViaje estado,
        Long revisionLocal,
        Long versionServidor
) {}
