package ru.ystu.analysis.output.integration.repository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.ystu.analysis.output.model.AnalysisResults;
import ru.ystu.analysis.output.model.RequestType;
import ru.ystu.analysis.output.model.Status;
import ru.ystu.analysis.output.repository.AnalysisResultsRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class AnalysisResultsRepositoryTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:15-alpine")
                    .withDatabaseName("output_integration_test")
                    .withUsername("test")
                    .withPassword("test");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        registry.add("spring.liquibase.enabled", () -> "true");
    }

    @Autowired
    private AnalysisResultsRepository repository;

    @BeforeEach
    void prepareDatabase() {
        repository.deleteAll();
    }

    @Test
    void shouldSaveAndFindResultByRequestIdAndUserId() {
        UUID requestId = UUID.randomUUID();

        AnalysisResults entity = new AnalysisResults();
        entity.setRequestId(requestId);
        entity.setUserId(42L);
        entity.setStatus(Status.PROCESSING);
        entity.setRequestType(RequestType.PREDICTION);
        entity.setCreatedAt(Instant.now());

        repository.saveAndFlush(entity);

        Optional<AnalysisResults> result =
                repository.findByRequestIdAndUserId(requestId, 42L);

        assertTrue(result.isPresent());
        assertEquals(requestId, result.get().getRequestId());
        assertEquals(42L, result.get().getUserId());
        assertEquals(Status.PROCESSING, result.get().getStatus());
        assertEquals(RequestType.PREDICTION, result.get().getRequestType());
    }

    @Test
    void shouldNotFindResultForAnotherUser() {
        UUID requestId = UUID.randomUUID();

        AnalysisResults entity = new AnalysisResults();
        entity.setRequestId(requestId);
        entity.setUserId(42L);
        entity.setStatus(Status.PROCESSING);
        entity.setRequestType(RequestType.ANALYSIS);
        entity.setCreatedAt(Instant.now());

        repository.saveAndFlush(entity);

        Optional<AnalysisResults> result =
                repository.findByRequestIdAndUserId(requestId, 99L);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldSaveCompletedJsonResult() {
        UUID requestId = UUID.randomUUID();

        AnalysisResults entity = new AnalysisResults();
        entity.setRequestId(requestId);
        entity.setUserId(42L);
        entity.setStatus(Status.COMPLETED);
        entity.setRequestType(RequestType.PREDICTION);
        entity.setCreatedAt(Instant.now());
        entity.setCompletedAt(Instant.now());
        entity.setResultData("""
                {
                  "predicted_sales": 300.00,
                  "platform": "VK",
                  "planned_costs": 100.00
                }
                """);

        repository.saveAndFlush(entity);

        AnalysisResults saved =
                repository.findById(requestId).orElseThrow();

        assertEquals(Status.COMPLETED, saved.getStatus());
        assertTrue(saved.getResultData().contains("VK"));
        assertTrue(saved.getCompletedAt() != null);
    }
}
