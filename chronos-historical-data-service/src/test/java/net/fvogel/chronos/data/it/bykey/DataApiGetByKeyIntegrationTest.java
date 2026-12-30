package net.fvogel.chronos.data.it.bykey;

import net.fvogel.chronos.data.testutils.BaseIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class DataApiGetByKeyIntegrationTest extends BaseIntegrationTest {

    @Test
    void getDataByKeyReturnsMatchingEntry() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/api/data/vespasian"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attributes.name").value("Titus Flavius Vespasianus"));
    }

    @Test
    void getDataByKeyReturnsMetaInfo() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/api/data/vespasian"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._meta.version").value(1));
    }

    @Test
    void authenticatedUserCanGetDataByKey() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/api/data/vespasian")
                        .header("Authorization", authHeader("user")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attributes.name").value("Titus Flavius Vespasianus"));
    }

    @Test
    void getDataThrowsNotFoundForUnknownKey() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/api/data/unknown"))
                .andExpect(status().isNotFound());
    }
}
