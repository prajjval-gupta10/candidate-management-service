package com.candidatehub.exception;

/**
 * Thrown when search, filter, or sort parameters are semantically invalid.
 */
public class InvalidFilterException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidFilterException(String message) {
        super(message);
    }
}
