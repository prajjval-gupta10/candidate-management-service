package com.candidatehub.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 3 specification metadata and API-key security scheme definition.
 */
@Configuration
public class OpenApiConfig {

    public static final String API_KEY_SCHEME = "ApiKeyAuth";

    @Bean
    public OpenAPI candidateManagementOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Candidate Management Service API")
                        .version("1.0.0")
                        .description("RESTful service for creating, searching, filtering, updating, and managing recruitment candidates.")
                        .contact(new Contact().name("CandidateHub Engineering")))
                .addSecurityItem(new SecurityRequirement().addList(API_KEY_SCHEME))
                .components(new Components()
                        .addSecuritySchemes(API_KEY_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name(ApiKeyAuthFilter.API_KEY_HEADER)
                                .description("API key passed in X-API-Key header (default local key: dev-candidate-api-key)")));
    }
}
