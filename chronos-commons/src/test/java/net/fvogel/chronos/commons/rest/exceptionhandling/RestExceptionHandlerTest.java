package net.fvogel.chronos.commons.rest.exceptionhandling;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class RestExceptionHandlerTest {

    private final RestExceptionHandler handler = new RestExceptionHandler();

    @Test
    void invalidBodyResponseDoesNotExposeParserMessage() {
        HttpInputMessage body = new MockHttpInputMessage(new byte[0]);
        var ex = new HttpMessageNotReadableException(
                "JSON parse error: Cannot deserialize value of type `net.fvogel.chronos.Internal`", body);

        ResponseEntity<ErrorResponse> response = handler.handleJsonParsingError(ex, new MockHttpServletRequest());

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody().getMessage()).isEqualTo("Received invalid body");
    }
}
