package net.fvogel.chronos.data.exception;

import net.fvogel.chronos.data.model.validation.ValidationError;

import java.util.Collection;

/**
 * The entry is valid by itself, but a unique value (e.g. the key) is already taken by another stored entry.
 */
public class EntryConflictException extends SchemaValidationException {
    public EntryConflictException(Collection<ValidationError> errors) {
        super(errors);
    }
}
