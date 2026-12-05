package com.ifsc.prosigaa.service;

import com.ifsc.prosigaa.repository.UsuarioRepository;
import com.ifsc.prosigaa.security.JwtService;
import com.ifsc.prosigaa.enums.TipoUsuario;
import com.ifsc.prosigaa.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {
    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private JwtService jwtService;

    private UsuarioService usuarioService;

    @BeforeEach
    void configurar() {
        usuarioService = new UsuarioService(usuarioRepository, new BCryptPasswordEncoder(), jwtService);
    }

    @Test
    void deveRejeitarCadastroComEmailForaDoDominioInstitucional() {
        assertThrows(IllegalArgumentException.class,
        () -> usuarioService.cadastrar("Teste", "teste@gmail.com", "123456", null));
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    void cadastroPublicoSempreCriaAlunoMesmoQuandoSolicitaPerfilPrivilegiado() {
        when(usuarioRepository.findByEmail("admin@ifsc.edu.br")).thenReturn(java.util.Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));

        usuarioService.cadastrar("Admin", "admin@ifsc.edu.br", "SenhaSegura123", TipoUsuario.ADMIN);

        ArgumentCaptor<Usuario> usuario = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(usuario.capture());
        assertEquals(TipoUsuario.ALUNO, usuario.getValue().getTipo());
        verifyNoInteractions(jwtService);
    }

    @Test
    void loginGoogleVinculaIdentificadorOAuth2ECriaUsuarioAluno() {
        when(usuarioRepository.findByOauthProviderAndOauthSubject("google", "sub-123"))
                .thenReturn(java.util.Optional.empty());
        when(usuarioRepository.findByEmail("maria@aluno.ifsc.edu.br"))
                .thenReturn(java.util.Optional.empty());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtService.gerarToken(any(Usuario.class))).thenReturn("jwt-token");

        var dto = usuarioService.loginGoogle("Maria", "Maria@Aluno.IFSC.edu.br", "sub-123");

        assertEquals("jwt-token", dto.token());
        assertEquals("ROLE_ALUNO", dto.role());
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        assertEquals("google", captor.getValue().getOauthProvider());
        assertEquals("sub-123", captor.getValue().getOauthSubject());
    }

    @Test
    void atualizarPapelImpedeRebaixarUltimoAdministrador() {
        Usuario admin = new Usuario("Admin", "admin@ifsc.edu.br", "hash", TipoUsuario.ADMIN);
        when(usuarioRepository.findById(1L)).thenReturn(java.util.Optional.of(admin));
        when(usuarioRepository.countByTipo(TipoUsuario.ADMIN)).thenReturn(1L);

        assertThrows(IllegalArgumentException.class,
                () -> usuarioService.atualizarPapel(1L, TipoUsuario.PROFESSOR));
    }
}
