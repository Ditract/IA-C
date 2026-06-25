package com.sanez.app.acl.api.dto;

import java.util.List;

public record PerfilDto(
        Long id,
        String nombre,
        List<Long> notasFavoritas
) {
}
