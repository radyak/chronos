package net.fvogel.chronos.ui.it;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * API docs and Swagger UI are only served where {@code APP_API_DOCS_ENABLED} enables them, never by default. All
 * services share this configuration; the ui-service has the lightest context to check it.
 */
@SpringBootTest(properties = "app.auth.issuer=https://auth.example.test/realms/test")
@AutoConfigureMockMvc
class ApiDocsDisabledByDefaultIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void doesNotServeOpenApiSpec() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
    }

    @Test
    void doesNotServeSwaggerUi() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
    }
}
