package cl.teqruta.backend.dto;

import cl.teqruta.backend.entity.EstadoViaje;
import cl.teqruta.backend.entity.Vehiculo;
import jakarta.validation.constraints.*;

public record ViajeSolicitud(
        @NotBlank @Size(max = 255) String tecnico,
        @NotBlank @Size(max = 255) String matricula,
        @NotNull Vehiculo vehiculo,
        @NotBlank @Size(max = 255) String origen,
        @NotBlank @Size(max = 255) String destino,
        @NotNull @PositiveOrZero Integer odometroInicio,
        @NotNull @PositiveOrZero Long inicioUtc,
        @NotNull @PositiveOrZero Long modificadoUtc,
        @PositiveOrZero Integer odometroFin,
        @PositiveOrZero Integer peajes,
        @PositiveOrZero Long finUtc,
        @NotNull EstadoViaje estado,
        @NotNull @Positive Long revisionLocal
) {}
