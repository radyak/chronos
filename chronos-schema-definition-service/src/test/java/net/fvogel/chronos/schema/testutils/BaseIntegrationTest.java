package net.fvogel.chronos.schema.testutils;

import com.fasterxml.jackson.databind.ObjectMapper;
import net.fvogel.chronos.commons.security.TestJwtGenerator;
import net.fvogel.chronos.schema.domain.schema.persistence.model.type.TypePO;
import net.fvogel.chronos.schema.domain.schema.persistence.repository.TypePORepository;
import net.fvogel.chronos.schema.shared.dev.TestDataManager;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.PostgreSQLContainer;

import java.io.IOException;
import java.util.Set;

/**
 * Base for all SDS integration tests.
 * <p>
 * Runs against the production persistence setup: a Postgres container (started once per JVM, stopped by
 * Testcontainers' Ryuk) with the schema created by Liquibase and validated by Hibernate.
 * <p>
 * Deliberately no {@code @Testcontainers}/{@code @Container}: that extension stops the container after each test class,
 * while Spring keeps the cached context pointing at the stopped container's port, so the next class fails.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestPropertySource(properties = {"spring.cache.type=NONE"})
public abstract class BaseIntegrationTest {

    /** Same version as the {@code schema-db} service in {@code docker-compose.yaml}. */
    private static final String POSTGRES_IMAGE = "postgres:18.1-alpine3.23";

    @ServiceConnection
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(POSTGRES_IMAGE);

    static {
        postgres.start();
    }

    protected final ObjectMapper objectMapper = new ObjectMapper();
    @Value("${app.auth.admin-role}")
    protected String adminRole;
    @Autowired
    protected TestJwtGenerator jwtGenerator;
    @Autowired
    protected TestDataManager testDataManager;
    @Autowired
    protected WebApplicationContext context;
    @Autowired
    protected TypePORepository typePORepository;
    @Autowired
    private TransactionTemplate transactionTemplate;
    protected MockMvc mvc;

    @BeforeEach
    public void setup() throws IOException {
        testDataManager.importTestData();
        mvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @AfterEach
    public void tearDown() {
        testDataManager.clearAll();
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

    protected ResultActions getType(String typeKey) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/schema/{key}", typeKey));
    }

    /**
     * Loads a type detached from the persistence context, with everything initialized that the tests send back as
     * request body.
     */
    protected TypePO loadType(String typeKey) {
        TypePO type = transactionTemplate.execute(status -> {
            TypePO loaded = typePORepository.findByKey(typeKey).orElseThrow();
            Hibernate.initialize(loaded.getAttributes());
            loaded.getRelations().forEach(relation -> {
                Hibernate.initialize(relation.getAttributes());
                Hibernate.initialize(relation.getTarget());
            });
            return loaded;
        });

        // Detached now, so these changes only shape the request body and are never flushed
        type.getRelations().forEach(relation -> {
            relation.setSource(null);
            TypePO newTarget = new TypePO();
            newTarget.setId(relation.getTarget().getId());
            relation.setTarget(newTarget);
        });
        return type;
    }

}
