package com.ifsc.prosigaa.security;

import com.ifsc.prosigaa.enums.TipoUsuario;
import com.ifsc.prosigaa.model.Usuario;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {
    private static final String SECRET = "prosigaa-test-secret-that-is-long-enough-for-hmac-sha-256";

    private final JwtService jwtService = new JwtService(SECRET, 60_000);

    @Test
    void deveGerarTokenComIdentidadeEmailEPerfil() {
        Usuario usuario = new Usuario("Ana", "ana@ifsc.edu.br", "hash", TipoUsuario.PROFESSOR);
        ReflectionTestUtils.setField(usuario, "id", 42L);

        var claims = jwtService.validarToken(jwtService.gerarToken(usuario));

        assertEquals(42L, claims.get("id", Long.class));
        assertEquals("ana@ifsc.edu.br", claims.getSubject());
        assertEquals("ROLE_PROFESSOR", claims.get("role", String.class));
    }

    @Test
    void deveRejeitarTokenComAssinaturaInvalida() {
        assertThrows(JwtException.class, () -> jwtService.validarToken("not.a.valid.jwt"));
    }
}
