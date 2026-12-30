package net.fvogel.chronos.data.service.validation.rules;

import net.fvogel.chronos.commons.model.schema.Attribute;
import net.fvogel.chronos.commons.model.schema.AttributeType;
import net.fvogel.chronos.commons.model.schema.Type;
import net.fvogel.chronos.data.model.internal.Entry;
import net.fvogel.chronos.data.model.validation.ValidationError;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Collection;
import java.util.List;
import java.util.stream.Stream;

import static net.fvogel.chronos.commons.model.schema.AttributeType.*;
import static net.fvogel.chronos.data.model.validation.ValidationConstraint.IS_ARRAY;
import static org.assertj.core.api.Assertions.assertThat;

class IsArrayValidationRuleTest {

    private final IsArrayValidationRule rule = new IsArrayValidationRule();

    /** Per type: a valid single value. */
    static Stream<Arguments> values() {
        return Stream.of(
                Arguments.of(STRING, "Vespasian"),
                Arguments.of(NUMBER, 178),
                Arguments.of(ENUM, "female"),
                Arguments.of(WIKIQID, "Q1234"),
                Arguments.of(DATENOTATION, "-44-03-15")
        );
    }

    @ParameterizedTest
    @MethodSource("values")
    void acceptsMatchingShapes(AttributeType type, Object value) {
        assertThat(validate(type, false, value)).isEmpty();
        assertThat(validate(type, true, List.of(value))).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("values")
    void rejectsScalarForArrayAttribute(AttributeType type, Object value) {
        assertThat(validate(type, true, value)).containsExactly(new ValidationError("attr", IS_ARRAY, value));
    }

    @ParameterizedTest
    @MethodSource("values")
    void rejectsArrayForScalarAttribute(AttributeType type, Object value) {
        List<Object> array = List.of(value);
        assertThat(validate(type, false, array)).containsExactly(new ValidationError("attr", IS_ARRAY, array));
    }

    private Collection<ValidationError> validate(AttributeType attributeType, boolean isArray, Object value) {
        Attribute attribute = new Attribute();
        attribute.setKey("attr");
        attribute.setType(attributeType);
        attribute.setIsArray(isArray);
        Type type = new Type();
        type.getAttributes().add(attribute);
        Entry entry = new Entry();
        entry.getAttributes().put("attr", value);
        return rule.validate(entry, type);
    }
}
