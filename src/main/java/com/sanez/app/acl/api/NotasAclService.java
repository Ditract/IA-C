package com.sanez.app.acl.api;

import com.sanez.app.acl.api.dto.EstadisticasResponse;
import com.sanez.app.acl.api.dto.NotaDto;
import com.sanez.app.acl.api.dto.PerfilDto;

import java.util.List;
import java.util.Optional;

public interface NotasAclService {

    List<NotaDto> obtenerTodasLasNotas(String jwt);

    List<NotaDto> buscarNotas(String keyword, String jwt);

    List<NotaDto> obtenerNotasRecientes(int limit, String jwt);

    List<NotaDto> obtenerNotasPorCategoria(String categoria, String jwt);

    EstadisticasResponse obtenerEstadisticas(String jwt);

    List<NotaDto> obtenerNotasFavoritas(String jwt);

    PerfilDto obtenerPerfil(String jwt);

    Optional<NotaDto> obtenerNotaPorId(Long id, String jwt);

}
