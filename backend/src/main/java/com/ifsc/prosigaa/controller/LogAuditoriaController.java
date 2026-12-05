package com.ifsc.prosigaa.controller;

import com.ifsc.prosigaa.model.LogAuditoria;
import com.ifsc.prosigaa.service.LogAuditoriaService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/auditoria")
public class LogAuditoriaController {
    private final LogAuditoriaService service;

    public LogAuditoriaController(LogAuditoriaService service) {
        this.service = service;
    }

    @GetMapping
    public List<LogAuditoria> listar(@RequestParam(required = false) String usuario,
                                     @RequestParam(required = false) String endpoint,
                                     @RequestParam(required = false) Integer status) {
        return service.buscar(usuario, endpoint, status);
    }
}
