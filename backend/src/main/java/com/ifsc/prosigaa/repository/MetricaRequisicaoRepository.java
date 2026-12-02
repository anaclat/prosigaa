package com.ifsc.prosigaa.repository;

import com.ifsc.prosigaa.model.Fase;
import com.ifsc.prosigaa.model.MetricaRequisicao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MetricaRequisicaoRepository extends JpaRepository<MetricaRequisicao, Long> {

    @Query("""
        SELECT m FROM MetricaRequisicao m
        WHERE (:endpoint IS NULL OR m.endpoint = :endpoint)
          AND (:status IS NULL OR m.status = :status)
          AND (:inicio IS NULL OR m.dataHora >= :inicio)
          AND (:fim IS NULL OR m.dataHora <= :fim)
        ORDER BY m.id ASC
    """)
    List<MetricaRequisicao> buscarComFiltros(
            @Param("endpoint") String endpoint,
            @Param("status") Integer status,
            @Param("inicio") LocalDateTime inicio,
            @Param("fim") LocalDateTime fim
    );
}
