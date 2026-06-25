package com.sanez.app.chat;

import com.sanez.app.chat.dto.ChatRequest;
import com.sanez.app.chat.dto.ChatResponse;
import com.sanez.app.chat.dto.ContextualChatRequest;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatClient chatClient;
    private final ProactiveInsightService proactiveInsightService;
    private final ContextualInsightService contextualInsightService;

    public ChatController(
            @Qualifier("asistenteNotas") ChatClient chatClient,
            ProactiveInsightService proactiveInsightService,
            ContextualInsightService contextualInsightService
    ) {
        this.chatClient = chatClient;
        this.proactiveInsightService = proactiveInsightService;
        this.contextualInsightService = contextualInsightService;
    }

    @GetMapping("/bienvenida")
    public ResponseEntity<ChatResponse> bienvenida(
            @RequestParam(required = false) String sessionId,
            HttpServletRequest httpRequest
    ) {
        String resolvedSessionId = sessionId != null ? sessionId : UUID.randomUUID().toString();
        String jwt = extractJwt(httpRequest);
        ChatResponse response = proactiveInsightService.generarBienvenida(jwt, resolvedSessionId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/contextual")
    public ResponseEntity<ChatResponse> contextual(
            @RequestBody ContextualChatRequest request,
            HttpServletRequest httpRequest
    ) {
        String jwt = extractJwt(httpRequest);
        ChatResponse response = contextualInsightService.generarMensajeContextual(request, jwt);
        return ResponseEntity.ok(response);
    }

    @PostMapping
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request,
                                              HttpServletRequest httpRequest) {
        String sessionId = request.sessionId() != null ? request.sessionId() : UUID.randomUUID().toString();
        String jwt = extractJwt(httpRequest);

        try {
            String response = chatClient.prompt()
                    .user(request.mensaje())
                    .toolContext(Map.of("jwt", jwt))
                    .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
                    .call()
                    .content();
            return ResponseEntity.ok(new ChatResponse(response, sessionId));
        } catch (Exception e) {
            log.error("Error en chat: {}", e.getMessage());
            String errorMessage = "Lo siento, ocurrió un error al procesar tu solicitud. Por favor intenta de nuevo.";
            return ResponseEntity.ok(new ChatResponse(errorMessage, sessionId));
        }
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStream(@RequestBody ChatRequest request,
                                    HttpServletRequest httpRequest) {
        String sessionId = request.sessionId() != null ? request.sessionId() : UUID.randomUUID().toString();
        String jwt = extractJwt(httpRequest);

        return chatClient.prompt()
                .user(request.mensaje())
                .toolContext(Map.of("jwt", jwt))
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
                .stream()
                .content()
                .filter(token -> token != null && !token.isEmpty())
                // SSE descarta el espacio opcional tras "data:"; si el token empieza con espacio,
                // hay que anteponer otro para que el cliente lo reciba (Spring AI issue #1089).
                .map(token -> token.startsWith(" ") ? " " + token : token)
                .onErrorResume(e -> {
                    log.error("Error en chat stream: {}", e.getMessage());
                    return Flux.just("Lo siento, ocurrió un error al procesar tu solicitud. Por favor intenta de nuevo.");
                });
    }

    private String extractJwt(HttpServletRequest httpRequest) {
        String authHeader = httpRequest.getHeader("Authorization");
        log.debug("Authorization header: {}", authHeader);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String jwt = authHeader.substring(7);
            log.debug("JWT extraído (longitud: {})", jwt.length());
            return jwt;
        }
        log.warn("No se encontró JWT en el header Authorization");
        return "";
    }

}
