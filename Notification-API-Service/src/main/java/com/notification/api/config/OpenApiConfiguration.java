package com.notification.api.config;

import static com.notification.common.constants.ApplicationConstants.X_TENANT_ID;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

@Configuration
public class OpenApiConfiguration {

    private static final String TENANT_SCHEME = "TenantIdHeader";

    @Bean
    public OpenAPI notificationApiOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Notification API Service")
                        .description("REST API for templates, user channel preferences, and notification ingestion")
                        .version("v1"))
                .addSecurityItem(new SecurityRequirement().addList(TENANT_SCHEME))
                .components(new Components()
                        .addSecuritySchemes(TENANT_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name(X_TENANT_ID)
                                .description("Tenant UUID required for all /api/** endpoints")));
    }
}
