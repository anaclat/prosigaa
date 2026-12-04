package com.ifsc.prosigaa.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@Service
public class ProcessamentoAnexoPostagemService {
    private static final Logger LOGGER = Logger.getLogger(ProcessamentoAnexoPostagemService.class.getName());

    private final ArquivoPostagemStorage arquivoStorage;
    private final PostagemAnexoStatusService statusService;
    private final NotificacaoService notificacaoService;

    public ProcessamentoAnexoPostagemService(
            ArquivoPostagemStorage arquivoStorage,
            PostagemAnexoStatusService statusService,
            NotificacaoService notificacaoService) {
        this.arquivoStorage = arquivoStorage;
        this.statusService = statusService;
        this.notificacaoService = notificacaoService;
    }

    @Async
    public void processar(Long postagemId, List<ArquivoPostagemStorage.ArquivoPendente> pendentes) {
        long inicio = System.nanoTime();
        Thread thread = Thread.currentThread();
        List<ArquivoPostagemStorage.ArquivoArmazenado> armazenados = new ArrayList<>();
        Long usuarioId = null;
        try {
            statusService.marcarProcessando(postagemId);
            for (ArquivoPostagemStorage.ArquivoPendente pendente : pendentes) {
                arquivoStorage.validarArquivo(pendente);
                armazenados.add(arquivoStorage.salvar(pendente));
            }
            usuarioId = statusService.salvarAnexos(postagemId, armazenados);
        } catch (IOException | RuntimeException erro) {
            limparArquivos(pendentes, armazenados, erro);
            try {
                statusService.marcarFalha(postagemId);
            } catch (RuntimeException erroStatus) {
                erro.addSuppressed(erroStatus);
            }
            throw new IllegalStateException("Falha ao processar anexos da postagem " + postagemId + ".", erro);
        } finally {
            long duracaoMs = (System.nanoTime() - inicio) / 1_000_000;
            LOGGER.info(() -> "Processamento de anexos da postagem " + postagemId
                    + " finalizado em " + duracaoMs + " ms; thread=" + thread
                    + "; virtual=" + thread.isVirtual());
        }

        notificacaoService.notificarAnexoProcessado(
                usuarioId, postagemId, armazenados.get(0).nomeOriginal());
    }

    private void limparArquivos(
            List<ArquivoPostagemStorage.ArquivoPendente> pendentes,
            List<ArquivoPostagemStorage.ArquivoArmazenado> armazenados,
            Exception causa) {
        for (ArquivoPostagemStorage.ArquivoPendente pendente : pendentes) {
            try {
                arquivoStorage.excluirPendente(pendente);
            } catch (IOException erroLimpeza) {
                causa.addSuppressed(erroLimpeza);
                LOGGER.log(Level.SEVERE, "Não foi possível remover um anexo temporário após falha.", erroLimpeza);
            }
        }
        for (ArquivoPostagemStorage.ArquivoArmazenado arquivo : armazenados) {
            try {
                arquivoStorage.excluir(arquivo.chaveArquivo());
            } catch (IOException erroLimpeza) {
                causa.addSuppressed(erroLimpeza);
                LOGGER.log(Level.SEVERE, "Não foi possível remover um anexo após falha.", erroLimpeza);
            }
        }
    }
}
