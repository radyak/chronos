package net.fvogel.chronos.wiki.client;

import net.fvogel.chronos.commons.exception.RemoteServiceException;
import net.fvogel.chronos.commons.exception.RemoteServiceUnavailableException;
import net.fvogel.chronos.commons.lang.SupportedLanguage;
import net.fvogel.chronos.wiki.dto.WikipediaQueryResultDto;
import net.fvogel.chronos.wiki.dto.getentities.WikipediaEntityResultDto;
import net.fvogel.chronos.wiki.dto.search.WikipediaSearchResultDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/**
 * Client for the Wikipedia and Wikidata APIs.
 * <p>
 * User input only enters the URIs as URI variables, which are fully encoded: a title like {@code a&prop=x} stays one
 * parameter value instead of adding parameters to the call.
 */
@Service
public class WikipediaApiClient {

    private static final String USER_AGENT = "Chronos/0.0";
    private static final String WIKIPEDIA_API = "https://{lang}.wikipedia.org/w/api.php";
    private static final String WIKIDATA_API = "https://www.wikidata.org/w/api.php";

    private final RestClient restClient;

    @Autowired
    public WikipediaApiClient(
            @Value("${app.wiki.client.connect-timeout}") Duration connectTimeout,
            @Value("${app.wiki.client.read-timeout}") Duration readTimeout
    ) {
        this(RestClient.builder().requestFactory(requestFactory(connectTimeout, readTimeout)));
    }

    /** For tests, to bind a mock server to the builder. */
    WikipediaApiClient(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    private static JdkClientHttpRequestFactory requestFactory(Duration connectTimeout, Duration readTimeout) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(connectTimeout).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        return requestFactory;
    }


    /**
     * Finds wikipedia articles with main data (title, thumbnail, QID - no content) by title (interpreted by language).
     *
     * @param title        The title or title part to search
     * @param lang         The language that the title is to be interpreted as & to search for
     * @param resultOffset (optional) An offset, to start results at a later index (for pagination; wiki API returns 10 results by default)
     * @return The search result DTO of wikipedia articles
     */
    public WikipediaSearchResultDto searchWikipediaArticleInfos(String title, SupportedLanguage lang, Integer resultOffset) {
        URI uri = UriComponentsBuilder.fromUriString(WIKIPEDIA_API)
                .queryParam("action", "query")
                .queryParam("generator", "search")
                .queryParam("gsrsearch", "{title}")
                .queryParam("format", "json")
                .queryParam("exlimit", "1")
                .queryParam("prop", "pageimages|info|pageprops")
                .queryParamIfPresent("gsroffset", Optional.ofNullable(resultOffset).filter(offset -> offset > 0))
                .encode()
                .buildAndExpand(Map.of("lang", lang, "title", title))
                .toUri();
        return get(uri, WikipediaSearchResultDto.class);
    }


    /**
     * Loads a Wikipedia entity by QID
     *
     * @param qid  The QID
     * @param lang The language; used as sitefilter
     * @return The found entity
     */
    public WikipediaEntityResultDto getEntityByQid(String qid, SupportedLanguage lang) {
        URI uri = UriComponentsBuilder.fromUriString(WIKIDATA_API)
                .queryParam("action", "wbgetentities")
                .queryParam("prop", "sitelinks")
                .queryParam("format", "json")
                .queryParam("ids", "{qid}")
                .queryParam("sitefilter", "{lang}wiki")
                .encode()
                .buildAndExpand(Map.of("qid", qid, "lang", lang))
                .toUri();
        return get(uri, WikipediaEntityResultDto.class);
    }


    /**
     * Loads a Wikipedia article by title
     *
     * @param title The title
     * @param lang  The language that the title is to be interpreted as & to search for
     * @return The query result
     */
    public WikipediaQueryResultDto queryWikipediaArticleByTitle(String title, SupportedLanguage lang) {
        URI uri = UriComponentsBuilder.fromUriString(WIKIPEDIA_API)
                .queryParam("action", "query")
                .queryParam("prop", "extracts|pageimages|info")
                .queryParam("inprop", "url")
                .queryParam("exsentences", "10")
                .queryParam("exlimit", "1")
                .queryParam("explaintext", "1")
                .queryParam("format", "json")
                .queryParam("pithumbsize", "300")
                .queryParam("titles", "{title}")
                .encode()
                .buildAndExpand(Map.of("lang", lang, "title", title))
                .toUri();
        return get(uri, WikipediaQueryResultDto.class);
    }

    /**
     * @throws RemoteServiceUnavailableException if the API can't be reached in time
     * @throws RemoteServiceException            if the API answers with an error or an unreadable body
     */
    private <T> T get(URI uri, Class<T> responseType) {
        try {
            return this.restClient.get()
                    .uri(uri)
                    .header("User-Agent", USER_AGENT)
                    .retrieve()
                    .body(responseType);
        } catch (ResourceAccessException e) {
            throw new RemoteServiceUnavailableException("Wikimedia API not reachable: " + e.getMessage(), e);
        } catch (RestClientException e) {
            throw new RemoteServiceException("Wikimedia API failed: " + e.getMessage(), e);
        }
    }

}
