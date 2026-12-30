package net.fvogel.chronos.data.it.admin;

import net.fvogel.chronos.data.model.internal.Entry;
import net.fvogel.chronos.data.testutils.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

import static net.fvogel.chronos.data.testutils.DefaultTestEntries.minimalPerson;
import static net.fvogel.chronos.data.testutils.MockResponseLoader.loadMockSchemaResponse;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@ExtendWith(MockitoExtension.class)
public class AdminDataApiUpdateEntryIntegrationTest extends BaseIntegrationTest {

    @BeforeEach
    public void setUp() {
        Mockito.when(schemaClient.getType(Mockito.anyString()))
                .thenReturn(Optional.of(loadMockSchemaResponse("Person.json")));
    }

    @Test
    void canUpdateStringAttribute() throws Exception {
        Entry entry = dataService.findByKey("vespasian").get();
        assertThat(entry.getAttributes().get("name"), is("Titus Flavius Vespasianus"));
        entry.getAttributes().put("name", "Vespasian");
        mvc.perform(put("/api/data/admin/{key}", "vespasian")
                .content(objectMapper.writeValueAsString(entry))
                .header("Authorization", adminAuthHeader())
                .contentType(MediaType.APPLICATION_JSON)
        ).andExpect(status().isOk());

        Entry updatedEntry = dataService.findByKey("vespasian").get();
        assertThat(updatedEntry.getAttributes().get("name"), is("Vespasian"));
    }

    @Test
    void canUpdateAttributeToNull() throws Exception {
        Entry entry = dataService.findByKey("vespasian").get();
        assertThat(entry.getAttributes().get("name"), is("Titus Flavius Vespasianus"));
        entry.getAttributes().put("name", null);
        mvc.perform(put("/api/data/admin/{key}", "vespasian")
                .content(objectMapper.writeValueAsString(entry))
                .header("Authorization", adminAuthHeader())
                .contentType(MediaType.APPLICATION_JSON)
        ).andExpect(status().isOk());

        Entry updatedEntry = dataService.findByKey("vespasian").get();
        assertThat(updatedEntry.getAttributes().get("name"), nullValue());
    }

    @Test
    void cannotUpdateMetaInfo() throws Exception {
        Entry entry = dataService.findByKey("vespasian").get();
        entry.get_meta().setVersion(17);
        entry.get_meta().setCreateDate(LocalDate.of(1848, 5, 17).toString());
        entry.get_meta().setCreateAuthor("hacker");
        mvc.perform(put("/api/data/admin/{key}", "vespasian")
                .content(objectMapper.writeValueAsString(entry))
                .header("Authorization", adminAuthHeader())
                .contentType(MediaType.APPLICATION_JSON)
        ).andExpect(status().isOk());

        Entry updatedEntry = dataService.findByKey("vespasian").get();
        assertThat(updatedEntry.get_meta().getVersion(), is(2));
        assertThat(updatedEntry.get_meta().getCreateDate(), nullValue());
        assertThat(updatedEntry.get_meta().getCreateAuthor(), nullValue());
        assertThat(updatedEntry.get_meta().getLastUpdateDate(), notNullValue());
        assertThat(updatedEntry.get_meta().getLastUpdateAuthor(), is("admin"));
    }

    @Test
    void takesIdentityFromPathNotFromElementId() throws Exception {
        Entry titus = dataService.findByKey("titus").get();
        Entry vespasian = dataService.findByKey("vespasian").get();
        // Point technical key to Titus;
        // should be irrelevant because the functional key is the leading identifier here
        vespasian.setElementId(titus.getElementId());
        vespasian.getAttributes().put("name", "Vespasian");

        mvc.perform(put("/api/data/admin/{key}", "vespasian")
                .content(objectMapper.writeValueAsString(vespasian))
                .header("Authorization", adminAuthHeader())
                .contentType(MediaType.APPLICATION_JSON)
        ).andExpect(status().isOk());

        assertThat(dataService.findByKey("vespasian").get().getAttributes().get("name"), is("Vespasian"));
        assertThat(dataService.findByKey("titus").get().getAttributes(), is(titus.getAttributes()));
    }

    @Test
    void throwsNotFoundOnUnknownKey() throws Exception {
        Entry entry = minimalPerson();
        mvc.perform(put("/api/data/admin/{key}", "unknown-key")
                .content(objectMapper.writeValueAsString(entry))
                .header("Authorization", adminAuthHeader())
                .contentType(MediaType.APPLICATION_JSON)
        ).andExpect(status().isNotFound());

        assertTrue(dataService.findByKey("unknown-key").isEmpty());
    }

