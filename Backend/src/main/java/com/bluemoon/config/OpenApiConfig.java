package com.bluemoon.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Tài liệu OpenAPI + nút Authorize JWT / OpenAPI docs with JWT bearer auth. */
@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI blueMoonOpenApi() {
        return new OpenAPI()
                .info(new Info().title("BlueMoon Apartment API").version("1.0.0")
                        .description("API quản lý chung cư BlueMoon / BlueMoon apartment management API"))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
    }
}
