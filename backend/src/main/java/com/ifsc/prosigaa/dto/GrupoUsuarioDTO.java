package com.ifsc.prosigaa.dto;

import java.util.Set;

public record GrupoUsuarioDTO(Long id, String nome, String descricao, Set<Long> usuariosIds) {
}
