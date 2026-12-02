package webattendance.security;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

@Configuration(proxyBeanMethods = false)
class SecurityOpenApiConfiguration {
    private static final String BASIC_SCHEME = "basicAuth";
    private static final Set<PathItem.HttpMethod> WRITES =
            Set.of(PathItem.HttpMethod.POST, PathItem.HttpMethod.PUT, PathItem.HttpMethod.PATCH);

    @Bean
    OpenApiCustomizer attendanceSecurityInOpenApi() {
        return openApi -> {
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            openApi.setInfo(new Info().title("Sistema Web de Control de Asistencia").version("2.0")
                    .description("Autenticación HTTP Basic con cuentas persistentes. Usa HTTPS en despliegues remotos."));
            openApi.setServers(List.of(new Server().url("/")));
            openApi.getComponents().addSecuritySchemes(BASIC_SCHEME,
                    new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic"));
            openApi.getComponents().addSchemas("AttendanceProblem", new ObjectSchema()
                    .addProperty("type", new StringSchema()).addProperty("title", new StringSchema())
                    .addProperty("status", new IntegerSchema()).addProperty("detail", new StringSchema())
                    .addProperty("instance", new StringSchema()));
            openApi.addSecurityItem(new SecurityRequirement().addList(BASIC_SCHEME));
            openApi.getPaths().forEach((path, item) -> item.readOperationsMap().forEach((method, operation) -> {
                var rule = ApiAccessPolicy.required(HttpMethod.valueOf(method.name()), path);
                operation.addExtension("x-allowed-roles", List.of(rule.roleNames()));
                var roles = "Roles permitidos en esta operación. " + String.join(", ", rule.roleNames()) + ".";
                var description = operation.getDescription();
                operation.setDescription(description == null || description.isBlank() ? roles : description + "\n\n" + roles);
                boolean writes = WRITES.contains(method);
                boolean ownPassword = path.equals("/api/v1/me/password");
                boolean linkWorker = path.equals("/api/v1/users/{id}/worker");
                if (writes) {
                    operation.addParametersItem(new Parameter().name(RequiredRequestHeaderFilter.HEADER)
                            .in("header").required(true).description("Cabecera de protección de escrituras.")
                            .schema(new StringSchema()._enum(List.of(RequiredRequestHeaderFilter.VALUE))
                                    ._default(RequiredRequestHeaderFilter.VALUE)));
                    if (!ownPassword) {
                        addProblem(operation.getResponses(), "409", linkWorker
                                ? "La ficha ya está vinculada a otra cuenta."
                                : "Conflicto con el estado actual o con datos existentes.");
                    }
                }
                if (writes || path.contains("{") || path.contains("/reports") || path.endsWith("/attendance") || path.endsWith(".xlsx")
                        || path.endsWith("/justifiable") || path.endsWith("/justifications")) {
                    addProblem(operation.getResponses(), "400", ownPassword
                            ? "La contraseña actual es incorrecta o la nueva contraseña es inválida."
                            : "Cuerpo, formato o parámetro inválido.");
                }
                if ((method == PathItem.HttpMethod.GET && (path.equals("/api/v1/me") || path.startsWith("/api/v1/me/")))
                        || path.equals("/api/v1/me/justifications")) {
                    addProblem(operation.getResponses(), "404", "La cuenta no tiene una ficha vinculada o el recurso personal no existe.");
                } else if (path.contains("{") || path.endsWith("/check-in") || path.endsWith("/check-out")
                        || (writes && path.equals("/api/v1/users"))) {
                    addProblem(operation.getResponses(), "404", "Recurso solicitado inexistente.");
                }
                if (method == PathItem.HttpMethod.GET && (path.endsWith(".xlsx") || path.endsWith("/document"))) {
                    var success = operation.getResponses().get("200");
                    if (success != null && success.getContent() != null) {
                        success.getContent().values().forEach(content -> content.schema(new StringSchema().format("binary")));
                        success.addHeaderObject(HttpHeaders.CONTENT_DISPOSITION,
                                new Header().description("Nombre del archivo descargado.").schema(new StringSchema()));
                    }
                }
                addProblem(operation.getResponses(), "401", "Credenciales incorrectas, ausentes o cuenta desactivada.");
                addProblem(operation.getResponses(), "403", "Acceso denegado o cabecera de escritura ausente.");
                addProblem(operation.getResponses(), "429", "Autenticación bloqueada temporalmente.");
                operation.getResponses().get("429").addHeaderObject(HttpHeaders.RETRY_AFTER, new Header()
                        .description("Segundos de espera antes del siguiente intento.")
                        .schema(new IntegerSchema().minimum(BigDecimal.ONE)));
            }));
        };
    }

    private static void addProblem(ApiResponses responses, String code, String description) {
        responses.addApiResponse(code, new ApiResponse().description(description)
                .content(new Content().addMediaType("application/problem+json",
                        new MediaType().schema(new Schema<>().$ref("#/components/schemas/AttendanceProblem")))));
    }
}
