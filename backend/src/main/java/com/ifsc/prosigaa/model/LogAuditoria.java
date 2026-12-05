package com.ifsc.prosigaa.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
public class LogAuditoria {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String usuarioEmailOuAnonimo;

    private String ip;
    @Column(length = 1000)
    private String userAgent;
    private String metodoHttp;
    @Column(length = 1000)
    private String endpoint;
    private int statusHttp;
    private LocalDateTime dataHora;

    protected LogAuditoria() {
    }

    public LogAuditoria(String usuarioEmailOuAnonimo, String ip, String userAgent,
                        String metodoHttp, String endpoint, int statusHttp, LocalDateTime dataHora) {
        this.usuarioEmailOuAnonimo = usuarioEmailOuAnonimo;
        this.ip = ip;
        this.userAgent = userAgent;
        this.metodoHttp = metodoHttp;
        this.endpoint = endpoint;
        this.statusHttp = statusHttp;
        this.dataHora = dataHora;
    }

    public Long getId() { return id; }
    public String getUsuarioEmailOuAnonimo() { return usuarioEmailOuAnonimo; }
    public String getIp() { return ip; }
    public String getUserAgent() { return userAgent; }
    public String getMetodoHttp() { return metodoHttp; }
    public String getEndpoint() { return endpoint; }
    public int getStatusHttp() { return statusHttp; }
    public LocalDateTime getDataHora() { return dataHora; }
}
