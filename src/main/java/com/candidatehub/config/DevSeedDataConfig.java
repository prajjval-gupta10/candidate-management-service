package com.candidatehub.config;

import com.candidatehub.domain.CandidateSource;
import com.candidatehub.domain.CandidateStatus;
import com.candidatehub.dto.CreateCandidateRequest;
import com.candidatehub.repository.CandidateRepository;
import com.candidatehub.service.CandidateService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Seeds sample candidates when running in the {@code dev} profile with an empty database.
 */
@Configuration
@Profile("dev")
public class DevSeedDataConfig {

    private static final Logger log = LoggerFactory.getLogger(DevSeedDataConfig.class);

    @Bean
    CommandLineRunner seedDevCandidates(CandidateRepository repository, CandidateService service) {
        return args -> {
            if (repository.count() > 0) {
                return;
            }
            List<CreateCandidateRequest> samples = List.of(
                    new CreateCandidateRequest(
                            "Aarav", "Sharma", "aarav.sharma@example.com", "+91-9876543210",
                            "Bengaluru, India", "Senior Backend Engineer", "FinCore Systems", 7,
                            new BigDecimal("2800000.00"), "INR", 30, LocalDate.now().plusDays(30),
                            CandidateStatus.INTERVIEWING, CandidateSource.LINKEDIN,
                            "https://linkedin.com/in/aarav-sharma", "https://cdn.example.com/resumes/aarav.pdf",
                            "Distributed systems engineer specializing in Java 21, Spring Boot, and Kafka.",
                            List.of("Java", "Spring Boot", "PostgreSQL", "Kafka", "Docker")),
                    new CreateCandidateRequest(
                            "Elena", "Rostova", "elena.rostova@example.com", "+1-415-555-0142",
                            "San Francisco, US", "Staff Platform Engineer", "CloudScale Inc", 10,
                            new BigDecimal("195000.00"), "USD", 15, LocalDate.now().plusDays(15),
                            CandidateStatus.OFFERED, CandidateSource.REFERRAL,
                            "https://linkedin.com/in/elena-rostova", "https://cdn.example.com/resumes/elena.pdf",
                            "Led multi-region Kubernetes and AWS platform architecture.",
                            List.of("Java", "Kubernetes", "AWS", "Terraform", "PostgreSQL")),
                    new CreateCandidateRequest(
                            "Marcus", "Chen", "marcus.chen@example.com", "+44-20-7946-0192",
                            "London, UK", "Full Stack Developer", "RetailFlow", 4,
                            new BigDecimal("78000.00"), "GBP", 60, LocalDate.now().plusDays(60),
                            CandidateStatus.SCREENING, CandidateSource.CAREER_PORTAL,
                            "https://linkedin.com/in/marcus-chen", null,
                            "Product-focused engineer experienced with TypeScript, React, and Java microservices.",
                            List.of("Java", "TypeScript", "React", "Spring Boot")),
                    new CreateCandidateRequest(
                            "Priya", "Nair", "priya.nair@example.com", "+91-9811122233",
                            "Hyderabad, India", "Software Engineer II", "DataPulse", 3,
                            new BigDecimal("1650000.00"), "INR", 45, LocalDate.now().plusDays(45),
                            CandidateStatus.NEW, CandidateSource.DIRECT,
                            null, "https://cdn.example.com/resumes/priya.pdf",
                            "Backend developer building event-driven ETL pipelines and REST APIs.",
                            List.of("Java", "Spring Boot", "Redis", "MySQL")),
                    new CreateCandidateRequest(
                            "David", "Kowalski", "david.kowalski@example.com", "+49-30-901820",
                            "Berlin, Germany", "Principal Architect", "EuroPay", 13,
                            new BigDecimal("135000.00"), "EUR", 90, LocalDate.now().plusDays(90),
                            CandidateStatus.INTERVIEWING, CandidateSource.AGENCY,
                            "https://linkedin.com/in/david-kowalski", null,
                            "Payments architect focused on high-throughput Java services and domain-driven design.",
                            List.of("Java", "Kafka", "PostgreSQL", "Elasticsearch", "Spring Boot"))
            );
            samples.forEach(service::createCandidate);
            log.info("Seeded {} sample candidates for dev profile", samples.size());
        };
    }
}
