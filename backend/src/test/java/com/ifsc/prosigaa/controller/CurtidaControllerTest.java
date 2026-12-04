package com.ifsc.prosigaa.controller;

import com.ifsc.prosigaa.service.CurtidaService;
import com.ifsc.prosigaa.security.JwtService;
import com.ifsc.prosigaa.config.SecurityConfig;
import com.ifsc.prosigaa.security.JwtAuthenticationFilter;
import com.ifsc.prosigaa.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CurtidaController.class)
@Import({SecurityConfig.class, JwtAuthenticationFilter.class})
class CurtidaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CurtidaService curtidaService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private UsuarioService usuarioService;

    @Test
    void deveCurtirPostagemComSucesso() throws Exception {
        doNothing().when(curtidaService).curtirPostagem(1L, 10L);

        mockMvc.perform(post("/curtidas/postagens/1").with(JwtTestAuth.user(10L, "ALUNO"))
                        .contentType(APPLICATION_JSON).content("{\"usuarioId\":10}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.mensagem").value("Postagem curtida."));
    }

    @Test
    void deveListarIdentificadoresDasPostagensCurtidasPeloUsuario() throws Exception {
        when(curtidaService.listarPostagensCurtidas(10L)).thenReturn(List.of(1L, 3L));

        mockMvc.perform(get("/curtidas/postagens").with(JwtTestAuth.user(10L, "ALUNO")).param("usuarioId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value(1))
                .andExpect(jsonPath("$[1]").value(3));
    }

    @Test
    void deveRemoverCurtidaDePostagemComSucesso() throws Exception {
        mockMvc.perform(delete("/curtidas/postagens/1").with(JwtTestAuth.user(10L, "ALUNO"))
                        .contentType(APPLICATION_JSON)
                        .content("{\"usuarioId\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Curtida removida."));
    }

    @Test
    void deveRemoverCurtidaDeComentarioComSucesso() throws Exception {
        mockMvc.perform(delete("/curtidas/comentarios/2").with(JwtTestAuth.user(10L, "ALUNO"))
                        .contentType(APPLICATION_JSON)
                        .content("{\"usuarioId\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Curtida removida."));
    }

    @Test
    void deveRemoverCurtidaDePostagemSemCorpoNaRequisicao() throws Exception {
        mockMvc.perform(delete("/curtidas/postagens/1/usuarios/10").with(JwtTestAuth.user(10L, "ALUNO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Curtida removida."));

        verify(curtidaService).descurtirPostagem(1L, 10L);
    }

    @Test
    void deveRemoverCurtidaDeComentarioSemCorpoNaRequisicao() throws Exception {
        mockMvc.perform(delete("/curtidas/comentarios/2/usuarios/10").with(JwtTestAuth.user(10L, "ALUNO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensagem").value("Curtida removida."));

        verify(curtidaService).descurtirComentario(2L, 10L);
    }
}
