package com.ifsc.prosigaa.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
// OpenAPI descreve o contrato HTTP (rotas, parâmetros, corpos, respostas e esquema de autenticação Bearer JWT).
public class OpenApiConfig {
    private static final String BEARER_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI prosigaaOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("ProSIGAA API")
                        .version("1.0.0")
                        .description("API REST para compartilhamento de postagens acadêmicas, comentários, curtidas, fases, matérias, grupos e auditoria.")
                        .contact(new Contact().name("Equipe ProSIGAA")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
                .components(new Components().addSecuritySchemes(
                        BEARER_SCHEME,
                        new SecurityScheme()
                                .name(BEARER_SCHEME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                ));
    }
}
