package com.ifsc.prosigaa.config;

import com.ifsc.prosigaa.security.JwtPrincipal;
import com.ifsc.prosigaa.service.LogAuditoriaService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Filtro Servlet de auditoria que envolve toda a requisição HTTP, registrando inclusive
 * respostas encerradas pela camada de segurança (401/403) e pelo limitador de taxa (429).
 */
public class LogAuditoriaFilter extends OncePerRequestFilter {
    public static final String AUDIT_USER_ATTR = "prosigaa.audit.user";
    private static final Logger LOGGER = Logger.getLogger(LogAuditoriaFilter.class.getName());

    private final LogAuditoriaService service;

    public LogAuditoriaFilter(LogAuditoriaService service) {
        this.service = service;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            filterChain.doFilter(request, response);
        } finally {
            String usuario = resolverUsuario(request);
            try {
                service.registrar(
                        usuario,
                        request.getRemoteAddr(),
                        request.getHeader("User-Agent"),
                        request.getMethod(),
                        request.getRequestURI(),
                        response.getStatus()
                );
            } catch (RuntimeException ex) {
                LOGGER.log(Level.WARNING, "Falha ao persistir log de auditoria para " + request.getRequestURI(), ex);
            }
        }
    }

    private String resolverUsuario(HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            Object principal = authentication.getPrincipal();
            if (principal instanceof JwtPrincipal jwtPrincipal && jwtPrincipal.email() != null) {
                return jwtPrincipal.email();
            }
            if (authentication.getName() != null && !authentication.getName().isBlank()) {
                return authentication.getName();
            }
        }

        Object attr = request.getAttribute(AUDIT_USER_ATTR);
        if (attr instanceof String email && !email.isBlank()) {
            return email;
        }
        return "anonimo";
    }
}
