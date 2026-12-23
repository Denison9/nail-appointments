package io.github.denison9.nailappointments.config;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
class OpenApiDevTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void swaggerUi_opensWithoutToken() throws Exception {
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs/swagger-config"))
                .andExpect(status().isOk());
    }

    @Test
    void apiDocs_requireBearerEverywhereExceptLogin() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearer.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.schemas.ProblemDetail").exists())
                .andExpect(jsonPath("$.security[0].bearer").exists())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/appointments'].post.security").doesNotExist());
    }

    @Test
    void apiDocs_listRealStatusCodes() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Map<String, Map<String, Map<String, Object>>> paths = JsonPath.read(body, "$.paths");
        Map<String, Set<String>> actual = new TreeMap<>();
        paths.forEach((path, methods) -> methods.forEach((method, operation) ->
                actual.put(method + " " + path, new TreeSet<>(((Map<String, ?>) operation.get("responses")).keySet()))));

        Map<String, Set<String>> expected = new TreeMap<>(Map.ofEntries(
                Map.entry("post /api/auth/login", Set.of("200", "400", "401")),
                Map.entry("get /api/auth/me", Set.of("200", "401")),
                Map.entry("get /api/services", Set.of("200", "401")),
                Map.entry("get /api/technicians", Set.of("200", "401")),
                Map.entry("get /api/appointments", Set.of("200", "400", "401")),
                Map.entry("get /api/appointments/{id}", Set.of("200", "400", "401", "404")),
                Map.entry("post /api/appointments", Set.of("201", "400", "401", "404", "409", "422")),
                Map.entry("post /api/appointments/{id}/cancel", Set.of("200", "400", "401", "404", "409")),
                Map.entry("post /api/appointments/{id}/reschedule", Set.of("201", "400", "401", "404", "409", "422")),
                Map.entry("get /api/availability", Set.of("200", "400", "401", "404")),
                Map.entry("get /api/clients", Set.of("200", "400", "401")),
                Map.entry("post /api/clients", Set.of("201", "400", "401")),
                Map.entry("put /api/clients/{id}", Set.of("200", "400", "401", "404"))));
        assertEquals(expected, actual);
    }

    @Test
    void api_stillNeedsToken() throws Exception {
        mockMvc.perform(get("/api/technicians"))
                .andExpect(status().isUnauthorized());
    }
}
