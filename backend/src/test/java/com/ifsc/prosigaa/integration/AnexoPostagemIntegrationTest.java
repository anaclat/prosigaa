package com.ifsc.prosigaa.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ifsc.prosigaa.controller.JwtTestAuth;
import com.ifsc.prosigaa.dto.CadastroPostagemDTO;
import com.ifsc.prosigaa.enums.StatusProcessamentoAnexos;
import com.ifsc.prosigaa.enums.TipoPostagem;
import com.ifsc.prosigaa.repository.FaseRepository;
import com.ifsc.prosigaa.repository.MateriaRepository;
import com.ifsc.prosigaa.repository.PostagemRepository;
import com.ifsc.prosigaa.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AnexoPostagemIntegrationTest {
    @TempDir
    static Path uploadDirectory;

    @DynamicPropertySource
    static void configurarDiretorioDeUpload(DynamicPropertyRegistry registry) {
        registry.add("app.upload.dir", () -> uploadDirectory.toString());
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:anexo-postagem-integration;DB_CLOSE_DELAY=-1");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private FaseRepository faseRepository;

    @Autowired
    private MateriaRepository materiaRepository;

    @Autowired
    private PostagemRepository postagemRepository;

    @Test
    void devePersistirEDisponibilizarArquivoAnexado() throws Exception {
        var usuario = usuarioRepository.findByEmail("aluno@ifsc.edu.br").orElseThrow();
        var fase = faseRepository.findByNumero(3).orElseThrow();
        var materia = materiaRepository.findByNome("Estrutura de Dados").orElseThrow();
        var dadosPostagem = new CadastroPostagemDTO(
                "Material com arquivo", "Conteúdo de teste", null, TipoPostagem.MATERIAL_ESTUDO,
                usuario.getId(), fase.getId(), materia.getId(), false
        );
        byte[] conteudoPdf = "%PDF-1.7\nconteudo de teste".getBytes();
        var dados = new MockMultipartFile(
                "dados", "dados.json", "application/json", objectMapper.writeValueAsBytes(dadosPostagem)
        );
        var arquivo = new MockMultipartFile(
                "arquivos", "resumo.pdf", "application/pdf", conteudoPdf
        );

        var resposta = mockMvc.perform(multipart("/postagens").file(dados).file(arquivo)
                        .with(JwtTestAuth.user(usuario.getId(), "ALUNO")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.statusAnexos").value("PENDENTE"))
                .andReturn();
        long postagemId = objectMapper.readTree(resposta.getResponse().getContentAsByteArray())
                .path("id").asLong();

        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        StatusProcessamentoAnexos statusAnexos;
        do {
            statusAnexos = postagemRepository.findById(postagemId).orElseThrow().getStatusAnexos();
            if (statusAnexos == StatusProcessamentoAnexos.CONCLUIDO
                    || statusAnexos == StatusProcessamentoAnexos.FALHOU) {
                break;
            }
            Thread.sleep(25);
        } while (System.nanoTime() < deadline);
        assertEquals(StatusProcessamentoAnexos.CONCLUIDO, statusAnexos);

        var postagem = mockMvc.perform(get("/postagens/{id}", postagemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anexos[0].nome").value("resumo.pdf"))
                .andExpect(jsonPath("$.anexos[0].tipoConteudo").value("application/pdf"))
                .andReturn();
        long anexoId = objectMapper.readTree(postagem.getResponse().getContentAsByteArray())
                .path("anexos").get(0).path("id").asLong();

        mockMvc.perform(get("/postagens/anexos/{id}", anexoId))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andExpect(content().bytes(conteudoPdf));
    }

    @Test
    void deveProcessarMultiplosAnexosEmParaleloEDisponibilizarTodos() throws Exception {
        var usuario = usuarioRepository.findByEmail("aluno@ifsc.edu.br").orElseThrow();
        var fase = faseRepository.findByNumero(3).orElseThrow();
        var materia = materiaRepository.findByNome("Estrutura de Dados").orElseThrow();
        var dadosPostagem = new CadastroPostagemDTO(
                "Material com múltiplos anexos", "Teste concorrente", null, TipoPostagem.MATERIAL_ESTUDO,
                usuario.getId(), fase.getId(), materia.getId(), false
        );
        byte[] pdf1 = "%PDF-1.7\nparte 1".getBytes();
        byte[] pdf2 = "%PDF-1.7\nparte 2".getBytes();
        byte[] pdf3 = "%PDF-1.7\nparte 3".getBytes();
        var dados = new MockMultipartFile(
                "dados", "dados.json", "application/json", objectMapper.writeValueAsBytes(dadosPostagem)
        );

        var resposta = mockMvc.perform(multipart("/postagens")
                        .file(dados)
                        .file(new MockMultipartFile("arquivos", "a1.pdf", "application/pdf", pdf1))
                        .file(new MockMultipartFile("arquivos", "a2.pdf", "application/pdf", pdf2))
                        .file(new MockMultipartFile("arquivos", "a3.pdf", "application/pdf", pdf3))
                        .with(JwtTestAuth.user(usuario.getId(), "ALUNO")))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.statusAnexos").value("PENDENTE"))
                .andReturn();
        long postagemId = objectMapper.readTree(resposta.getResponse().getContentAsByteArray())
                .path("id").asLong();

        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        StatusProcessamentoAnexos statusAnexos;
        do {
            statusAnexos = postagemRepository.findById(postagemId).orElseThrow().getStatusAnexos();
            if (statusAnexos == StatusProcessamentoAnexos.CONCLUIDO
                    || statusAnexos == StatusProcessamentoAnexos.FALHOU) {
                break;
            }
            Thread.sleep(25);
        } while (System.nanoTime() < deadline);
        assertEquals(StatusProcessamentoAnexos.CONCLUIDO, statusAnexos);

        mockMvc.perform(get("/postagens/{id}", postagemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anexos.length()").value(3))
                .andExpect(jsonPath("$.anexos[0].nome").value("a1.pdf"))
                .andExpect(jsonPath("$.anexos[1].nome").value("a2.pdf"))
                .andExpect(jsonPath("$.anexos[2].nome").value("a3.pdf"));
    }
}
