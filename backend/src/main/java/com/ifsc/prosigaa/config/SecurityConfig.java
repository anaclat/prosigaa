package com.ifsc.prosigaa.config;

import com.ifsc.prosigaa.dto.UsuarioDTO;
import com.ifsc.prosigaa.security.HttpCookieOAuth2AuthorizationRequestRepository;
import com.ifsc.prosigaa.security.JwtAuthenticationFilter;
import com.ifsc.prosigaa.service.UsuarioService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            UsuarioService usuarioService,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            ObjectProvider<ClientRegistrationRepository> registrations,
            @Value("${app.oauth2.success-url:http://localhost:5173/oauth2/callback}") String successUrl,
            @Value("${app.jwt.secret:prosigaa-development-only-secret-change-before-deploy-32-bytes}") String jwtSecret
    ) throws Exception {
        http
                // A API é 100% stateless com JWT; o handshake OAuth2 armazena o state em cookie HttpOnly assinado.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/usuarios/*/acesso").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/usuarios/*/limitador").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/usuario", "/usuarios", "/usuario/login", "/usuarios/login",
                                "/usuario/cadastro", "/usuarios/cadastro").permitAll()
                        .requestMatchers("/oauth2/**", "/login/**", "/ws/**", "/swagger-ui/**", "/swagger-ui.html",
                                "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/postagem", "/postagem/**", "/postagens", "/postagens/**",
                                "/fase", "/fase/**", "/fases", "/fases/**", "/materia", "/materia/**",
                                "/materias", "/materias/**").permitAll()
                        .requestMatchers("/auditoria/**", "/grupos/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/usuario/*/papel", "/usuarios/*/papel").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/usuario/*/papel", "/usuarios/*/papel").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/fase", "/fase/**", "/fases", "/fases/**",
                                "/materia", "/materia/**", "/materias", "/materias/**")
                                .hasAnyRole("PROFESSOR", "ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/fase", "/fase/**", "/fases", "/fases/**",
                                "/materia", "/materia/**", "/materias", "/materias/**")
                                .hasAnyRole("PROFESSOR", "ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/fase", "/fase/**", "/fases", "/fases/**",
                                "/materia", "/materia/**", "/materias", "/materias/**")
                                .hasAnyRole("PROFESSOR", "ADMIN")
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) ->
                                response.sendError(401, "Autenticação necessária."))
                        .accessDeniedHandler((request, response, exception) ->
                                response.sendError(403, "Acesso não autorizado.")));

        // Sem credenciais configuradas, o backend continua iniciando normalmente e a API
        // tradicional permanece disponível; o fluxo OAuth é habilitado ao configurar Google.
        if (registrations.getIfAvailable() != null) {
            var cookieAuthRequestRepository = new HttpCookieOAuth2AuthorizationRequestRepository(jwtSecret);
            http.oauth2Login(oauth -> oauth
                    .authorizationEndpoint(endpoint -> endpoint
                            .authorizationRequestRepository(cookieAuthRequestRepository))
                    .failureHandler((request, response, exception) ->
                            response.sendRedirect(appendQuery(successUrl, "error", "oauth2_falha")))
                    .successHandler((request, response, authentication) -> {
                        var attributes = ((org.springframework.security.oauth2.core.user.OAuth2User)
                                authentication.getPrincipal()).getAttributes();
                        String email = stringAttribute(attributes, "email");
                        String subject = stringAttribute(attributes, "sub");
                        Object verified = attributes.get("email_verified");
                        if (email != null) {
                            request.setAttribute(LogAuditoriaFilter.AUDIT_USER_ATTR, email);
                        }
                        if (email == null || !Boolean.TRUE.equals(verified)) {
                            response.sendRedirect(appendQuery(successUrl, "error", "email_google_nao_verificado"));
                            return;
                        }

                        try {
                            UsuarioDTO usuario = usuarioService.loginGoogle(
                                    stringAttribute(attributes, "name"), email, subject);
                            String target = appendQuery(successUrl, "usuarioId", usuario.id().toString());
                            target = appendQuery(target, "usuarioNome", usuario.nome());
                            response.sendRedirect(appendFragment(target, "token", usuario.token()));
                        } catch (IllegalArgumentException exception) {
                            response.sendRedirect(appendQuery(successUrl, "error", "email_institucional_ifsc_obrigatorio"));
                        }
                    }));
        }
        return http.build();
    }

    private static String stringAttribute(java.util.Map<String, Object> attributes, String name) {
        Object value = attributes.get(name);
        return value instanceof String string && !string.isBlank() ? string : null;
    }

    private static String appendQuery(String url, String key, String value) {
        String separator = url.contains("?") ? "&" : "?";
        return url + separator + key + "=" + UriUtils.encodeQueryParam(value, StandardCharsets.UTF_8);
    }

    private static String appendFragment(String url, String key, String value) {
        String fragment = url.contains("#") ? url.substring(url.indexOf('#') + 1) : "";
        String base = url.contains("#") ? url.substring(0, url.indexOf('#')) : url;
        String separator = fragment.isEmpty() ? "#" : "&";
        return base + (fragment.isEmpty() ? "" : "#" + fragment) + separator + key + "="
                + UriUtils.encodeQueryParam(value, StandardCharsets.UTF_8);
    }
}
