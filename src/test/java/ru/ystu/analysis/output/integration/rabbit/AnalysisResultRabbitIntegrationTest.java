package ru.ystu.analysis.output.integration.rabbit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.ystu.analysis.output.model.AnalysisResults;
import ru.ystu.analysis.output.model.RequestType;
import ru.ystu.analysis.output.model.Status;
import ru.ystu.analysis.output.repository.AnalysisResultsRepository;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@Testcontainers
@Import(AnalysisResultRabbitIntegrationTest.RabbitTestConfiguration.class)
class AnalysisResultRabbitIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:15-alpine")
                    .withDatabaseName("output_integration_test")
                    .withUsername("test")
                    .withPassword("test");

    @Container
    static RabbitMQContainer rabbit =
            new RabbitMQContainer("rabbitmq:3-management-alpine");

    @DynamicPropertySource
    static void integrationProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);

        registry.add("spring.rabbitmq.host", rabbit::getHost);
        registry.add("spring.rabbitmq.port", rabbit::getAmqpPort);
        registry.add("spring.rabbitmq.username", rabbit::getAdminUsername);
        registry.add("spring.rabbitmq.password", rabbit::getAdminPassword);

        registry.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        registry.add("spring.liquibase.enabled", () -> "true");

        registry.add(
                "jwt.secret",
                () -> "integration-test-secret-at-least-32-characters-long"
        );

        registry.add(
                "rabbitmq.exchange.results",
                () -> "results.integration.exchange"
        );

        registry.add(
                "rabbitmq.queue.results",
                () -> "results.integration.queue"
        );

        registry.add(
                "rabbitmq.routing-key.analysis-res",
                () -> "analysis.result.integration.key"
        );

        registry.add(
                "rabbitmq.routing-key.predict-res",
                () -> "predict.result.integration.key"
        );
    }

    @Autowired
    private AnalysisResultsRepository repository;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private RabbitAdmin rabbitAdmin;

    @Autowired
    private ObjectMapper objectMapper;


    private static final String EXCHANGE =
            "results.integration.exchange";

    private static final String QUEUE =
            "results.integration.queue";

    private static final String PREDICT_ROUTING_KEY =
            "predict.result.integration.key";

    private static final String ANALYSIS_ROUTING_KEY =
            "analysis.result.integration.key";

    @TestConfiguration(proxyBeanMethods = false)
    static class RabbitTestConfiguration {

        @Bean
        RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
            return new RabbitAdmin(connectionFactory);
        }
    }

    @BeforeEach
    void prepareRabbitAndDatabase() {
        repository.deleteAll();

        DirectExchange exchange =
                new DirectExchange(EXCHANGE, true, false);

        Queue queue =
                new Queue(QUEUE, true, false, false);

        rabbitAdmin.declareExchange(exchange);
        rabbitAdmin.declareQueue(queue);

        rabbitAdmin.purgeQueue(QUEUE, true);

        rabbitAdmin.declareBinding(
                BindingBuilder
                        .bind(queue)
                        .to(exchange)
                        .with(PREDICT_ROUTING_KEY)
        );

        rabbitAdmin.declareBinding(
                BindingBuilder
                        .bind(queue)
                        .to(exchange)
                        .with(ANALYSIS_ROUTING_KEY)
        );

        await()
                .atMost(10, TimeUnit.SECONDS)
                .pollInterval(100, TimeUnit.MILLISECONDS)
                .until(() ->
                        rabbitAdmin.getQueueProperties(QUEUE) != null
                );
    }

    @Test
    void shouldProcessPredictionMessageAndSaveCompletedResult() {
        UUID requestId = UUID.randomUUID();

        AnalysisResults placeholder = new AnalysisResults();
        placeholder.setRequestId(requestId);
        placeholder.setUserId(42L);
        placeholder.setStatus(Status.PROCESSING);
        placeholder.setRequestType(RequestType.PREDICTION);
        placeholder.setCreatedAt(Instant.now());

        repository.saveAndFlush(placeholder);

        Map<String, Object> payload = Map.of(
                "request_id", requestId.toString(),
                "action", "PREDICTION",
                "status", "SUCCESS",
                "predicted_sales", 300.00,
                "platform", "VK",
                "planned_costs", 100.00
        );

        JsonNode message =
                objectMapper.valueToTree(payload);

        rabbitTemplate.convertAndSend(
                EXCHANGE,
                PREDICT_ROUTING_KEY,
                message
        );

        await()
                .atMost(30, TimeUnit.SECONDS)
                .pollInterval(250, TimeUnit.MILLISECONDS)
                .untilAsserted(() -> {
                    AnalysisResults result =
                            repository.findById(requestId).orElseThrow();

                    assertEquals(Status.COMPLETED, result.getStatus());
                    assertNotNull(result.getCompletedAt());
                    assertNotNull(result.getResultData());

                    JsonNode resultData =
                            objectMapper.readTree(result.getResultData());

                    assertEquals(
                            "VK",
                            resultData.get("platform").asText()
                    );

                    assertEquals(
                            300.00,
                            resultData
                                    .get("predicted_sales")
                                    .doubleValue()
                    );

                    assertEquals(
                            100.00,
                            resultData
                                    .get("planned_costs")
                                    .doubleValue()
                    );
                });
    }

    @Test
    void shouldProcessAnalysisMessageAndSaveCompletedResult() {
        UUID requestId = UUID.randomUUID();

        AnalysisResults placeholder = new AnalysisResults();
        placeholder.setRequestId(requestId);
        placeholder.setUserId(42L);
        placeholder.setStatus(Status.PROCESSING);
        placeholder.setRequestType(RequestType.ANALYSIS);
        placeholder.setCreatedAt(Instant.now());

        repository.saveAndFlush(placeholder);

        Map<String, Object> payload = Map.of(
                "request_id", requestId.toString(),
                "user_id", 42L,
                "action", "ANALYSIS",
                "status", "SUCCESS",
                "data", Map.of(
                        "platforms_analysis", List.of(),
                        "all_data_analysis", Map.of(
                                "scope", "all_platforms",
                                "correlation_coefficient", 0.75,
                                "visualization_data", Map.of(
                                        "scatter_plot", List.of(
                                                List.of(100.00, 200.00),
                                                List.of(250.00, 500.00)
                                        ),
                                        "time_series_costs", List.of(
                                                List.of("2026-01-01"),
                                                List.of(100.00)
                                        ),
                                        "time_series_sales", List.of(
                                                List.of("2026-01-01"),
                                                List.of(250.00)
                                        )
                                )
                        )
                )
        );

        JsonNode message =
                objectMapper.valueToTree(payload);

        rabbitTemplate.convertAndSend(
                EXCHANGE,
                ANALYSIS_ROUTING_KEY,
                message
        );

        await()
                .atMost(30, TimeUnit.SECONDS)
                .pollInterval(250, TimeUnit.MILLISECONDS)
                .untilAsserted(() -> {
                    AnalysisResults result =
                            repository.findById(requestId).orElseThrow();

                    assertEquals(Status.COMPLETED, result.getStatus());
                    assertNotNull(result.getCompletedAt());
                    assertNotNull(result.getResultData());

                    JsonNode data =
                            objectMapper.readTree(result.getResultData());

                    assertEquals(
                            "all_platforms",
                            data
                                    .get("all_data_analysis")
                                    .get("scope")
                                    .asText()
                    );
                });
    }
}