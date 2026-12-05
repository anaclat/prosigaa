package com.ifsc.prosigaa.controller;

import com.ifsc.prosigaa.dto.GrupoUsuarioDTO;
import com.ifsc.prosigaa.dto.GrupoUsuarioRequest;
import com.ifsc.prosigaa.service.GrupoUsuarioService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/grupos")
public class GrupoUsuarioController {
    private final GrupoUsuarioService service;

    public GrupoUsuarioController(GrupoUsuarioService service) {
        this.service = service;
    }

    @GetMapping
    public List<GrupoUsuarioDTO> listar() {
        return service.listar();
    }

    @GetMapping("/{id}")
    public GrupoUsuarioDTO buscar(@PathVariable Long id) {
        return service.buscarDTO(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GrupoUsuarioDTO criar(@RequestBody GrupoUsuarioRequest request) {
        return service.criar(request);
    }

    @PutMapping("/{id}")
    public GrupoUsuarioDTO atualizar(@PathVariable Long id, @RequestBody GrupoUsuarioRequest request) {
        return service.atualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long id) {
        service.excluir(id);
    }
}
