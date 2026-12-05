package com.ifsc.prosigaa.service;

import com.ifsc.prosigaa.dto.GrupoUsuarioDTO;
import com.ifsc.prosigaa.dto.GrupoUsuarioRequest;
import com.ifsc.prosigaa.exception.ResourceNotFoundException;
import com.ifsc.prosigaa.model.GrupoUsuario;
import com.ifsc.prosigaa.model.Usuario;
import com.ifsc.prosigaa.repository.GrupoUsuarioRepository;
import com.ifsc.prosigaa.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class GrupoUsuarioService {
    private final GrupoUsuarioRepository grupos;
    private final UsuarioRepository usuarios;

    public GrupoUsuarioService(GrupoUsuarioRepository grupos, UsuarioRepository usuarios) {
        this.grupos = grupos;
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public List<GrupoUsuarioDTO> listar() {
        return grupos.findAll().stream().map(this::toDTO).toList();
    }

    @Transactional(readOnly = true)
    public GrupoUsuarioDTO buscarDTO(Long id) {
        return toDTO(buscar(id));
    }

    @Transactional
    public GrupoUsuarioDTO criar(GrupoUsuarioRequest request) {
        validarNome(request.nome());
        GrupoUsuario grupo = grupos.save(new GrupoUsuario(request.nome().trim(), request.descricao()));
        atualizarMembros(grupo, request.usuariosIds());
        return toDTO(grupo);
    }

    @Transactional
    public GrupoUsuarioDTO atualizar(Long id, GrupoUsuarioRequest request) {
        validarNome(request.nome());
        GrupoUsuario grupo = buscar(id);
        grupo.atualizar(request.nome().trim(), request.descricao());
        atualizarMembros(grupo, request.usuariosIds());
        return toDTO(grupo);
    }

    @Transactional
    public void excluir(Long id) {
        GrupoUsuario grupo = buscar(id);
        grupo.getUsuarios().forEach(usuario -> usuario.getGrupos().remove(grupo));
        grupos.delete(grupo);
    }

    private GrupoUsuario buscar(Long id) {
        return grupos.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Grupo não encontrado."));
    }

    private void atualizarMembros(GrupoUsuario grupo, Set<Long> usuariosIds) {
        grupo.getUsuarios().forEach(usuario -> usuario.getGrupos().remove(grupo));
        grupo.getUsuarios().clear();
        if (usuariosIds == null || usuariosIds.isEmpty()) return;

        List<Usuario> encontrados = usuarios.findAllById(usuariosIds);
        if (encontrados.size() != usuariosIds.size()) {
            throw new ResourceNotFoundException("Um ou mais usuários não foram encontrados.");
        }
        encontrados.forEach(usuario -> {
            usuario.getGrupos().add(grupo);
            grupo.getUsuarios().add(usuario);
        });
    }

    private GrupoUsuarioDTO toDTO(GrupoUsuario grupo) {
        return new GrupoUsuarioDTO(grupo.getId(), grupo.getNome(), grupo.getDescricao(),
                grupo.getUsuarios().stream().map(Usuario::getId).collect(java.util.stream.Collectors.toSet()));
    }

    private void validarNome(String nome) {
        if (nome == null || nome.isBlank()) throw new IllegalArgumentException("Nome do grupo é obrigatório.");
    }
}
