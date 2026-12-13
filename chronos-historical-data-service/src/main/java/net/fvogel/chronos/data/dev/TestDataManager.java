package net.fvogel.chronos.data.dev;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Seeds an empty local database with test data on startup (profile {@code test-data}, used by docker-compose).
 * Integration tests seed their container themselves.
 */
@Profile("test-data")
@Component
public class TestDataManager {

    private static final Logger logger = LoggerFactory.getLogger(TestDataManager.class);

    private final Neo4jClient neo4jClient;

    public TestDataManager(Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void importTestData() throws InterruptedException, IOException {
        waitForDatabase();

        long count = getDatabaseCount();

        if (count == 0) {
            run("/testdata/testdata.cql");
            logger.info("Successfully imported test data");
        } else {
            logger.info("Database already contained {} entries, no test data imported", count);
        }
    }

    private long getDatabaseCount() {
        return neo4jClient.query("MATCH (n) RETURN count(n) AS c")
                .fetchAs(Long.class)
                .one()
                .orElse(0L);
    }

    private void run(String script) throws IOException {
        String cypher = new String(getClass().getResourceAsStream(script).readAllBytes(), StandardCharsets.UTF_8);
        neo4jClient.query(cypher).run();
    }

    private void waitForDatabase() throws InterruptedException {
        int maxAttempts = 30;
        Duration delay = Duration.ofSeconds(2);

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                neo4jClient.query("RETURN 1").run();
                return;
            } catch (Exception ex) {
                if (attempt == maxAttempts) {
                    throw new IllegalStateException("Neo4j not ready after retries", ex);
                }

                Thread.sleep(delay.toMillis());
            }
        }
    }
}
