package net.fvogel.chronos.schema.domain.schema.business;

import java.util.List;

/**
 * The type is valid by itself, but its key is already taken by another stored type.
 */
public class TypeConflictException extends ValidationException {
    public TypeConflictException(List<ValidationError> errors) {
        super(errors);
    }
}
