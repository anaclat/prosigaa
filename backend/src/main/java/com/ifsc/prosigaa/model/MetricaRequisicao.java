package com.ifsc.prosigaa.model;

import jakarta.persistence.*;
import lombok.Getter;
import org.hibernate.annotations.BatchSize;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Entity
public class MetricaRequisicao {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String endpoint;
    private Long tempoRespostaMs;
    private Integer status;
    private LocalDateTime dataHora;


    protected MetricaRequisicao() {
    }

    public MetricaRequisicao(String endpoint, Long tempoRespostaMs, Integer status, LocalDateTime dataHora) {
        this.endpoint = endpoint;
        this.tempoRespostaMs = tempoRespostaMs;
        this.status = status;
        this.dataHora = dataHora;
    }

}
