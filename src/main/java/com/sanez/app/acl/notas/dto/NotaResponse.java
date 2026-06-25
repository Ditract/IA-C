package com.sanez.app.acl.notas.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class NotaResponse {

    private Long id;
    private String titulo;
    private String contenido;
    private Long usuarioId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String categoria;

}
