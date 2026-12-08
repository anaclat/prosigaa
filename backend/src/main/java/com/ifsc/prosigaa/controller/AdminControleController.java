package com.ifsc.prosigaa.controller;

import com.ifsc.prosigaa.config.RateLimitInterceptor;
import com.ifsc.prosigaa.service.BloqueioUsuarioService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/usuarios")
public class AdminControleController {

    private final BloqueioUsuarioService bloqueioService;
    private final RateLimitInterceptor rateLimitInterceptor;

    public AdminControleController(BloqueioUsuarioService bloqueioService,
                                   RateLimitInterceptor rateLimitInterceptor) {
        this.bloqueioService = bloqueioService;
        this.rateLimitInterceptor = rateLimitInterceptor;
    }

    // 1. Bloquear ou liberar usuário: POST /usuarios/{id}/acesso com {"valor": false}
    @PostMapping("/{id}/acesso")
    public ResponseEntity<Map<String, Object>> alterarAcesso(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body) {
        
        Boolean valor = body.get("valor");
        if (valor == null) {
            return ResponseEntity.badRequest().body(Map.of("erro", "O campo 'valor' (true/false) é obrigatório."));
        }

        bloqueioService.alterarAcesso(id, valor);
        return ResponseEntity.ok(Map.of(
                "usuarioId", id,
                "acessoLiberado", valor
        ));
    }

    // 2. Resetar limitador de taxa: DELETE /usuarios/{id}/limitador
    @DeleteMapping("/{id}/limitador")
    public ResponseEntity<Void> resetarLimitador(@PathVariable Long id) {
        rateLimitInterceptor.resetarPorUsuario(id);
        return ResponseEntity.noContent().build(); // Retorna 204 No Content
    }
}