package com.ifsc.prosigaa.service;

import com.ifsc.prosigaa.dto.FaseDTO;
import com.ifsc.prosigaa.dto.MateriaDTO;
import com.ifsc.prosigaa.dto.MetricaRequisicaoDTO;
import com.ifsc.prosigaa.dto.MetricasRequisicoesDTO;
import com.ifsc.prosigaa.model.MetricaRequisicao;
import com.ifsc.prosigaa.repository.FaseRepository;
import com.ifsc.prosigaa.repository.MetricaRequisicaoRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class MetricaRequisicaoService {

    private final MetricaRequisicaoRepository metricaRequisicaoRepository;

    public MetricaRequisicaoService(MetricaRequisicaoRepository metricaRequisicaoRepository) {
        this.metricaRequisicaoRepository = metricaRequisicaoRepository;
    }

    public void cadastrar(String endpoint, Long tempoRespostaMs, Integer status, java.time.LocalDateTime dataHora) {
        // Implementação do método para salvar a métrica de requisição
        MetricaRequisicao metrica = new MetricaRequisicao(endpoint, tempoRespostaMs, status, dataHora);
        metricaRequisicaoRepository.save(metrica);
    }
    public MetricasRequisicoesDTO listar(String endpoint, Integer status, LocalDateTime inicio, LocalDateTime fim) {
        List<MetricaRequisicaoDTO> a = metricaRequisicaoRepository
                .buscarComFiltros(endpoint, status, inicio, fim)
                .stream()
                .map(m -> new MetricaRequisicaoDTO(
                        m.getId(),
                        m.getEndpoint(),
                        m.getStatus(),
                        m.getTempoRespostaMs(),
                        m.getDataHora()
                ))
                .toList();
        return new MetricasRequisicoesDTO(a);
    }
}