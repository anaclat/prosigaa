package com.ifsc.prosigaa.config;

import jakarta.annotation.PreDestroy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.core.task.support.TaskExecutorAdapter;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.scheduling.annotation.AsyncConfigurer;

import java.lang.reflect.Method;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

@Configuration
public class AsyncConfig implements AsyncConfigurer {
    private static final Logger LOGGER = Logger.getLogger(AsyncConfig.class.getName());

    private final ExecutorService virtualThreadExecutor = Executors.newVirtualThreadPerTaskExecutor();
    private final AsyncTaskExecutor asyncTaskExecutor = new TaskExecutorAdapter(virtualThreadExecutor);

    @Bean(name = {"applicationTaskExecutor", "taskExecutor"})
    public AsyncTaskExecutor applicationTaskExecutor() {
        return asyncTaskExecutor;
    }

    @Override
    public Executor getAsyncExecutor() {
        return asyncTaskExecutor;
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return this::logAsyncException;
    }

    @PreDestroy
    public void closeVirtualThreadExecutor() {
        virtualThreadExecutor.close();
    }

    private void logAsyncException(Throwable exception, Method method, Object... parameters) {
        LOGGER.log(Level.SEVERE, "Uncaught asynchronous failure in " + method.toGenericString(), exception);
    }
}
