package com.sanez.app.acl.notas.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class PerfilResponse {

    private Long id;
    private String nombre;
    private List<Long> notasFavoritas;

}
