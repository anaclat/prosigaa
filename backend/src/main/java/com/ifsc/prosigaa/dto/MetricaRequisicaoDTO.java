package com.ifsc.prosigaa.dto;


import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "Representação de métrica de requisição.")
public record MetricaRequisicaoDTO(Long id, String endpoint, int status, Long tempoRespostaMs, LocalDateTime dataHora) {
}
