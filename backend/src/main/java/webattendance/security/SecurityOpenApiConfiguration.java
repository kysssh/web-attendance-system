package webattendance.security;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class SecurityOpenApiConfiguration {
    private static final String BASIC_SCHEME = "basicAuth";

    @Bean
    OpenApiCustomizer attendanceSecurityInOpenApi() {
        return openApi -> {
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            openApi.getComponents().addSecuritySchemes(BASIC_SCHEME,
                    new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic"));
            openApi.addSecurityItem(new SecurityRequirement().addList(BASIC_SCHEME));
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().forEach((path, item) -> {
                if (!path.startsWith("/api/")) {
                    return;
                }
                item.readOperationsMap().forEach((method, operation) -> {
                    switch (method) {
                        case POST, PUT, PATCH, DELETE -> operation.addParametersItem(new Parameter()
                                .name(RequiredRequestHeaderFilter.HEADER)
                                .in("header")
                                .required(true)
                                .description("Protección de escrituras del API desde el navegador.")
                                .schema(new StringSchema()._default(RequiredRequestHeaderFilter.VALUE)));
                        default -> {
                        }
                    }
                });
            });
        };
    }
}
