package com.candidatehub.exception;

import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MissingServletRequestParameterException;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
        request = new MockHttpServletRequest("GET", "/api/v1/candidates");
    }

    @Test
    void handleOptimisticLockingFailure_returnsConflict() {
        ResponseEntity<ProblemDetail> response = handler.handleOptimisticLockConflict(
                new ObjectOptimisticLockingFailureException("Candidate", "123"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "OPTIMISTIC_LOCK_CONFLICT");
    }

    @Test
    void handleConstraintViolation_returnsBadRequest() {
        ResponseEntity<ProblemDetail> response = handler.handleConstraintViolation(
                new ConstraintViolationException("Invalid constraint", Set.of()), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "VALIDATION_FAILED");
    }

    @Test
    void handleMissingParam_returnsBadRequest() {
        ResponseEntity<ProblemDetail> response = handler.handleMissingParam(
                new MissingServletRequestParameterException("status", "CandidateStatus"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "MISSING_PARAMETER");
    }

    @Test
    void handleUnexpectedException_masksInternalDetails() {
        ResponseEntity<ProblemDetail> response = handler.handleUnexpectedException(
                new RuntimeException("sensitive internal DB detail"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getDetail()).doesNotContain("sensitive internal DB detail");
        assertThat(response.getBody().getProperties()).containsEntry("errorCode", "INTERNAL_ERROR");
    }
}
