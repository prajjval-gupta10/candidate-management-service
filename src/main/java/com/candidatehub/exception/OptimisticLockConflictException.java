package com.candidatehub.exception;

/**
 * Thrown when an update carries a stale entity version.
 */
public class OptimisticLockConflictException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public OptimisticLockConflictException(String message) {
        super(message);
    }
}
