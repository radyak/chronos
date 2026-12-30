package net.fvogel.chronos.commons.rest.exceptionhandling;

import net.fvogel.chronos.commons.exception.RemoteServiceException;
import net.fvogel.chronos.commons.exception.RemoteServiceUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Map;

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

    @Test
    void unknownPathIsNotFound() {
        var ex = new NoResourceFoundException(HttpMethod.GET, "/api/unknown", "api/unknown");

        ResponseEntity<ErrorResponse> response = handler.handleNoResource(ex, new MockHttpServletRequest());

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody().getMessage()).isEqualTo("Resource not found");
    }

    @Test
    void sizeErrorReportsBounds() throws Exception {
        var response = handler.handleDataValidationError(
                validationError(new Object[]{"key", 64, 3}), new MockHttpServletRequest());

        assertThat(response.getBody().getErrors().getFirst().getArguments()).isEqualTo(Map.of("min", 3, "max", 64));
    }

    @Test
    void sizeErrorWithUnexpectedArgumentsHasNoBounds() throws Exception {
        var response = handler.handleDataValidationError(
                validationError(new Object[]{"key", "64"}), new MockHttpServletRequest());

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody().getErrors().getFirst().getArguments()).isEmpty();
    }

    @Test
    void remoteErrorIsBadGatewayWithoutDetails() {
        var ex = new RemoteServiceException("SDS answered 500: internal detail", null);

        ResponseEntity<ErrorResponse> response = handler.handleRemoteServiceError(ex, new MockHttpServletRequest());

        assertThat(response.getStatusCode().value()).isEqualTo(502);
        assertThat(response.getBody().getMessage()).doesNotContain("internal detail");
    }

    @Test
    void unreachableRemoteIsServiceUnavailable() {
        var ex = new RemoteServiceUnavailableException("schema:8090 timed out", null);

        ResponseEntity<ErrorResponse> response = handler.handleRemoteServiceUnavailable(ex, new MockHttpServletRequest());

        assertThat(response.getStatusCode().value()).isEqualTo(503);
        assertThat(response.getBody().getMessage()).doesNotContain("schema:8090");
    }

    private static MethodArgumentNotValidException validationError(Object[] arguments) throws Exception {
        var bindingResult = new BeanPropertyBindingResult(new Object(), "type");
        bindingResult.addError(new FieldError("type", "key", "x", false, new String[]{"Size"}, arguments, "invalid length"));
        var parameter = new MethodParameter(RestExceptionHandlerTest.class.getDeclaredMethod("validationError", Object[].class), 0);
        return new MethodArgumentNotValidException(parameter, bindingResult);
    }
}
