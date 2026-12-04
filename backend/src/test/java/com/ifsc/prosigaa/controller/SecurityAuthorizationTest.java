package com.ifsc.prosigaa.controller;

import com.ifsc.prosigaa.config.SecurityConfig;
import com.ifsc.prosigaa.security.JwtAuthenticationFilter;
import com.ifsc.prosigaa.security.JwtService;
import com.ifsc.prosigaa.service.LogAuditoriaService;
import com.ifsc.prosigaa.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LogAuditoriaController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class SecurityAuthorizationTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UsuarioService usuarioService;

    @MockitoBean
    private LogAuditoriaService logAuditoriaService;

    @Test
    void auditoriaExigePerfilAdmin() throws Exception {
        when(logAuditoriaService.buscar(null, null, null)).thenReturn(List.of());

        mockMvc.perform(get("/auditoria"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/auditoria").with(user("professor").roles("PROFESSOR")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/auditoria").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk());
    }
}
