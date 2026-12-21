package com.candidatehub.exception;

/**
 * Thrown when creating or updating a resource violates a uniqueness rule.
 */
public class DuplicateResourceException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DuplicateResourceException(String message) {
        super(message);
    }
}
