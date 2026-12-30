package net.fvogel.chronos.wiki.client;

import net.fvogel.chronos.commons.exception.RemoteServiceException;
import net.fvogel.chronos.commons.exception.RemoteServiceUnavailableException;
import net.fvogel.chronos.commons.lang.SupportedLanguage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class WikipediaApiClientTest {

    /** Would add parameters and break URI template parsing if it were concatenated into the URI. */
    private static final String HOSTILE_TITLE = "Otho & Co?{x}=1#";
    private static final String ENCODED_HOSTILE_TITLE = "Otho%20%26%20Co%3F%7Bx%7D%3D1%23";

    private MockRestServiceServer server;
    private WikipediaApiClient client;

    @BeforeEach
    void setup() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new WikipediaApiClient(builder);
    }

    @Test
    void searchEncodesTitle() {
        expectRequest("https://de.wikipedia.org/w/api.php?", "&gsrsearch=" + ENCODED_HOSTILE_TITLE + "&");

        client.searchWikipediaArticleInfos(HOSTILE_TITLE, SupportedLanguage.DE, null);

        server.verify();
    }

    @Test
    void searchAddsOffsetOnlyIfPositive() {
        server.expect(requestTo(containsString("&gsroffset=20"))).andRespond(emptyJson());
        server.expect(requestTo(not(containsString("gsroffset")))).andRespond(emptyJson());

        client.searchWikipediaArticleInfos("Otho", SupportedLanguage.EN, 20);
        client.searchWikipediaArticleInfos("Otho", SupportedLanguage.EN, 0);

        server.verify();
    }

    @Test
    void entityQueryEncodesQid() {
        expectRequest("https://www.wikidata.org/w/api.php?", "&ids=Q1%26sitefilter%3Dx&sitefilter=itwiki");

        client.getEntityByQid("Q1&sitefilter=x", SupportedLanguage.IT);

        server.verify();
    }

    @Test
    void articleQueryEncodesTitle() {
        expectRequest("https://en.wikipedia.org/w/api.php?", "&titles=" + ENCODED_HOSTILE_TITLE);

        client.queryWikipediaArticleByTitle(HOSTILE_TITLE, SupportedLanguage.EN);

        server.verify();
    }

    @Test
    void errorStatusIsRemoteServiceError() {
        server.expect(requestTo(startsWith("https://www.wikidata.org/"))).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> client.getEntityByQid("Q1", SupportedLanguage.EN)).isInstanceOf(RemoteServiceException.class);
    }

    @Test
    void timeoutIsRemoteServiceUnavailable() {
        server.expect(requestTo(startsWith("https://www.wikidata.org/")))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(() -> client.getEntityByQid("Q1", SupportedLanguage.EN))
                .isInstanceOf(RemoteServiceUnavailableException.class);
    }

    private void expectRequest(String prefix, String encodedPart) {
        server.expect(requestTo(allOf(startsWith(prefix), containsString(encodedPart)))).andRespond(emptyJson());
    }

    private static ResponseCreator emptyJson() {
        return withSuccess("{}", MediaType.APPLICATION_JSON);
    }
}
