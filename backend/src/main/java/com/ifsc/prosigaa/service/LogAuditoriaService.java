package com.ifsc.prosigaa.service;

import com.ifsc.prosigaa.model.LogAuditoria;
import com.ifsc.prosigaa.repository.LogAuditoriaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class LogAuditoriaService {
    private final LogAuditoriaRepository repository;

    public LogAuditoriaService(LogAuditoriaRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrar(String usuario, String ip, String userAgent, String metodo, String endpoint, int status) {
        repository.save(new LogAuditoria(usuario, ip, userAgent, metodo, endpoint, status, LocalDateTime.now()));
    }

    @Transactional(readOnly = true)
    public List<LogAuditoria> buscar(String usuario, String endpoint, Integer status) {
        return repository.buscar(vazioParaNulo(usuario), vazioParaNulo(endpoint), status);
    }

    private String vazioParaNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
