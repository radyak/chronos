package net.fvogel.chronos.schema.it;

import net.fvogel.chronos.schema.testutils.BaseIntegrationTest;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Smoke test: the OpenAPI spec renders. It is the source for the generated frontend domain model.
 */
class ApiDocsIntegrationTest extends BaseIntegrationTest {

    @Test
    void servesOpenApiSpec() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.paths").isNotEmpty());
    }
}
