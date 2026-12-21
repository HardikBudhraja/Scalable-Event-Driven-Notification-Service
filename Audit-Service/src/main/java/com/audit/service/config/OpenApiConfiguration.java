package com.audit.service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI auditServiceOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Notification Audit Service")
                        .description("REST API for querying notification lifecycle timelines and audit logs")
                        .version("v1"));
    }
}
