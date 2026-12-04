package com.ifsc.prosigaa.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = AsyncConfig.class)
class AsyncConfigTest {
    @Autowired
    @Qualifier("applicationTaskExecutor")
    private AsyncTaskExecutor executor;

    @Test
    void deveExecutarEmVirtualThreadSemBloquearQuemSubmete() throws Exception {
        CountDownLatch iniciou = new CountDownLatch(1);
        CountDownLatch liberar = new CountDownLatch(1);
        CountDownLatch terminou = new CountDownLatch(1);
        AtomicBoolean threadVirtual = new AtomicBoolean();

        try {
            executor.execute(() -> {
                threadVirtual.set(Thread.currentThread().isVirtual());
                iniciou.countDown();
                try {
                    liberar.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException erro) {
                    Thread.currentThread().interrupt();
                } finally {
                    terminou.countDown();
                }
            });

            assertTrue(iniciou.await(2, TimeUnit.SECONDS));
            assertFalse(terminou.await(100, TimeUnit.MILLISECONDS),
                    "A tarefa deve continuar bloqueada enquanto o chamador já retornou.");
        } finally {
            liberar.countDown();
        }

        assertTrue(terminou.await(2, TimeUnit.SECONDS));
        assertTrue(threadVirtual.get());
    }
}
