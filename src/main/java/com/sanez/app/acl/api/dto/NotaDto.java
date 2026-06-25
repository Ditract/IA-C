package com.sanez.app.acl.api.dto;

import java.time.LocalDateTime;

public record NotaDto(
        Long id,
        String titulo,
        String contenido,
        String categoria,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
