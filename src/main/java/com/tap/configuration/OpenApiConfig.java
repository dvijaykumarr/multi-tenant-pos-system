package com.tap.configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH_SCHEME = "BearerAuth";

    @Bean
    public OpenAPI posOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Enterprise Multi-Tenant SaaS POS API")
                        .version("1.0.0")
                        .description("REST API for multi-store, multi-branch POS retail operations secured with "
                                + "stateless JWT authentication, 5-role RBAC (@PreAuthorize), multi-tenant "
                                + "isolation (TenantAccessService), and transactional pessimistic stock locking.")
                        .contact(new Contact()
                                .name("Daarivemula Vijay Kumar")
                                .email("dvk200507@gmail.com")
                                .url("https://github.com/dvijaykumarr/multi-tenant-pos-system")))
                .servers(List.of(
                        new Server()
                                .url("https://multi-tenant-pos-system.onrender.com")
                                .description("Production Server (Render)"),
                        new Server()
                                .url("http://localhost:5000")
                                .description("Local Development")
                ))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH_SCHEME))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH_SCHEME, new SecurityScheme()
                                .name(BEARER_AUTH_SCHEME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Paste the JWT returned by POST /auth/login (without 'Bearer ' prefix)")));
    }
}