    @Test
    void cannotUpdateLabels() throws Exception {
        Entry entry = dataService.findByKey("vespasian").get();
        assertThat(entry.getLabels(), is(Set.of("Person")));
        entry.setLabels(Set.of("Territory"));
        mvc.perform(put("/api/data/admin/{key}", "vespasian")
                .content(objectMapper.writeValueAsString(entry))
                .header("Authorization", adminAuthHeader())
                .contentType(MediaType.APPLICATION_JSON)
        ).andExpect(status().isOk());

        Entry updatedEntry = dataService.findByKey("vespasian").get();
        assertThat(updatedEntry.getLabels(), is(Set.of("Person")));
    }

    @Nested
    public class ValidationTest {

        @Test
        void throwsBadRequestOnUpdateKey() throws Exception {
            Entry entry = dataService.findByKey("vespasian").get();
            entry.getAttributes().put("key", "vespasian-changed");

            mvc.perform(put("/api/data/admin/{key}", "vespasian")
                            .content(objectMapper.writeValueAsString(entry))
                            .header("Authorization", adminAuthHeader())
                            .contentType(MediaType.APPLICATION_JSON)
                    )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.length()").value(1))
                    .andExpect(jsonPath("$.errors.[0].field").value("key"))
                    .andExpect(jsonPath("$.errors.[0].constraint").value("UNMODIFIABLE"))
                    .andExpect(jsonPath("$.errors.[0].arguments.value").value("vespasian-changed"));

            assertTrue(dataService.findByKey("vespasian-changed").isEmpty());
        }

        @Test
        void throwsBadRequestOnSeveralValidationErrors() throws Exception {
            Entry entry = dataService.findByKey("vespasian").get();

            // ALLOWED_VALUES
            entry.getAttributes().put("gender", "UNKNOWN");
            // CORRECT_TYPE: String <-> Number
            entry.getAttributes().put("name", 178);
            // CORRECT_TYPE: Date <-> String
            entry.getAttributes().put("start", "UNKNOWN");
            // DEFINED_ATTRIBUTES
            entry.getAttributes().put("random-attr", "random-value");

            mvc.perform(put("/api/data/admin/{key}", "vespasian")
                            .content(objectMapper.writeValueAsString(entry))
                            .header("Authorization", adminAuthHeader())
                            .contentType(MediaType.APPLICATION_JSON)
                    )
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.length()").value(4))
                    // gender: violated ALLOWED_VALUES
                    .andExpect(jsonPath("$.errors[?(@.field == 'gender')].constraint").value("ALLOWED_VALUES"))
                    .andExpect(jsonPath("$.errors[?(@.field == 'gender')].arguments.value").value("UNKNOWN"))
                    // name: violated CORRECT_TYPE
                    .andExpect(jsonPath("$.errors[?(@.field == 'name')].constraint").value("CORRECT_TYPE"))
                    .andExpect(jsonPath("$.errors[?(@.field == 'name')].arguments.value").value(178))
                    // start: violated CORRECT_TYPE
                    .andExpect(jsonPath("$.errors[?(@.field == 'start')].constraint").value("CORRECT_TYPE"))
                    .andExpect(jsonPath("$.errors[?(@.field == 'start')].arguments.value").value("UNKNOWN"))
                    // random-attr: violated DEFINED_ATTRIBUTES
                    .andExpect(jsonPath("$.errors[?(@.field == 'random-attr')].constraint").value("DEFINED_ATTRIBUTES"))
                    .andExpect(jsonPath("$.errors[?(@.field == 'random-attr')].arguments.value").value("random-value"));

            Entry updatedEntry = dataService.findByKey("vespasian").get();
            assertThat(updatedEntry.getAttributes().get("gender"), nullValue());
            assertThat(updatedEntry.getAttributes().get("name"), is("Titus Flavius Vespasianus"));
            assertThat(updatedEntry.getAttributes().get("start"), is("0009-09-17"));
            assertThat(updatedEntry.getAttributes().get("random-attr"), nullValue());
        }

    }

    @Nested
    public class SecurityTest {

        @Test
        void unauthenticatedUserCannotUpdateEntry() throws Exception {
            Entry entry = dataService.findByKey("vespasian").get();
            mvc.perform(put("/api/data/admin/{key}", "vespasian")
                    .content(objectMapper.writeValueAsString(entry))
                    .contentType(MediaType.APPLICATION_JSON)
            ).andExpect(status().isUnauthorized());
        }

        @Test
        void unauthorizedUserCannotUpdateEntry() throws Exception {
            Entry entry = dataService.findByKey("vespasian").get();
            mvc.perform(put("/api/data/admin/{key}", "vespasian")
                    .content(objectMapper.writeValueAsString(entry))
                    .header("Authorization", authHeader("user"))
                    .contentType(MediaType.APPLICATION_JSON)
            ).andExpect(status().isForbidden());
        }

    }

}
