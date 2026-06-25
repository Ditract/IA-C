package com.sanez.app.acl.notas;

import com.sanez.app.acl.api.dto.EstadisticasResponse;
import com.sanez.app.acl.api.dto.NotaDto;
import com.sanez.app.acl.api.dto.PerfilDto;
import com.sanez.app.acl.mapper.NotaMapper;
import com.sanez.app.acl.notas.dto.NotaResponse;
import com.sanez.app.acl.notas.dto.PerfilResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Optional;

@Slf4j
@Component
public class NotasAclClient {

    private final RestClient restClient;

    public NotasAclClient(RestClient notasRestClient) {
        this.restClient = notasRestClient;
    }

    public List<NotaDto> obtenerTodasLasNotas(String jwt) {
        log.debug("Obteniendo todas las notas");
        log.debug("JWT recibido (longitud: {})", jwt != null ? jwt.length() : "null");
        List<NotaResponse> responses = restClient.get()
                .uri("/api/notas")
                .headers(h -> {
                    h.setBearerAuth(jwt);
                    log.debug("Authorization header enviado: Bearer {}", jwt != null ? jwt.substring(0, Math.min(20, jwt.length())) + "..." : "null");
                })
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return NotaMapper.toDtoList(responses);
    }

    public List<NotaDto> buscarNotas(String keyword, String jwt) {
        log.debug("Buscando notas con keyword: {}", keyword);
        log.debug("JWT recibido (longitud: {})", jwt != null ? jwt.length() : "null");
        List<NotaResponse> responses = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/notas/buscar")
                        .queryParam("q", keyword)
                        .build())
                .headers(h -> {
                    h.setBearerAuth(jwt);
                    log.debug("Authorization header enviado: Bearer {}", jwt != null ? jwt.substring(0, Math.min(20, jwt.length())) + "..." : "null");
                })
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return NotaMapper.toDtoList(responses);
    }

    public List<NotaDto> obtenerNotasRecientes(int limit, String jwt) {
        log.debug("Obteniendo {} notas recientes", limit);
        log.debug("JWT recibido (longitud: {})", jwt != null ? jwt.length() : "null");
        List<NotaResponse> responses = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/notas/recientes")
                        .queryParam("limit", limit)
                        .build())
                .headers(h -> {
                    h.setBearerAuth(jwt);
                    log.debug("Authorization header enviado: Bearer {}", jwt != null ? jwt.substring(0, Math.min(20, jwt.length())) + "..." : "null");
                })
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return NotaMapper.toDtoList(responses);
    }

    public List<NotaDto> obtenerNotasPorCategoria(String categoria, String jwt) {
        log.debug("Obteniendo notas por categoria: {}", categoria);
        log.debug("JWT recibido (longitud: {})", jwt != null ? jwt.length() : "null");
        List<NotaResponse> responses = restClient.get()
                .uri("/api/notas/categoria/{categoria}", categoria)
                .headers(h -> {
                    h.setBearerAuth(jwt);
                    log.debug("Authorization header enviado: Bearer {}", jwt != null ? jwt.substring(0, Math.min(20, jwt.length())) + "..." : "null");
                })
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return NotaMapper.toDtoList(responses);
    }

    public EstadisticasResponse obtenerEstadisticas(String jwt) {
        log.debug("Obteniendo estadisticas de notas");
        log.debug("JWT recibido (longitud: {})", jwt != null ? jwt.length() : "null");
        return restClient.get()
                .uri("/api/notas/estadisticas")
                .headers(h -> {
                    h.setBearerAuth(jwt);
                    log.debug("Authorization header enviado: Bearer {}", jwt != null ? jwt.substring(0, Math.min(20, jwt.length())) + "..." : "null");
                })
                .retrieve()
                .body(EstadisticasResponse.class);
    }

    public List<NotaDto> obtenerNotasFavoritas(String jwt) {
        log.debug("Obteniendo notas favoritas");
        log.debug("JWT recibido (longitud: {})", jwt != null ? jwt.length() : "null");
        List<NotaResponse> responses = restClient.get()
                .uri("/api/notas/favoritas")
                .headers(h -> {
                    h.setBearerAuth(jwt);
                    log.debug("Authorization header enviado: Bearer {}", jwt != null ? jwt.substring(0, Math.min(20, jwt.length())) + "..." : "null");
                })
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
        return NotaMapper.toDtoList(responses);
    }

    public PerfilDto obtenerPerfil(String jwt) {
        log.debug("Obteniendo perfil del usuario");
        PerfilResponse response = restClient.get()
                .uri("/api/perfiles/mi-perfil")
                .headers(h -> h.setBearerAuth(jwt))
                .retrieve()
                .body(PerfilResponse.class);
        if (response == null) {
            return new PerfilDto(null, null, List.of());
        }
        return new PerfilDto(response.getId(), response.getNombre(), response.getNotasFavoritas());
    }

    public Optional<NotaDto> obtenerNotaPorId(Long id, String jwt) {
        log.debug("Obteniendo nota por id: {}", id);
        return obtenerTodasLasNotas(jwt).stream()
                .filter(nota -> nota.id().equals(id))
                .findFirst();
    }

}
