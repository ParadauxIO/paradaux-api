package io.paradaux.api.config;

import io.paradaux.api.models.annotations.ProtectedRoute;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * OpenAPI description, served at /v3/api-docs with Swagger UI at /swagger-ui.html.
 */
@Configuration
public class OpenApiConfig {

    private static final String SECRET_SCHEME = "secret";

    @Bean
    public OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Paradaux API")
                        .version("v1")
                        .description("Visit counters, contact form and GeoIP lookups. Callers without the "
                                + "secret are limited to 75 requests per minute per address; beyond that "
                                + "every endpoint answers 429."))
                // Relative, so Swagger UI calls whatever origin and scheme it was loaded from
                // (the gateway terminates TLS, so the scheme seen here would be wrong).
                .servers(List.of(new Server().url("/")))
                .components(new Components().addSecuritySchemes(SECRET_SCHEME, new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.HEADER)
                        .name("X-SECRET")));
    }

    /** Documents the X-SECRET requirement on every @ProtectedRoute handler, so the two cannot drift apart. */
    @Bean
    public OperationCustomizer protectedRouteCustomizer() {
        return (operation, handlerMethod) -> {
            if (handlerMethod.hasMethodAnnotation(ProtectedRoute.class)
                    || handlerMethod.getBeanType().isAnnotationPresent(ProtectedRoute.class)) {
                operation.addSecurityItem(new SecurityRequirement().addList(SECRET_SCHEME));
                operation.getResponses().addApiResponse("401",
                        new ApiResponse().description("Missing or invalid X-SECRET header"));
            }
            return operation;
        };
    }
}
