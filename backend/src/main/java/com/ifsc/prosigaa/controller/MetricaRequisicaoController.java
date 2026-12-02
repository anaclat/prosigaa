package com.ifsc.prosigaa.controller;

import com.ifsc.prosigaa.dto.ApiErrorDTO;
import com.ifsc.prosigaa.dto.MetricasRequisicoesDTO;
import com.ifsc.prosigaa.service.MetricaRequisicaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/metricas")
@Tag(name = "Métricas de Requisição")
public class MetricaRequisicaoController {
    private final MetricaRequisicaoService service;

    public MetricaRequisicaoController(MetricaRequisicaoService s) {
        this.service = s;
    }

    @GetMapping
    // GET é seguro (não altera o recurso) e idempotente: repetir a consulta mantém o estado.
    // Filtros via Query Parameters (@RequestParam) mantêm a semântica RESTful sobre a coleção /metricas.
    @Operation(summary = "Listar Métricas de Requisição com filtros opcionais")
    @ApiResponse(responseCode = "200", description = "Lista de métricas")
    @ApiResponse(responseCode = "400", description = "Parâmetros de filtro inválidos", content = @Content(schema = @Schema(implementation = ApiErrorDTO.class)))
    @ApiResponse(responseCode = "500", description = "Erro interno", content = @Content(schema = @Schema(implementation = ApiErrorDTO.class)))
    public MetricasRequisicoesDTO listar(
            @Parameter(description = "Ex: GET /postagem")
            @RequestParam(required = false) String endpoint,

            @Parameter(description = "Código HTTP (ex: 200, 400)")
            @RequestParam(required = false) Integer status,

            @Parameter(description = "Data/hora inicial (ISO-8601: 2026-12-02T00:00:00)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,

            @Parameter(description = "Data/hora final (ISO-8601: 2026-12-02T23:59:59)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fim
    ) {
        return service.listar(endpoint, status, inicio, fim);
    }
}