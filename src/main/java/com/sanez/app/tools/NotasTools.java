package com.sanez.app.tools;

import com.sanez.app.acl.api.NotasAclService;
import com.sanez.app.acl.api.dto.EstadisticasResponse;
import com.sanez.app.acl.api.dto.NotaDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
public class NotasTools {

    private final NotasAclService aclService;

    public NotasTools(NotasAclService aclService) {
        this.aclService = aclService;
    }

    @Tool(description = """
            Busca notas por palabra clave en título o contenido.
            Úsalo cuando el usuario pregunte por notas sobre un tema específico.
            """)
    public List<NotaDto> buscarNotas(
            @ToolParam(description = "Palabra clave a buscar") String keyword,
            ToolContext toolContext
    ) {
        try {
            String jwt = (String) toolContext.getContext().get("jwt");
            log.debug("buscarNotas - JWT recibido (longitud: {})", jwt != null ? jwt.length() : "null");
            return aclService.buscarNotas(keyword, jwt);
        } catch (Exception e) {
            log.error("Error buscando notas: {}", e.getMessage());
            return List.of();
        }
    }

    @Tool(description = """
            Obtiene las notas más recientes del usuario.
            Úsalo cuando el usuario pregunte qué anotó recientemente o esta semana.
            """)
    public List<NotaDto> obtenerNotasRecientes(
            @ToolParam(description = "Cantidad de notas a retornar como número entero (máximo 50, por defecto 10)")
            String limit,
            ToolContext toolContext
    ) {
        try {
            String jwt = (String) toolContext.getContext().get("jwt");
            return aclService.obtenerNotasRecientes(parseLimit(limit), jwt);
        } catch (Exception e) {
            log.error("Error obteniendo notas recientes: {}", e.getMessage());
            return List.of();
        }
    }

    private int parseLimit(String limit) {
        if (limit == null || limit.isBlank()) {
            return 10;
        }
        try {
            int parsed = Integer.parseInt(limit.trim());
            return Math.max(1, Math.min(50, parsed));
        } catch (NumberFormatException e) {
            log.warn("Valor inválido para limit '{}', usando default 10", limit);
            return 10;
        }
    }

    @Tool(description = """
            Obtiene notas filtradas por categoría.
            Categorías disponibles: TRABAJO, PERSONAL, IDEAS, REUNIONES, TAREAS.
            Úsalo cuando el usuario pregunte por notas de una categoría específica.
            """)
    public List<NotaDto> obtenerNotasPorCategoria(
            @ToolParam(description = "Categoría: TRABAJO, PERSONAL, IDEAS, REUNIONES o TAREAS")
            String categoria,
            ToolContext toolContext
    ) {
        try {
            String jwt = (String) toolContext.getContext().get("jwt");
            return aclService.obtenerNotasPorCategoria(categoria, jwt);
        } catch (Exception e) {
            log.error("Error obteniendo notas por categoría: {}", e.getMessage());
            return List.of();
        }
    }

    @Tool(description = """
            Obtiene estadísticas de las notas del usuario: total de notas, total de favoritas (totalFavoritas),
            desglose por categoría, fecha de la nota más reciente y más antigua.
            Úsalo cuando el usuario pregunte cuántas notas tiene, cuántas favoritas tiene o cómo están distribuidas.
            Usa el valor exacto de totalFavoritas devuelto por la herramienta.
            """)
    public EstadisticasResponse obtenerEstadisticas(ToolContext toolContext) {
        try {
            String jwt = (String) toolContext.getContext().get("jwt");
            log.debug("obtenerEstadisticas - JWT recibido (longitud: {})", jwt != null ? jwt.length() : "null");
            return aclService.obtenerEstadisticas(jwt);
        } catch (Exception e) {
            log.error("Error obteniendo estadísticas: {}", e.getMessage());
            return null;
        }
    }

    @Tool(description = """
            Obtiene las notas marcadas como favoritas por el usuario.
            Úsalo cuando el usuario pregunte por sus notas favoritas, cuántas favoritas tiene o notas importantes.
            El número de favoritas es el tamaño de la lista retornada; usa ese conteo exacto.
            """)
    public List<NotaDto> obtenerNotasFavoritas(ToolContext toolContext) {
        try {
            String jwt = (String) toolContext.getContext().get("jwt");
            log.debug("obtenerNotasFavoritas - JWT recibido (longitud: {})", jwt != null ? jwt.length() : "null");
            return aclService.obtenerNotasFavoritas(jwt);
        } catch (Exception e) {
            log.error("Error obteniendo notas favoritas: {}", e.getMessage());
            return List.of();
        }
    }

    @Tool(description = """
            Obtiene todas las notas del usuario sin filtros.
            Úsalo cuando el usuario pida ver todas sus notas o un listado general.
            """)
    public List<NotaDto> obtenerTodasLasNotas(ToolContext toolContext) {
        try {
            String jwt = (String) toolContext.getContext().get("jwt");
            log.debug("obtenerTodasLasNotas - JWT recibido (longitud: {})", jwt != null ? jwt.length() : "null");
            return aclService.obtenerTodasLasNotas(jwt);
        } catch (Exception e) {
            log.error("Error obteniendo todas las notas: {}", e.getMessage());
            return List.of();
        }
    }

}
