package com.ifsc.prosigaa.controller;

import com.ifsc.prosigaa.config.LogAuditoriaFilter;
import com.ifsc.prosigaa.dto.*;
import com.ifsc.prosigaa.service.UsuarioService;
import com.ifsc.prosigaa.security.JwtPrincipal;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping({"/usuarios", "/usuario"})
@Tag(name = "Usuários", description = "Cadastro e autenticação de usuários")
// Este controller expõe leitura, criação, login e alteração administrativa de papel.
public class UsuarioController {
    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping
    // GET é seguro e idempotente. A listagem retorna somente dados públicos, nunca a senha.
    // REST é stateless: a chamada não depende de uma sessão HTTP previamente criada.
    @Operation(summary = "Listar usuários", description = "Retorna dados públicos, sem senha ou hash.")
    @ApiResponse(responseCode = "200", description = "Lista de usuários")
    @ApiResponse(responseCode = "500", description = "Erro interno", content = @Content(schema = @Schema(implementation = ApiErrorDTO.class)))
    public List<UsuarioResumoDTO> listar() {
        return usuarioService.listar();
    }

    @PostMapping({"", "/cadastro"})
    @ResponseStatus(HttpStatus.CREATED)
    // POST cadastra uma nova conta, portanto não oferece idempotência automática.
    // O 201 confirma a criação; 409 representa e-mail já existente.
    @Operation(summary = "Cadastrar usuário", description = "Cria uma conta e armazena a senha com BCrypt.")
    @ApiResponse(responseCode = "201", description = "Usuário criado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos", content = @Content(schema = @Schema(implementation = ApiErrorDTO.class)))
    @ApiResponse(responseCode = "409", description = "E-mail já cadastrado", content = @Content(schema = @Schema(implementation = ApiErrorDTO.class)))
    @ApiResponse(responseCode = "500", description = "Erro interno", content = @Content(schema = @Schema(implementation = ApiErrorDTO.class)))
    public UsuarioDTO cadastrar(@RequestBody CadastroUsuarioDTO dto) {
        return usuarioService.cadastrar(dto.nome(), dto.email(), dto.senha(), dto.tipo());
    }

    @PostMapping("/login")
    // POST envia credenciais no corpo, evitando colocá-las na URL; repetição não cria recurso.
    @Operation(summary = "Autenticar usuário", description = "Valida e-mail e senha e retorna dados públicos e JWT.")
    @ApiResponse(responseCode = "200", description = "Autenticação realizada")
    @ApiResponse(responseCode = "400", description = "Credenciais inválidas", content = @Content(schema = @Schema(implementation = ApiErrorDTO.class)))
    @ApiResponse(responseCode = "500", description = "Erro interno", content = @Content(schema = @Schema(implementation = ApiErrorDTO.class)))
    public UsuarioDTO login(@RequestBody LoginDTO dto, HttpServletRequest request) {
        if (dto != null && dto.email() != null && !dto.email().isBlank()) {
            request.setAttribute(LogAuditoriaFilter.AUDIT_USER_ATTR, dto.email().trim().toLowerCase(Locale.ROOT));
        }
        return usuarioService.login(dto.email(), dto.senha());
    }

    @GetMapping("/eu")
    @Operation(summary = "Consultar perfil autenticado", description = "Retorna os dados públicos do usuário do JWT atual.")
    public UsuarioDTO eu(@AuthenticationPrincipal JwtPrincipal principal) {
        return usuarioService.buscarDTO(principal.userId());
    }

    @RequestMapping(value = "/{id}/papel", method = {RequestMethod.PATCH, RequestMethod.PUT})
    @Operation(summary = "Atualizar papel do usuário", description = "Permite que um ADMIN promova ou altere o papel de um usuário.")
    @ApiResponse(responseCode = "200", description = "Papel atualizado")
    @ApiResponse(responseCode = "400", description = "Papel inválido ou tentativa de remover último ADMIN", content = @Content(schema = @Schema(implementation = ApiErrorDTO.class)))
    @ApiResponse(responseCode = "403", description = "Acesso restrito a ADMIN")
    @ApiResponse(responseCode = "404", description = "Usuário não encontrado", content = @Content(schema = @Schema(implementation = ApiErrorDTO.class)))
    public UsuarioDTO atualizarPapel(@PathVariable Long id, @RequestBody AtualizarPapelUsuarioDTO dto) {
        return usuarioService.atualizarPapel(id, dto == null ? null : dto.tipo());
    }
}
