package com.sanez.app.acl.mapper;

import com.sanez.app.acl.api.dto.NotaDto;
import com.sanez.app.acl.notas.dto.NotaResponse;

import java.util.List;

public final class NotaMapper {

    private NotaMapper() {
    }

    public static NotaDto toDto(NotaResponse response) {
        if (response == null) {
            return null;
        }
        return new NotaDto(
                response.getId(),
                response.getTitulo(),
                response.getContenido(),
                response.getCategoria(),
                response.getCreatedAt(),
                response.getUpdatedAt()
        );
    }

    public static List<NotaDto> toDtoList(List<NotaResponse> responses) {
        if (responses == null) {
            return List.of();
        }
        return responses.stream()
                .map(NotaMapper::toDto)
                .toList();
    }

}
