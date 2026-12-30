package net.fvogel.chronos.data.client;

import net.fvogel.chronos.commons.exception.RemoteServiceException;
import net.fvogel.chronos.commons.exception.RemoteServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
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

    @Test
    void returnsType() {
        server.expect(requestTo("http://schema:8090/api/schema/Person"))
                .andRespond(withSuccess("{\"meta\": {\"base\": \"Person\"}}", MediaType.APPLICATION_JSON));

        assertThat(client.getType("Person")).hasValueSatisfying(
                schema -> assertThat(schema.getMeta().getBase()).isEqualTo("Person"));
    }

    @Test
    void unknownTypeIsEmpty() {
        server.expect(requestTo("http://schema:8090/api/schema/Unknown"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThat(client.getType("Unknown")).isEmpty();
    }

    @Test
    void errorStatusIsRemoteServiceError() {
        server.expect(requestTo("http://schema:8090/api/schema/Person"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> client.getType("Person")).isInstanceOf(RemoteServiceException.class);
    }

    @Test
    void unreadableBodyIsRemoteServiceError() {
        server.expect(requestTo("http://schema:8090/api/schema/Person"))
                .andRespond(withSuccess("not json", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.getType("Person")).isInstanceOf(RemoteServiceException.class);
    }

    @Test
    void timeoutIsRemoteServiceUnavailable() {
        server.expect(requestTo("http://schema:8090/api/schema/Person"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(() -> client.getType("Person")).isInstanceOf(RemoteServiceUnavailableException.class);
    }
}
