package com.sanez.app.chat;

import com.sanez.app.acl.api.NotasAclService;
import com.sanez.app.acl.api.dto.EstadisticasResponse;
import com.sanez.app.acl.api.dto.NotaDto;
import com.sanez.app.acl.api.dto.PerfilDto;
import com.sanez.app.chat.dto.ChatResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
public class ProactiveInsightService {

    private final NotasAclService aclService;
    private final ChatClient proactiveChatClient;
    private final ChatMemory chatMemory;

    public ProactiveInsightService(
            NotasAclService aclService,
            @Qualifier("asistenteProactivo") ChatClient proactiveChatClient,
            ChatMemory chatMemory
    ) {
        this.aclService = aclService;
        this.proactiveChatClient = proactiveChatClient;
        this.chatMemory = chatMemory;
    }

    public ChatResponse generarBienvenida(String jwt, String sessionId) {
        if (jwt == null || jwt.isBlank()) {
            return new ChatResponse(
                    "No pude acceder a tus notas porque falta la autenticación. Inicia sesión e intenta de nuevo.",
                    sessionId
            );
        }

        try {
            PerfilDto perfil = aclService.obtenerPerfil(jwt);
            EstadisticasResponse estadisticas = aclService.obtenerEstadisticas(jwt);
            List<NotaDto> recientes = aclService.obtenerNotasRecientes(20, jwt);

            ProactiveInsightContext context = ProactiveInsightContext.build(perfil, estadisticas, recientes);
            String respuesta = proactiveChatClient.prompt()
                    .user("Genera el mensaje de bienvenida usando estos datos:\n\n" + context.toPromptContext())
                    .call()
                    .content();

            chatMemory.add(sessionId, List.of(new AssistantMessage(respuesta)));
            return new ChatResponse(respuesta, sessionId);
        } catch (Exception e) {
            log.error("Error generando bienvenida proactiva: {}", e.getMessage());
            return new ChatResponse(
                    "No pude conectar con tus notas en este momento. Intenta de nuevo en unos segundos.",
                    sessionId
            );
        }
    }

}
