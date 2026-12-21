package com.candidatehub.controller;

import com.candidatehub.config.ApiKeyAuthFilter;
import com.candidatehub.config.RequestCorrelationFilter;
import com.candidatehub.repository.CandidateRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CandidateIntegrationTest {

    private static final String API_KEY = "test-api-key";
    private static final String BASE_URL = "/api/v1/candidates";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CandidateRepository candidateRepository;

    @BeforeEach
    void cleanDatabase() {
        candidateRepository.deleteAll();
    }

    @Test
    void security_rejectsMissingOrInvalidApiKeyAndAllowsPublicEndpoints() throws Exception {
        mockMvc.perform(get(BASE_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists(RequestCorrelationFilter.REQUEST_ID_HEADER))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        mockMvc.perform(get(BASE_URL).header(ApiKeyAuthFilter.API_KEY_HEADER, "wrong-key"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
    }

    @Test
    void fullCrudLifecycle_persistsUpdatesTransitionsStatusAndDeletes() throws Exception {
        String createPayload = """
                {
                  "firstName": "Aarav",
                  "lastName": "Sharma",
                  "email": "Aarav.Sharma@Example.com",
                  "phone": "+91-9876543210",
                  "location": "Bengaluru, India",
                  "currentTitle": "Senior Backend Engineer",
                  "currentCompany": "FinCore",
                  "yearsOfExperience": 7,
                  "expectedSalary": 2800000.00,
                  "currency": "inr",
                  "noticePeriodDays": 30,
                  "availableFrom": "2026-06-01",
                  "source": "LINKEDIN",
                  "linkedinUrl": "https://linkedin.com/in/aarav",
                  "resumeUrl": "https://cdn.example.com/aarav.pdf",
                  "summary": "Java 21 and Spring Boot specialist.",
                  "skills": ["Java", "Spring Boot", "PostgreSQL"]
                }
                """;

        MvcResult createResult = mockMvc.perform(post(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .header(RequestCorrelationFilter.REQUEST_ID_HEADER, "req-create-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(header().string("ETag", "\"0\""))
                .andExpect(header().string(RequestCorrelationFilter.REQUEST_ID_HEADER, "req-create-1"))
                .andExpect(jsonPath("$.email").value("aarav.sharma@example.com"))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.version").value(0))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String id = createdJson.get("id").asText();

        // View
        mockMvc.perform(get(BASE_URL + "/" + id)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"0\""))
                .andExpect(jsonPath("$.fullName").value("Aarav Sharma"))
                .andExpect(jsonPath("$.skills", containsInAnyOrder("Java", "PostgreSQL", "Spring Boot")));

        // Full Update
        String updatePayload = """
                {
                  "firstName": "Aarav",
                  "lastName": "Sharma",
                  "email": "aarav.sharma@example.com",
                  "phone": "+91-9876543210",
                  "location": "Pune, India",
                  "currentTitle": "Staff Backend Engineer",
                  "currentCompany": "FinCore",
                  "yearsOfExperience": 8,
                  "expectedSalary": 3200000.00,
                  "currency": "INR",
                  "noticePeriodDays": 15,
                  "availableFrom": "2026-05-15",
                  "status": "INTERVIEWING",
                  "source": "LINKEDIN",
                  "linkedinUrl": "https://linkedin.com/in/aarav",
                  "resumeUrl": "https://cdn.example.com/aarav-v2.pdf",
                  "summary": "Updated summary",
                  "skills": ["JAVA", "Kafka", "PostgreSQL"],
                  "version": 0
                }
                """;

        mockMvc.perform(put(BASE_URL + "/" + id)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"1\""))
                .andExpect(jsonPath("$.location").value("Pune, India"))
                .andExpect(jsonPath("$.yearsOfExperience").value(8))
                .andExpect(jsonPath("$.status").value("INTERVIEWING"))
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.skills", containsInAnyOrder("JAVA", "Kafka", "PostgreSQL")));

        // Patch Status
        mockMvc.perform(patch(BASE_URL + "/" + id + "/status")
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "OFFERED", "version": 1}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OFFERED"))
                .andExpect(jsonPath("$.version").value(2));

        // Stale optimistic lock check on PUT and PATCH
        mockMvc.perform(put(BASE_URL + "/" + id)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("OPTIMISTIC_LOCK_CONFLICT"));

        mockMvc.perform(patch(BASE_URL + "/" + id + "/status")
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "HIRED", "version": 0}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("OPTIMISTIC_LOCK_CONFLICT"));

        // Delete
        mockMvc.perform(delete(BASE_URL + "/" + id)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY))
                .andExpect(status().isNoContent());

        // Verify deleted
        mockMvc.perform(get(BASE_URL + "/" + id)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(delete(BASE_URL + "/" + id)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY))
                .andExpect(status().isNotFound());
    }

    @Test
    void searchAndMultiCriteriaFilter_paginatesSortsAndFiltersAccurately() throws Exception {
        createCandidate("Elena", "Rostova", "elena@example.com", "San Francisco, US", 10,
                "190000.00", "USD", "OFFERED", "REFERRAL", List.of("Java", "Kubernetes", "AWS"));
        createCandidate("Marcus", "Chen", "marcus@example.com", "London, UK", 4,
                "78000.00", "GBP", "SCREENING", "CAREER_PORTAL", List.of("Java", "React"));
        createCandidate("Priya", "Nair", "priya@example.com", "Bengaluru, India", 6,
                "120000.00", "USD", "INTERVIEWING", "LINKEDIN", List.of("Java", "Spring Boot", "Kafka"));

        // Keyword + multi-status + experience + ALL skills
        mockMvc.perform(get(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .param("q", "kafka")
                        .param("status", "INTERVIEWING,OFFERED")
                        .param("minExperience", "5")
                        .param("skills", "java,spring boot")
                        .param("skillMatchMode", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value("priya@example.com"));

        // ANY skill + pagination + sorting
        mockMvc.perform(get(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .param("skills", "kubernetes,react")
                        .param("skillMatchMode", "ANY")
                        .param("page", "0")
                        .param("size", "1")
                        .param("sort", "yearsOfExperience,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].email").value("elena@example.com"));

        // Salary range + currency + location + source filter
        mockMvc.perform(get(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .param("minExpectedSalary", "100000")
                        .param("maxExpectedSalary", "150000")
                        .param("currency", "usd")
                        .param("location", "bengaluru")
                        .param("source", "LINKEDIN,REFERRAL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value("priya@example.com"));

        // Empty search result
        mockMvc.perform(get(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .param("q", "nonexistent-skill-xyz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void errorHandling_handlesValidationMalformedJsonDuplicatesAndInvalidParams() throws Exception {
        // Validation errors + cross-field salary/currency rule
        mockMvc.perform(post(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "",
                                  "lastName": "Doe",
                                  "email": "not-an-email",
                                  "yearsOfExperience": -1,
                                  "expectedSalary": 50000,
                                  "source": "DIRECT",
                                  "linkedinUrl": "ftp://invalid",
                                  "skills": ["Java", ""]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.firstName").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.yearsOfExperience").exists())
                .andExpect(jsonPath("$.errors.linkedinUrl").exists());

        // Unknown JSON field
        mockMvc.perform(post(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Jane",
                                  "lastName": "Doe",
                                  "email": "jane@example.com",
                                  "yearsOfExperience": 3,
                                  "source": "DIRECT",
                                  "unexpectedField": true
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST_BODY"));

        // Invalid enum in body
        mockMvc.perform(post(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Jane",
                                  "lastName": "Doe",
                                  "email": "jane@example.com",
                                  "yearsOfExperience": 3,
                                  "source": "UNKNOWN_CHANNEL"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST_BODY"));

        // Invalid UUID path parameter
        mockMvc.perform(get(BASE_URL + "/not-a-uuid")
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_PARAMETER"));

        // Invalid sort field & invalid range
        mockMvc.perform(get(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .param("sort", "nonExistentField,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));

        mockMvc.perform(get(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .param("minExperience", "8")
                        .param("maxExperience", "2"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));

        // Duplicate email -> 409 Conflict
        createCandidate("Jane", "Doe", "jane@example.com", "NY", 3,
                null, null, "NEW", "DIRECT", List.of("Java"));
        mockMvc.perform(post(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Jane",
                                  "lastName": "Duplicate",
                                  "email": "JANE@example.com",
                                  "yearsOfExperience": 4,
                                  "source": "DIRECT"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DUPLICATE_RESOURCE"));

        // Malformed JSON syntax
        mockMvc.perform(post(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{bad json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST_BODY"));

        // Invalid enum in query param
        mockMvc.perform(get(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .param("status", "INVALID_STATUS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_PARAMETER"));

        // Update/Patch non-existent candidate -> 404
        String missingId = "00000000-0000-0000-0000-000000000099";
        mockMvc.perform(patch(BASE_URL + "/" + missingId + "/status")
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status": "SCREENING"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"));

        // Non-existent API route -> 404 ENDPOINT_NOT_FOUND
        mockMvc.perform(get("/api/v1/unknown-endpoint")
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("ENDPOINT_NOT_FOUND"));

        // Oversized page request -> 400 INVALID_FILTER
        mockMvc.perform(get(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .param("size", "150"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));

        // Method not allowed & unsupported media type
        mockMvc.perform(post(BASE_URL + "/00000000-0000-0000-0000-000000000001")
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.errorCode").value("METHOD_NOT_ALLOWED"));

        mockMvc.perform(post(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("hello"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.errorCode").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    private void createCandidate(
            String firstName,
            String lastName,
            String email,
            String location,
            int experience,
            String salary,
            String currency,
            String status,
            String source,
            List<String> skills) throws Exception {

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("firstName", firstName);
        body.put("lastName", lastName);
        body.put("email", email);
        body.put("location", location);
        body.put("yearsOfExperience", experience);
        if (salary != null) {
            body.put("expectedSalary", new BigDecimal(salary));
            body.put("currency", currency);
        }
        body.put("status", status);
        body.put("source", source);
        body.put("skills", skills);
        String payload = objectMapper.writeValueAsString(body);

        MvcResult result = mockMvc.perform(post(BASE_URL)
                        .header(ApiKeyAuthFilter.API_KEY_HEADER, API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn();
        assertThat(result.getResponse().getContentAsString()).isNotBlank();
    }
}
