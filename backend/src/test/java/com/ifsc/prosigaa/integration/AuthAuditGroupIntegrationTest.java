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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
    void persisteGruposComMembrosERegistraRequisicoesAuditaveisIncluindo401E403() throws Exception {
        var aluno = usuarios.findByEmail("aluno@ifsc.edu.br").orElseThrow();

        mockMvc.perform(get("/postagens").header("User-Agent", "integration-test"))
                .andExpect(status().isOk());

        // 401 sem autenticação deve ser capturado pelo filtro Servlet de auditoria.
        mockMvc.perform(get("/auditoria"))
                .andExpect(status().isUnauthorized());

        // 403 por papel insuficiente deve ser capturado com o e-mail do usuário autenticado.
        mockMvc.perform(get("/grupos").with(JwtTestAuth.user(aluno.getId(), "ALUNO")))
                .andExpect(status().isForbidden());

        var grupoCriado = mockMvc.perform(post("/grupos")
                        .with(JwtTestAuth.user(aluno.getId(), "ADMIN"))
                        .contentType("application/json")
                        .content("""
                                {"nome":"Grupo de teste","descricao":"Grupo administrativo","usuariosIds":[%d]}
                                """.formatted(aluno.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Grupo de teste"))
                .andExpect(jsonPath("$.usuariosIds[0]").value(aluno.getId()))
                .andReturn();

        String body = grupoCriado.getResponse().getContentAsString();
        long grupoId = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body).path("id").asLong();
        mockMvc.perform(get("/grupos/{id}", grupoId).with(JwtTestAuth.user(aluno.getId(), "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Grupo de teste"));

        // ADMIN pode promover usuário; ALUNO recebe 403.
        mockMvc.perform(patch("/usuarios/{id}/papel", aluno.getId())
                        .with(JwtTestAuth.user(aluno.getId(), "ALUNO"))
                        .contentType("application/json")
                        .content("""
                                {"tipo":"PROFESSOR"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/usuarios/{id}/papel", aluno.getId())
                        .with(JwtTestAuth.user(aluno.getId(), "ADMIN"))
                        .contentType("application/json")
                        .content("""
                                {"tipo":"PROFESSOR"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("PROFESSOR"))
                .andExpect(jsonPath("$.role").value("ROLE_PROFESSOR"));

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

        assertTrue(logs.findAll().stream().anyMatch(item ->
                item.getEndpoint().equals("/auditoria") && item.getStatusHttp() == 401));
        assertTrue(logs.findAll().stream().anyMatch(item ->
                item.getEndpoint().equals("/grupos")
                        && item.getStatusHttp() == 403
                        && item.getUsuarioEmailOuAnonimo().equals("teste@ifsc.edu.br")));

        mockMvc.perform(get("/auditoria")
                        .with(JwtTestAuth.user(aluno.getId(), "ADMIN"))
                        .param("usuario", "anonimo")
                        .param("endpoint", "/postagens")
                        .param("status", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].endpoint").value("/postagens"));
    }
}
