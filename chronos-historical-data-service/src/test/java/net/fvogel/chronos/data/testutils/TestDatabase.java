package net.fvogel.chronos.data.testutils;

import org.springframework.data.neo4j.core.Neo4jClient;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Resets the shared Neo4j test container to the default test data before each integration test.
 */
public class TestDatabase {

    private static final String TEST_DATA_SCRIPT = "/testdata/testdata.cql";

    private final Neo4jClient neo4jClient;

    public TestDatabase(Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
    }

    public void reset() {
        clear();
        neo4jClient.query(loadScript(TEST_DATA_SCRIPT)).run();
    }

    public void clear() {
        neo4jClient.query("MATCH (n) DETACH DELETE n").run();
    }

    private static String loadScript(String path) {
        try (InputStream in = TestDatabase.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Test data script not found: " + path);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
