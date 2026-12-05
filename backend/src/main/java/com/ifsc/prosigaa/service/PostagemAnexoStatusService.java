package com.ifsc.prosigaa.service;

import com.ifsc.prosigaa.model.AnexoPostagem;
import com.ifsc.prosigaa.model.Postagem;
import com.ifsc.prosigaa.repository.PostagemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.util.List;

@Service
public class PostagemAnexoStatusService {
    private final PostagemRepository postagemRepository;

    public PostagemAnexoStatusService(PostagemRepository postagemRepository) {
        this.postagemRepository = postagemRepository;
    }

    @Transactional
    public void marcarProcessando(Long postagemId) {
        Postagem postagem = buscar(postagemId);
        postagem.marcarAnexosEmProcessamento();
        postagemRepository.save(postagem);
    }

    @Transactional
    public Long salvarAnexos(Long postagemId, List<ArquivoPostagemStorage.ArquivoArmazenado> arquivos) {
        Postagem postagem = buscar(postagemId);
        arquivos.forEach(arquivo -> postagem.adicionarAnexo(new AnexoPostagem(
                arquivo.nomeOriginal(), arquivo.chaveArquivo(), arquivo.tipoConteudo(),
                arquivo.tamanhoBytes(), postagem
        )));
        postagem.marcarAnexosConcluidos();
        postagemRepository.save(postagem);
        return postagem.getUsuario().getId();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void marcarFalha(Long postagemId) {
        Postagem postagem = buscar(postagemId);
        postagem.marcarFalhaNoProcessamentoDeAnexos();
        postagemRepository.save(postagem);
    }

    private Postagem buscar(Long postagemId) {
        return postagemRepository.findById(postagemId)
                .orElseThrow(() -> new IllegalArgumentException("Postagem não encontrada: " + postagemId));
    }
}
