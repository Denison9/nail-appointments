package io.github.denison9.nailappointments.config;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Map;

@Configuration
@Profile("dev")
public class OpenApiConfig {

    private static final String BEARER = "bearer";
    private static final String PROBLEM = "ProblemDetail";

    private static final Map<Integer, String> ERRORS = Map.of(
            400, "Λάθος δεδομένα ή παραβίαση κανόνα",
            404, "Δεν βρέθηκε στο μαγαζί",
            409, "Η ώρα είναι πιασμένη ή το ραντεβού έχει ήδη αλλάξει",
            422, "Προειδοποίηση (παρελθόν ή εκτός ωραρίου): ξαναστείλε με confirmWarnings=true");

    @Bean
    @Order(1)
    public SecurityFilterChain openApiFilterChain(HttpSecurity http) throws Exception {
        return http
                .securityMatcher("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**")
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .build();
    }

    @Bean
    public OpenAPI openApi() {
        Components components = new Components()
                .addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT"));
        ModelConverters.getInstance().read(ProblemDetail.class).forEach(components::addSchemas);

        return new OpenAPI()
                .info(new Info()
                        .title("Nail Appointments API")
                        .version("v1")
                        .description("Κάνε login, αντέγραψε το token και βάλ' το στο Authorize."))
                .components(components)
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }

    @Bean
    public OperationCustomizer errorResponses() {
        return (operation, handlerMethod) -> {
            operation.getResponses().addApiResponse("401",
                    new ApiResponse().description("Λάθος στοιχεία σύνδεσης ή λείπει έγκυρο token"));

            ApiErrors errors = handlerMethod.getMethodAnnotation(ApiErrors.class);
            if (errors != null) {
                for (int status : errors.value()) {
                    addProblem(operation, status);
                }
            }
            return operation;
        };
    }

    private void addProblem(Operation operation, int status) {
        Schema<?> schema = new Schema<>().$ref("#/components/schemas/" + PROBLEM);
        operation.getResponses().addApiResponse(String.valueOf(status), new ApiResponse()
                .description(ERRORS.get(status))
                .content(new Content().addMediaType(org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        new MediaType().schema(schema))));
    }

}
