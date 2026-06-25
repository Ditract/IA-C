package com.sanez.app.chat;

import com.sanez.app.acl.api.dto.EstadisticasResponse;
import com.sanez.app.acl.api.dto.NotaDto;
import com.sanez.app.acl.api.dto.PerfilDto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

record ProactiveInsightContext(
        String nombreUsuario,
        long totalNotas,
        long totalFavoritas,
        long notasUltimos7Dias,
        long notasRecientesSinCategoria,
        String categoriaDominante,
        List<NotaHighlight> notasRecientes,
        List<String> alertas
) {

    record NotaHighlight(String titulo, String categoria, LocalDateTime createdAt) {
    }

    static ProactiveInsightContext build(
            PerfilDto perfil,
            EstadisticasResponse estadisticas,
            List<NotaDto> recientes
    ) {
        String nombre = perfil != null && perfil.nombre() != null && !perfil.nombre().isBlank()
                ? perfil.nombre()
                : "Usuario";

        long totalNotas = estadisticas != null ? estadisticas.getTotalNotas() : 0;
        long totalFavoritas = estadisticas != null ? estadisticas.getTotalFavoritas() : 0;

        LocalDateTime hace7Dias = LocalDateTime.now().minusDays(7);
        List<NotaDto> recientesSeguras = recientes != null ? recientes : List.of();

        long notasUltimos7Dias = recientesSeguras.stream()
                .filter(n -> n.createdAt() != null && n.createdAt().isAfter(hace7Dias))
                .count();

        long notasRecientesSinCategoria = recientesSeguras.stream()
                .filter(n -> n.categoria() == null || n.categoria().isBlank())
                .count();

        String categoriaDominante = resolverCategoriaDominante(estadisticas);

        List<NotaHighlight> highlights = recientesSeguras.stream()
                .limit(5)
                .map(n -> new NotaHighlight(n.titulo(), n.categoria(), n.createdAt()))
                .toList();

        List<String> alertas = new ArrayList<>();
        if (totalNotas == 0) {
            alertas.add("El usuario no tiene notas todavía");
        }
        if (notasRecientesSinCategoria > 0) {
            alertas.add(notasRecientesSinCategoria + " notas recientes sin categoría");
        }
        if (totalNotas >= 5 && totalFavoritas == 0) {
            alertas.add("Tiene " + totalNotas + " notas pero ninguna marcada como favorita");
        }
        if (categoriaDominante != null && totalNotas >= 5) {
            long countDominante = estadisticas.getNotasPorCategoria().getOrDefault(categoriaDominante, 0L);
            if (countDominante * 100 / totalNotas >= 70) {
                alertas.add("Más del 70% de las notas están en la categoría " + categoriaDominante);
            }
        }
        if (notasUltimos7Dias == 0 && totalNotas > 0) {
            alertas.add("No ha creado notas en los últimos 7 días");
        }

        return new ProactiveInsightContext(
                nombre,
                totalNotas,
                totalFavoritas,
                notasUltimos7Dias,
                notasRecientesSinCategoria,
                categoriaDominante,
                highlights,
                alertas
        );
    }

    private static String resolverCategoriaDominante(EstadisticasResponse estadisticas) {
        if (estadisticas == null || estadisticas.getNotasPorCategoria() == null
                || estadisticas.getNotasPorCategoria().isEmpty()) {
            return null;
        }
        return estadisticas.getNotasPorCategoria().entrySet().stream()
                .max(Comparator.comparingLong(Map.Entry::getValue))
                .map(Map.Entry::getKey)
                .orElse(null);
    }

    String toPromptContext() {
        StringBuilder sb = new StringBuilder();
        sb.append("Nombre del usuario: ").append(nombreUsuario).append('\n');
        sb.append("Total de notas: ").append(totalNotas).append('\n');
        sb.append("Total favoritas: ").append(totalFavoritas).append('\n');
        sb.append("IMPORTANTE: Total favoritas = ").append(totalFavoritas)
                .append(" (usar exactamente este número)\n");
        sb.append("Notas creadas en los últimos 7 días: ").append(notasUltimos7Dias).append('\n');
        sb.append("Notas recientes sin categoría: ").append(notasRecientesSinCategoria).append('\n');
        if (categoriaDominante != null) {
            sb.append("Categoría más usada: ").append(categoriaDominante).append('\n');
        }
        if (!notasRecientes.isEmpty()) {
            sb.append("Notas recientes destacadas:\n");
            for (NotaHighlight nota : notasRecientes) {
                sb.append("- ").append(nota.titulo());
                if (nota.categoria() != null && !nota.categoria().isBlank()) {
                    sb.append(" (").append(nota.categoria()).append(')');
                }
                if (nota.createdAt() != null) {
                    sb.append(" — ").append(nota.createdAt().toLocalDate());
                }
                sb.append('\n');
            }
        }
        if (!alertas.isEmpty()) {
            sb.append("Alertas detectadas:\n");
            alertas.forEach(alerta -> sb.append("- ").append(alerta).append('\n'));
        }
        return sb.toString();
    }

}
