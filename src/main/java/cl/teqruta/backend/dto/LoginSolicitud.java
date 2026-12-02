package cl.teqruta.backend.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginSolicitud(
        @NotEmpty @Pattern(regexp = "[a-z0-9][a-z0-9._-]{0,63}") String username,
        @NotEmpty @Size(max = 72) String password
) {}
