package com.ifsc.prosigaa.security;

import com.ifsc.prosigaa.config.LogAuditoriaFilter;
import com.ifsc.prosigaa.enums.TipoUsuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import com.ifsc.prosigaa.service.BloqueioUsuarioService;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final BloqueioUsuarioService bloqueioUsuarioService;

    public JwtAuthenticationFilter(JwtService jwtService, BloqueioUsuarioService bloqueioUsuarioService) {
        this.jwtService = jwtService;
        this.bloqueioUsuarioService = bloqueioUsuarioService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            try {
                Claims claims = jwtService.validarToken(header.substring(7));
                Long userId = claims.get("id", Long.class);
                String email = claims.getSubject();
                String role = claims.get("role", String.class);
                if (userId == null || email == null || !roleValida(role)) {
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Token inválido.");
                    return;
                }

                JwtPrincipal principal = new JwtPrincipal(userId, email, role);
                var authentication = new UsernamePasswordAuthenticationToken(
                        principal, null, List.of(new SimpleGrantedAuthority(role)));
                SecurityContextHolder.getContext().setAuthentication(authentication);
                request.setAttribute(LogAuditoriaFilter.AUDIT_USER_ATTR, email);

                if (bloqueioUsuarioService.estaBloqueado(userId)) {
                    SecurityContextHolder.clearContext(); // Limpa a autenticação antes de barrar
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN); // 403 Forbidden
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"erro\": \"Acesso bloqueado pelo administrador.\"}");
                    return; // Impede que a requisição chegue no Controller
                }
            } catch (JwtException | IllegalArgumentException exception) {
                SecurityContextHolder.clearContext();
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Token inválido ou expirado.");
                return;
            }
        } else {
            Authentication existing = SecurityContextHolder.getContext().getAuthentication();
            if (existing != null && existing.isAuthenticated()
                    && !(existing instanceof AnonymousAuthenticationToken)) {
                Object principal = existing.getPrincipal();
                String email = principal instanceof JwtPrincipal jwtPrincipal
                        ? jwtPrincipal.email()
                        : existing.getName();
                if (email != null && !email.isBlank()) {
                    request.setAttribute(LogAuditoriaFilter.AUDIT_USER_ATTR, email);
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean roleValida(String role) {
        return role != null && List.of(TipoUsuario.values()).stream()
                .anyMatch(tipo -> role.equals("ROLE_" + tipo.name()));
    }
}
