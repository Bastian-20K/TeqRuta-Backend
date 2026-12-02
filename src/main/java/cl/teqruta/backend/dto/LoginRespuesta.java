package cl.teqruta.backend.dto;

import cl.teqruta.backend.entity.Rol;

public record LoginRespuesta(String accessToken, String tokenType, long expiresIn, Rol rol) {}
