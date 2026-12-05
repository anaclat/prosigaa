package com.ifsc.prosigaa.dto;

import java.util.Set;

public record GrupoUsuarioRequest(String nome, String descricao, Set<Long> usuariosIds) {
}
