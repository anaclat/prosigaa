package com.ifsc.prosigaa.service;

import org.springframework.stereotype.Service;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BloqueioUsuarioService {

    // ConcurrentHashMap.newKeySet() evita erros se duas requisições acessarem ao mesmo tempo
    private final Set<Long> usuariosBloqueados = ConcurrentHashMap.newKeySet();

    public void alterarAcesso(Long usuarioId, boolean liberar) {
        if (liberar) {
            usuariosBloqueados.remove(usuarioId); // Libera o acesso
        } else {
            usuariosBloqueados.add(usuarioId);    // Bloqueia o acesso
        }
    }

    public boolean estaBloqueado(Long usuarioId) {
        return usuariosBloqueados.contains(usuarioId);
    }
}