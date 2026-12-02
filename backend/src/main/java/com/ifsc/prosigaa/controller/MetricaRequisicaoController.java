package com.ifsc.prosigaa.controller;

import com.ifsc.prosigaa.dto.ApiErrorDTO;
import com.ifsc.prosigaa.dto.FasesDTO;
import com.ifsc.prosigaa.dto.MetricasRequisicoesDTO;
import com.ifsc.prosigaa.service.MateriaService;
import com.ifsc.prosigaa.service.MetricaRequisicaoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/metricas")
@Tag(name = "Métricas de Requisição")
public class MetricaRequisicaoController {
    private final MetricaRequisicaoService service;

    public MetricaRequisicaoController(MetricaRequisicaoService s) {
        service = s;
    }


    @GetMapping
    // GET é seguro (não altera o recurso) e idempotente: repetir a consulta mantém o estado.
    // A resposta é uma representação JSON; não há links HATEOAS nesta versão.
    @Operation(summary = "Listar Métricas de Requisição")
    @ApiResponse(responseCode = "200", description = "Lista de métricas")
    @ApiResponse(responseCode = "500", description = "Erro interno", content = @Content(schema = @Schema(implementation = ApiErrorDTO.class)))
    public MetricasRequisicoesDTO listar() {
        return service.listar();
    }
}
