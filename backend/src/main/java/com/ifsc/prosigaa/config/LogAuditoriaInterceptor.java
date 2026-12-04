package com.ifsc.prosigaa.config;

import com.ifsc.prosigaa.security.JwtPrincipal;
import com.ifsc.prosigaa.service.LogAuditoriaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.web.servlet.HandlerInterceptor;

public class LogAuditoriaInterceptor implements HandlerInterceptor {
    private final LogAuditoriaService service;

    public LogAuditoriaInterceptor(LogAuditoriaService service) {
        this.service = service;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String usuario = "anonimo";
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            Object principal = authentication.getPrincipal();
            usuario = principal instanceof JwtPrincipal jwtPrincipal
                    ? jwtPrincipal.email()
                    : authentication.getName();
        }
        service.registrar(usuario, request.getRemoteAddr(), request.getHeader("User-Agent"),
                request.getMethod(), request.getRequestURI(), response.getStatus());
    }
}
