package com.sanez.app.chat.dto;

public record ContextualChatRequest(
        String accion,
        Long notaId,
        String tituloNota,
        String categoria,
        String sessionId
) {
}
