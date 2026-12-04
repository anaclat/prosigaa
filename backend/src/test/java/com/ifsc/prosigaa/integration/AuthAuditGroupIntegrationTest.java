package com.ifsc.prosigaa.integration;

import com.ifsc.prosigaa.controller.JwtTestAuth;
import com.ifsc.prosigaa.repository.LogAuditoriaRepository;
import com.ifsc.prosigaa.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:auth-audit-group-integration;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class AuthAuditGroupIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private LogAuditoriaRepository logs;

    @Test
    void persisteGruposComMembrosERegistraRequisicoesAuditaveis() throws Exception {
        var aluno = usuarios.findByEmail("aluno@ifsc.edu.br").orElseThrow();

        mockMvc.perform(get("/postagens").header("User-Agent", "integration-test"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/grupos").with(JwtTestAuth.user(aluno.getId(), "ALUNO")))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/grupos")
                        .with(JwtTestAuth.user(aluno.getId(), "ADMIN"))
                        .contentType("application/json")
                        .content("""
                                {"nome":"Grupo de teste","descricao":"Grupo administrativo","usuariosIds":[%d]}
                                """.formatted(aluno.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Grupo de teste"))
                .andExpect(jsonPath("$.usuariosIds[0]").value(aluno.getId()));

        var log = logs.findAll().stream()
                .filter(item -> item.getEndpoint().equals("/postagens"))
                .findFirst()
                .orElseThrow();
        assertTrue(log.getUsuarioEmailOuAnonimo().equals("anonimo"));
        assertTrue(log.getIp() != null);
        assertTrue(log.getUserAgent().equals("integration-test"));
        assertTrue(log.getMetodoHttp().equals("GET"));
        assertTrue(log.getStatusHttp() == 200);
        assertTrue(log.getDataHora() != null);

        mockMvc.perform(get("/auditoria")
                        .with(JwtTestAuth.user(aluno.getId(), "ADMIN"))
                        .param("usuario", "anonimo")
                        .param("endpoint", "/postagens")
                        .param("status", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].endpoint").value("/postagens"));
    }
}
