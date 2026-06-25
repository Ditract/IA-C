package com.sanez.app.chat;

import com.sanez.app.acl.api.NotasAclService;
import com.sanez.app.acl.api.dto.EstadisticasResponse;
import com.sanez.app.acl.api.dto.NotaDto;
import com.sanez.app.chat.dto.ChatResponse;
import com.sanez.app.chat.dto.ContextualChatRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class ContextualInsightService {

    private static final List<String> ACCIONES_VALIDAS = List.of("CREAR", "EDITAR", "BORRAR", "FAVORITA");

    private final NotasAclService aclService;
    private final ChatClient contextualChatClient;
    private final ChatMemory chatMemory;

    public ContextualInsightService(
            NotasAclService aclService,
            @Qualifier("asistenteContextual") ChatClient contextualChatClient,
            ChatMemory chatMemory
    ) {
        this.aclService = aclService;
        this.contextualChatClient = contextualChatClient;
        this.chatMemory = chatMemory;
    }

    public ChatResponse generarMensajeContextual(ContextualChatRequest request, String jwt) {
        String sessionId = request.sessionId() != null ? request.sessionId() : java.util.UUID.randomUUID().toString();

        if (jwt == null || jwt.isBlank()) {
            return new ChatResponse(
                    "No pude generar una sugerencia porque falta la autenticación.",
                    sessionId
            );
        }

        String accion = request.accion() != null ? request.accion().trim().toUpperCase() : "";
        if (!ACCIONES_VALIDAS.contains(accion)) {
            return new ChatResponse(
                    "Acción no reconocida. Usa CREAR, EDITAR, BORRAR o FAVORITA.",
                    sessionId
            );
        }

        try {
            String contextoNota = resolverContextoNota(request, jwt, accion);
            String respuesta = contextualChatClient.prompt()
                    .user("Acción realizada: " + accion + "\n\n" + contextoNota)
                    .call()
                    .content();

            chatMemory.add(sessionId, List.of(new AssistantMessage(respuesta)));
            return new ChatResponse(respuesta, sessionId);
        } catch (Exception e) {
            log.error("Error generando mensaje contextual: {}", e.getMessage());
            return new ChatResponse(
                    "No pude generar una sugerencia en este momento.",
                    sessionId
            );
        }
    }

    private String resolverContextoNota(ContextualChatRequest request, String jwt, String accion) {
        StringBuilder sb = new StringBuilder();

        if (request.notaId() != null) {
            sb.append("ID de nota: ").append(request.notaId()).append('\n');
        }

        Optional<NotaDto> nota = request.notaId() != null
                ? aclService.obtenerNotaPorId(request.notaId(), jwt)
                : Optional.empty();

        if (nota.isPresent()) {
            NotaDto n = nota.get();
            sb.append("Título: ").append(n.titulo()).append('\n');
            if (n.categoria() != null && !n.categoria().isBlank()) {
                sb.append("Categoría: ").append(n.categoria()).append('\n');
            }
            if (n.contenido() != null && !n.contenido().isBlank()) {
                String resumen = n.contenido().length() > 200
                        ? n.contenido().substring(0, 200) + "..."
                        : n.contenido();
                sb.append("Contenido (resumen): ").append(resumen).append('\n');
            }
        } else {
            if (request.tituloNota() != null && !request.tituloNota().isBlank()) {
                sb.append("Título: ").append(request.tituloNota()).append('\n');
            }
            if (request.categoria() != null && !request.categoria().isBlank()) {
                sb.append("Categoría: ").append(request.categoria()).append('\n');
            }
        }

        if ("BORRAR".equals(accion) && nota.isEmpty() && request.tituloNota() != null) {
            sb.append("La nota ya fue eliminada del sistema.\n");
        }

        if ("FAVORITA".equals(accion)) {
            EstadisticasResponse estadisticas = aclService.obtenerEstadisticas(jwt);
            long totalFavoritas = estadisticas != null ? estadisticas.getTotalFavoritas() : 0;
            sb.append("Total favoritas actuales: ").append(totalFavoritas).append('\n');
            sb.append("IMPORTANTE: Usar exactamente ").append(totalFavoritas)
                    .append(" como número de favoritas si lo mencionas.\n");
        }

        return sb.toString();
    }

}
