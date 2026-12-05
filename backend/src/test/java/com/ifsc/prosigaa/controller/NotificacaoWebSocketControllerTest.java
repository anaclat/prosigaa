package com.ifsc.prosigaa.controller;

import com.ifsc.prosigaa.service.NotificacaoService;
import com.ifsc.prosigaa.security.JwtService;
import com.ifsc.prosigaa.config.SecurityConfig;
import com.ifsc.prosigaa.security.JwtAuthenticationFilter;
import com.ifsc.prosigaa.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificacaoWebSocketController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class NotificacaoWebSocketControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SimpMessagingTemplate messagingTemplate;

    @MockitoBean
    private NotificacaoService notificacaoService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UsuarioService usuarioService;

    @Test
    void deveEnviarNotificacaoDeTesteParaCanalPublico() throws Exception {
        mockMvc.perform(post("/api/test/notify").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("aluno").roles("ALUNO"))
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"mensagem\":\"Teste de notificação\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("enviado"))
        .andExpect(jsonPath("$.mensagem").value("Teste de notificação"));

        verify(messagingTemplate).convertAndSend(eq("/topic/notifications"), org.mockito.ArgumentMatchers.<Object>any());
    }

    @Test
    void deveEnviarNotificacaoDeTesteParaCanalDoUsuarioInformado() throws Exception {
        mockMvc.perform(post("/api/test/notify").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("aluno").roles("ALUNO"))
        .param("userId", "10")
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"mensagem\":\"Teste para o usuário\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("enviado"));

        verify(messagingTemplate).convertAndSend(
        eq("/topic/usuarios/10/notifications"),
        org.mockito.ArgumentMatchers.<Object>any()
        );
    }
}
