package com.ifsc.prosigaa.repository;

import com.ifsc.prosigaa.model.Fase;
import com.ifsc.prosigaa.model.MetricaRequisicao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MetricaRequisicaoRepository extends JpaRepository<MetricaRequisicao, Long> {
    Optional<MetricaRequisicao> findById(Long id);
    List<MetricaRequisicao> findAllByOrderByIdAsc();
    List<MetricaRequisicao> findAllByOrderByIdDesc();
}
