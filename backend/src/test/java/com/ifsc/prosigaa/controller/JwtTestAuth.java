package com.ifsc.prosigaa.controller;

import com.ifsc.prosigaa.security.JwtPrincipal;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

public final class JwtTestAuth {
    private JwtTestAuth() {
    }

    public static RequestPostProcessor user(Long id, String role) {
        var principal = new JwtPrincipal(id, "teste@ifsc.edu.br", "ROLE_" + role);
        var authentication = new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        return authentication(authentication);
    }
}
