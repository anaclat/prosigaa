package com.ifsc.prosigaa.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.beans.factory.ObjectProvider;
import com.ifsc.prosigaa.service.LogAuditoriaService;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final ObjectProvider<RateLimitInterceptor> rateLimitInterceptor;
    private final ObjectProvider<LogAuditoriaInterceptor> logAuditoriaInterceptor;

    public WebConfig(ObjectProvider<RateLimitInterceptor> rateLimitInterceptor,
                     ObjectProvider<LogAuditoriaInterceptor> logAuditoriaInterceptor) {
        this.rateLimitInterceptor = rateLimitInterceptor;
        this.logAuditoriaInterceptor = logAuditoriaInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        RateLimitInterceptor limitador = rateLimitInterceptor.getIfAvailable();
        if (limitador != null) registry.addInterceptor(limitador).addPathPatterns("/**");

        LogAuditoriaInterceptor auditoria = logAuditoriaInterceptor.getIfAvailable();
        if (auditoria != null) registry.addInterceptor(auditoria).addPathPatterns("/**");
    }

    @Bean
    @ConditionalOnBean(LogAuditoriaService.class)
    LogAuditoriaInterceptor logAuditoriaInterceptor(LogAuditoriaService service) {
        return new LogAuditoriaInterceptor(service);
    }
}
