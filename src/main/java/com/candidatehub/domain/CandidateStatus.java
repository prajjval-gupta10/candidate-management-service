package com.candidatehub.domain;

/**
 * Pipeline stage of a candidate in the recruitment workflow.
 */
public enum CandidateStatus {
    NEW,
    SCREENING,
    INTERVIEWING,
    OFFERED,
    HIRED,
    REJECTED,
    WITHDRAWN
}
