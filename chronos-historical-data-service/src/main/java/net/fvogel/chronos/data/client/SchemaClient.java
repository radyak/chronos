package net.fvogel.chronos.data.client;

import net.fvogel.chronos.commons.exception.RemoteServiceException;
import net.fvogel.chronos.commons.exception.RemoteServiceUnavailableException;
import net.fvogel.chronos.commons.model.schema.SchemaResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Optional;

@Service
public class SchemaClient {

    private final RestClient restClient;
    private final UriComponentsBuilder typeUri;

    @Autowired
    public SchemaClient(
            @Value("${app.schema.client.host}") String host,
            @Value("${app.schema.client.port}") int port,
            @Value("${app.schema.client.basepath}") String basepath,
            @Value("${app.schema.client.connect-timeout}") Duration connectTimeout,
            @Value("${app.schema.client.read-timeout}") Duration readTimeout
    ) {
        this(RestClient.builder().requestFactory(requestFactory(connectTimeout, readTimeout)), host, port, basepath);
    }

    /** For tests, to bind a mock server to the builder. */
    SchemaClient(RestClient.Builder restClientBuilder, String host, int port, String basepath) {
        this.restClient = restClientBuilder.build();
        this.typeUri = UriComponentsBuilder.newInstance()
                .scheme("http")
                .host(host)
                .port(port)
                .path(basepath)
                .pathSegment("{type}");
    }

    private static JdkClientHttpRequestFactory requestFactory(Duration connectTimeout, Duration readTimeout) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(connectTimeout).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        return requestFactory;
    }

    /**
     * @param type The type key; client input, so it is encoded as one path segment
     * @return The type with its neighbourhood, or empty if the schema service doesn't know the type
     * @throws RemoteServiceUnavailableException if the schema service can't be reached in time
     * @throws RemoteServiceException            if the schema service answers with an error or an unreadable body
     */
    public Optional<SchemaResponse> getType(String type) {
        URI uri = typeUri.cloneBuilder().encode().buildAndExpand(type).toUri();
        try {
            return this.restClient.get()
                    .uri(uri)
                    .exchange((request, response) -> {
                        if (response.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) {
                            return Optional.empty();
                        }
                        if (response.getStatusCode().isError()) {
                            throw new RemoteServiceException(
                                    "Schema service answered " + response.getStatusCode() + " for type " + type, null);
                        }
                        return Optional.ofNullable(response.bodyTo(SchemaResponse.class));
                    });
        } catch (ResourceAccessException e) {
            throw new RemoteServiceUnavailableException("Schema service not reachable: " + e.getMessage(), e);
        } catch (RestClientException e) {
            throw new RemoteServiceException("Schema service response not readable: " + e.getMessage(), e);
        }
    }

}
