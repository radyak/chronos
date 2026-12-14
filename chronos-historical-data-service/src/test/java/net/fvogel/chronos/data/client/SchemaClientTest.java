package net.fvogel.chronos.data.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SchemaClientTest {

    private MockRestServiceServer server;
    private SchemaClient client;

    @BeforeEach
    void setup() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new SchemaClient(builder, "schema", 8090, "/api/schema");
    }

    @Test
    void requestsTypeByKey() {
        server.expect(requestTo("http://schema:8090/api/schema/Person"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        client.getType("Person");

        server.verify();
    }

    @Test
    void encodesTypeAsOnePathSegment() {
        server.expect(requestTo("http://schema:8090/api/schema/..%2Fadmin%3Fx%3D%7By%7D"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        client.getType("../admin?x={y}");

        server.verify();
    }
}
