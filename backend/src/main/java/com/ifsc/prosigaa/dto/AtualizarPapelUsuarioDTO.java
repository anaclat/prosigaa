package com.ifsc.prosigaa.dto;

import com.ifsc.prosigaa.enums.TipoUsuario;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Payload administrativo para alterar o papel de um usuário.")
public record AtualizarPapelUsuarioDTO(TipoUsuario tipo) {
}
