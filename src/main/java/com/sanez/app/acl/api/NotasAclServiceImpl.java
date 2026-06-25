package com.sanez.app.acl.api;

import com.sanez.app.acl.api.dto.EstadisticasResponse;
import com.sanez.app.acl.api.dto.NotaDto;
import com.sanez.app.acl.api.dto.PerfilDto;
import com.sanez.app.acl.notas.NotasAclClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class NotasAclServiceImpl implements NotasAclService {

    private final NotasAclClient aclClient;

    public NotasAclServiceImpl(NotasAclClient aclClient) {
        this.aclClient = aclClient;
    }

    @Override
    public List<NotaDto> obtenerTodasLasNotas(String jwt) {
        return aclClient.obtenerTodasLasNotas(jwt);
    }

    @Override
    public List<NotaDto> buscarNotas(String keyword, String jwt) {
        return aclClient.buscarNotas(keyword, jwt);
    }

    @Override
    public List<NotaDto> obtenerNotasRecientes(int limit, String jwt) {
        return aclClient.obtenerNotasRecientes(limit, jwt);
    }

    @Override
    public List<NotaDto> obtenerNotasPorCategoria(String categoria, String jwt) {
        return aclClient.obtenerNotasPorCategoria(categoria, jwt);
    }

    @Override
    public EstadisticasResponse obtenerEstadisticas(String jwt) {
        return aclClient.obtenerEstadisticas(jwt);
    }

    @Override
    public List<NotaDto> obtenerNotasFavoritas(String jwt) {
        return aclClient.obtenerNotasFavoritas(jwt);
    }

    @Override
    public PerfilDto obtenerPerfil(String jwt) {
        return aclClient.obtenerPerfil(jwt);
    }

    @Override
    public Optional<NotaDto> obtenerNotaPorId(Long id, String jwt) {
        return aclClient.obtenerNotaPorId(id, jwt);
    }

}
