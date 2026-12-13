package net.fvogel.chronos.data.testutils;

import com.fasterxml.jackson.databind.ObjectMapper;
import net.fvogel.chronos.commons.security.TestJwtGenerator;
import net.fvogel.chronos.data.client.SchemaClient;
import net.fvogel.chronos.data.service.DataService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.Neo4jContainer;

import java.util.Set;


/**
 * Base for all HDS integration tests.
 * <p>
 * All subclasses share one Neo4j container and one Spring context: the container is started once per JVM (and
 * stopped by Testcontainers' Ryuk at the end), and subclasses must not add profiles, bean overrides or containers,
 * since each of these would start another context.
 * <p>
 * Deliberately no {@code @Testcontainers}/{@code @Container}: that extension stops the container after each test class,
 * while Spring keeps the cached context pointing at the stopped container's port, so the next class fails.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    /** Same version as the {@code data-db} service in {@code docker-compose.yaml}. */
    private static final String NEO4J_IMAGE = "neo4j:5.26.14-community-bullseye";

    @ServiceConnection
    static final Neo4jContainer<?> neo4j = new Neo4jContainer<>(NEO4J_IMAGE);

    static {
        neo4j.start();
    }

    protected final ObjectMapper objectMapper = new ObjectMapper();
    @Value("${app.auth.admin-role}")
    protected String adminRole;
    @Autowired
    protected TestJwtGenerator jwtGenerator;
    @Autowired
    protected WebApplicationContext context;
    @Autowired
    protected DataService dataService;
    @Autowired
    private Neo4jClient neo4jClient;
    @MockitoBean
    protected SchemaClient schemaClient;

    protected MockMvc mvc;
    protected TestDatabase testDatabase;

    @BeforeEach
    public void setup() {
        testDatabase = new TestDatabase(neo4jClient);
        testDatabase.reset();
        mvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @AfterEach
    public void tearDown() {
        testDatabase.clear();
    }


    protected String adminAuthHeader() {
        return authHeader("admin", Set.of(adminRole));
    }

    protected String authHeader(String username) {
        return authHeader(username, Set.of());
    }

    protected String authHeader(String username, Set<String> roles) {
        return "Bearer " + jwtGenerator.generateJWT(username, roles);
    }


}
