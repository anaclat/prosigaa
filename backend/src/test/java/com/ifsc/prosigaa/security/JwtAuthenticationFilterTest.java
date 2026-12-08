package com.ifsc.prosigaa.security;

import com.ifsc.prosigaa.enums.TipoUsuario;
import com.ifsc.prosigaa.model.Usuario;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import com.ifsc.prosigaa.service.BloqueioUsuarioService;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class JwtAuthenticationFilterTest {
    private static final String SECRET = "prosigaa-test-secret-that-is-long-enough-for-hmac-sha-256";

    private final BloqueioUsuarioService bloqueioUsuarioService = new BloqueioUsuarioService();
    private final JwtService jwtService = new JwtService(SECRET, 60_000);
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, bloqueioUsuarioService);

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void bearerTokenAutenticaRequisicaoComPerfilDoToken() throws Exception {
        Usuario usuario = new Usuario("Ana", "ana@ifsc.edu.br", "hash", TipoUsuario.ADMIN);
        ReflectionTestUtils.setField(usuario, "id", 7L);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + jwtService.gerarToken(usuario));

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        var authentication = SecurityContextHolder.getContext().getAuthentication();
        JwtPrincipal principal = assertInstanceOf(JwtPrincipal.class, authentication.getPrincipal());
        assertEquals(7L, principal.userId());
        assertEquals("ROLE_ADMIN", authentication.getAuthorities().iterator().next().getAuthority());
    }
}
