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
import static net.fvogel.chronos.data.model.validation.ValidationConstraint.CORRECT_TYPE;
import static org.assertj.core.api.Assertions.assertThat;

class IsCorrectTypeValidationRuleTest {

    private final IsCorrectTypeValidationRule rule = new IsCorrectTypeValidationRule();

    /** Per type: a valid and an invalid single value. ENUM values are checked by IsAllowedValuesValidationRule. */
    static Stream<Arguments> values() {
        return Stream.of(
                Arguments.of(STRING, "Vespasian", 17),
                Arguments.of(NUMBER, 178, "178"),
                Arguments.of(WIKIQID, "Q1234", "P1234"),
                Arguments.of(DATENOTATION, "-44-03-15", "15 March 44 BC")
        );
    }

    @ParameterizedTest
    @MethodSource("values")
    void acceptsValidScalar(AttributeType type, Object valid, Object invalid) {
        assertThat(validate(type, false, valid)).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("values")
    void rejectsInvalidScalar(AttributeType type, Object valid, Object invalid) {
        assertThat(validate(type, false, invalid))
                .containsExactly(new ValidationError("attr", CORRECT_TYPE, invalid));
    }

    @ParameterizedTest
    @MethodSource("values")
    void acceptsArrayOfValidValues(AttributeType type, Object valid, Object invalid) {
        assertThat(validate(type, true, List.of(valid, valid))).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("values")
    void rejectsInvalidElementOfArray(AttributeType type, Object valid, Object invalid) {
        assertThat(validate(type, true, List.of(valid, invalid)))
                .containsExactly(new ValidationError("attr", CORRECT_TYPE, invalid));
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
