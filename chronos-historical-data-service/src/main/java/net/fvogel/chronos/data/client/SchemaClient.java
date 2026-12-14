package net.fvogel.chronos.data.client;

import net.fvogel.chronos.commons.model.schema.SchemaResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

@Service
public class SchemaClient {

    private final RestClient restClient;
    private final UriComponentsBuilder typeUri;

    @Autowired
    public SchemaClient(
            @Value("${app.schema.client.host}") String host,
            @Value("${app.schema.client.port}") int port,
            @Value("${app.schema.client.basepath}") String basepath
    ) {
        this(RestClient.builder(), host, port, basepath);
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

    /**
     * @param type The type key; client input, so it is encoded as one path segment
     */
    public SchemaResponse getType(String type) {
        URI uri = typeUri.cloneBuilder().encode().buildAndExpand(type).toUri();
        return this.restClient.get()
                .uri(uri)
                .retrieve()
                .body(SchemaResponse.class);
    }

}
