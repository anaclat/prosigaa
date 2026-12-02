package com.ifsc.prosigaa.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final MetricaRequisicaoInterceptor metricaReqInterceptor;

    public WebConfig(MetricaRequisicaoInterceptor metricaReqInterceptor) {
        this.metricaReqInterceptor = metricaReqInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(metricaReqInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/metricas/**", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**"); // Evita salvar log da própria consulta
    }

}
