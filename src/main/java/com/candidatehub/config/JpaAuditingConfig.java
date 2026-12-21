package com.candidatehub.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Enables JPA auditing for automatic creation and modification timestamps.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
