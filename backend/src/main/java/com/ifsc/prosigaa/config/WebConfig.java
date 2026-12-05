package com.ifsc.prosigaa.config;

import com.ifsc.prosigaa.service.LogAuditoriaService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.security.SecurityProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final ObjectProvider<RateLimitInterceptor> rateLimitInterceptor;

    public WebConfig(ObjectProvider<RateLimitInterceptor> rateLimitInterceptor) {
        this.rateLimitInterceptor = rateLimitInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        RateLimitInterceptor limitador = rateLimitInterceptor.getIfAvailable();
        if (limitador != null) {
            registry.addInterceptor(limitador)
                    .addPathPatterns("/**")
                    .excludePathPatterns("/ws/**", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**");
        }
    }

    @Bean
    @ConditionalOnBean(LogAuditoriaService.class)
    FilterRegistrationBean<LogAuditoriaFilter> logAuditoriaFilterRegistration(LogAuditoriaService service) {
        FilterRegistrationBean<LogAuditoriaFilter> registration =
                new FilterRegistrationBean<>(new LogAuditoriaFilter(service));
        // Executa após ForwardedHeaderFilter (HIGHEST_PRECEDENCE) e antes do Spring Security (-100),
        // capturando 401, 403, 429 e todas as respostas da aplicação com o IP real atrás de proxy.
        registration.setOrder(SecurityProperties.DEFAULT_FILTER_ORDER - 100);
        registration.addUrlPatterns("/*");
        return registration;
    }
}
