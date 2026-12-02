package com.ifsc.prosigaa.dto;


import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "Coleção de métricas de requisição.")
public record MetricasRequisicoesDTO(List<MetricaRequisicaoDTO> metricas) {
}
