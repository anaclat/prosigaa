package com.ifsc.prosigaa.service;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProcessamentoAnexoPostagemServiceTest {

    @Test
    void deveProcessarMultiplosAnexosEmParaleloComVirtualThreads() throws Exception {
        ArquivoPostagemStorage storage = mock(ArquivoPostagemStorage.class);
        PostagemAnexoStatusService statusService = mock(PostagemAnexoStatusService.class);
        NotificacaoService notificacaoService = mock(NotificacaoService.class);

        var pendentes = List.of(
                new ArquivoPostagemStorage.ArquivoPendente("a.pdf", "s1.upload", 100),
                new ArquivoPostagemStorage.ArquivoPendente("b.pdf", "s2.upload", 200),
                new ArquivoPostagemStorage.ArquivoPendente("c.pdf", "s3.upload", 300)
        );

        // Barreira de 3 tarefas: só libera se todas as 3 estiverem executando simultaneamente.
        CountDownLatch todasIniciaram = new CountDownLatch(3);
        AtomicInteger threadsVirtuais = new AtomicInteger();

        doAnswer(inv -> {
            if (Thread.currentThread().isVirtual()) {
                threadsVirtuais.incrementAndGet();
            }
            todasIniciaram.countDown();
            assertTrue(todasIniciaram.await(3, TimeUnit.SECONDS),
                    "As 3 tarefas de validação de anexos devem executar de forma concorrente.");
            return null;
        }).when(storage).validarArquivo(any());

        when(storage.salvar(any(ArquivoPostagemStorage.ArquivoPendente.class))).thenAnswer(inv -> {
            ArquivoPostagemStorage.ArquivoPendente p = inv.getArgument(0);
            return new ArquivoPostagemStorage.ArquivoArmazenado(
                    p.nomeOriginal(), "final-" + p.chaveStaging(), "application/pdf", p.tamanhoBytes());
        });
        when(statusService.salvarAnexos(eq(42L), any())).thenReturn(7L);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var service = new ProcessamentoAnexoPostagemService(storage, statusService, notificacaoService, executor);
            service.processar(42L, pendentes);
        }

        assertEquals(3, threadsVirtuais.get());
        verify(statusService).marcarProcessando(42L);
        verify(statusService).salvarAnexos(eq(42L), any());
        verify(notificacaoService).notificarAnexoProcessado(7L, 42L, "a.pdf (+2 anexos)");
    }

    @Test
    void deveLimparArquivosEMarcarFalhaQuandoUmDosAnexosFalha() throws Exception {
        ArquivoPostagemStorage storage = mock(ArquivoPostagemStorage.class);
        PostagemAnexoStatusService statusService = mock(PostagemAnexoStatusService.class);
        NotificacaoService notificacaoService = mock(NotificacaoService.class);

        var ok = new ArquivoPostagemStorage.ArquivoPendente("ok.pdf", "ok.upload", 100);
        var ruim = new ArquivoPostagemStorage.ArquivoPendente("ruim.pdf", "ruim.upload", 100);

        doThrow(new IllegalArgumentException("Arquivo inválido")).when(storage).validarArquivo(ruim);
        when(storage.salvar(ok)).thenReturn(
                new ArquivoPostagemStorage.ArquivoArmazenado("ok.pdf", "final-ok.pdf", "application/pdf", 100));

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var service = new ProcessamentoAnexoPostagemService(storage, statusService, notificacaoService, executor);
            assertThrows(IllegalStateException.class, () -> service.processar(99L, List.of(ok, ruim)));
        }

        verify(statusService).marcarFalha(99L);
        verify(storage).excluir("final-ok.pdf");
        verify(storage).excluirPendente(ok);
        verify(storage).excluirPendente(ruim);
    }
}
