package com.ifsc.prosigaa.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;

@Service
public class ProcessamentoAnexoPostagemService {
    private static final Logger LOGGER = Logger.getLogger(ProcessamentoAnexoPostagemService.class.getName());

    private final ArquivoPostagemStorage arquivoStorage;
    private final PostagemAnexoStatusService statusService;
    private final NotificacaoService notificacaoService;
    private final Executor taskExecutor;

    public ProcessamentoAnexoPostagemService(
            ArquivoPostagemStorage arquivoStorage,
            PostagemAnexoStatusService statusService,
            NotificacaoService notificacaoService) {
        this(arquivoStorage, statusService, notificacaoService, Runnable::run);
    }

    @Autowired
    public ProcessamentoAnexoPostagemService(
            ArquivoPostagemStorage arquivoStorage,
            PostagemAnexoStatusService statusService,
            NotificacaoService notificacaoService,
            @Qualifier("applicationTaskExecutor") AsyncTaskExecutor taskExecutor) {
        this(arquivoStorage, statusService, notificacaoService, (Executor) taskExecutor);
    }

    ProcessamentoAnexoPostagemService(
            ArquivoPostagemStorage arquivoStorage,
            PostagemAnexoStatusService statusService,
            NotificacaoService notificacaoService,
            Executor taskExecutor) {
        this.arquivoStorage = arquivoStorage;
        this.statusService = statusService;
        this.notificacaoService = notificacaoService;
        this.taskExecutor = taskExecutor;
    }

    @Async
    public void processar(Long postagemId, List<ArquivoPostagemStorage.ArquivoPendente> pendentes) {
        long inicio = System.nanoTime();
        Thread thread = Thread.currentThread();
        List<ArquivoPostagemStorage.ArquivoArmazenado> armazenados = new ArrayList<>();
        Long usuarioId = null;
        try {
            statusService.marcarProcessando(postagemId);
            if (pendentes.size() <= 1) {
                for (ArquivoPostagemStorage.ArquivoPendente pendente : pendentes) {
                    armazenados.add(validarESalvar(pendente));
                }
            } else {
                armazenados.addAll(processarEmParalelo(pendentes));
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
            LOGGER.info(() -> "Processamento de " + pendentes.size() + " anexo(s) da postagem " + postagemId
                    + " finalizado em " + duracaoMs + " ms; thread=" + thread
                    + "; virtual=" + thread.isVirtual());
        }

        if (!armazenados.isEmpty()) {
            String descricaoAnexo = armazenados.size() == 1
                    ? armazenados.get(0).nomeOriginal()
                    : armazenados.get(0).nomeOriginal() + " (+" + (armazenados.size() - 1) + " anexos)";
            notificacaoService.notificarAnexoProcessado(usuarioId, postagemId, descricaoAnexo);
        }
    }

    @Async
    public void excluirArquivosAsync(List<String> chavesArquivos) {
        if (chavesArquivos == null || chavesArquivos.isEmpty()) {
            return;
        }
        List<CompletableFuture<Void>> tarefas = chavesArquivos.stream()
                .map(chave -> CompletableFuture.runAsync(() -> excluirArquivoComLog(chave), taskExecutor))
                .toList();
        CompletableFuture.allOf(tarefas.toArray(CompletableFuture[]::new)).join();
    }

    private List<ArquivoPostagemStorage.ArquivoArmazenado> processarEmParalelo(
            List<ArquivoPostagemStorage.ArquivoPendente> pendentes) throws IOException {
        List<CompletableFuture<ArquivoPostagemStorage.ArquivoArmazenado>> tarefas = pendentes.stream()
                .map(pendente -> CompletableFuture.supplyAsync(() -> {
                    try {
                        return validarESalvar(pendente);
                    } catch (IOException ioEx) {
                        throw new UncheckedIOException(ioEx);
                    }
                }, taskExecutor))
                .toList();

        List<ArquivoPostagemStorage.ArquivoArmazenado> concluidos = new ArrayList<>(pendentes.size());
        Throwable primeiraFalha = null;
        for (CompletableFuture<ArquivoPostagemStorage.ArquivoArmazenado> tarefa : tarefas) {
            try {
                concluidos.add(tarefa.join());
            } catch (CompletionException ex) {
                Throwable causa = ex.getCause() != null ? ex.getCause() : ex;
                if (primeiraFalha == null) {
                    primeiraFalha = causa;
                } else {
                    primeiraFalha.addSuppressed(causa);
                }
            }
        }

        if (primeiraFalha != null) {
            for (ArquivoPostagemStorage.ArquivoArmazenado arquivo : concluidos) {
                try {
                    arquivoStorage.excluir(arquivo.chaveArquivo());
                } catch (IOException erroLimpeza) {
                    primeiraFalha.addSuppressed(erroLimpeza);
                }
            }
            if (primeiraFalha instanceof UncheckedIOException unchecked && unchecked.getCause() != null) {
                throw unchecked.getCause();
            }
            if (primeiraFalha instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException("Falha concorrente ao processar anexos.", primeiraFalha);
        }

        return concluidos;
    }

    private ArquivoPostagemStorage.ArquivoArmazenado validarESalvar(
            ArquivoPostagemStorage.ArquivoPendente pendente) throws IOException {
        arquivoStorage.validarArquivo(pendente);
        return arquivoStorage.salvar(pendente);
    }

    private void excluirArquivoComLog(String chaveArquivo) {
        try {
            arquivoStorage.excluir(chaveArquivo);
        } catch (IOException erroLimpeza) {
            LOGGER.log(Level.SEVERE, "Não foi possível remover um arquivo de anexo.", erroLimpeza);
        }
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
