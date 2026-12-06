package ru.ystu.analysis.output.unit.listener;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.ystu.analysis.output.dto.analysis.request.PythonAnalysisRequestDto;
import ru.ystu.analysis.output.dto.predict.request.PredictionRequestDto;
import ru.ystu.analysis.output.listener.AnalysisResultListener;
import ru.ystu.analysis.output.mapper.AnalysisResultMapper;
import ru.ystu.analysis.output.model.AnalysisResults;
import ru.ystu.analysis.output.repository.AnalysisResultsRepository;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalysisResultListenerTest {

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private AnalysisResultsRepository repository;

    @Mock
    private AnalysisResultMapper mapper;

    @InjectMocks
    private AnalysisResultListener listener;

    @Test
    void onMessageShouldMapAnalysisResult() throws Exception {
        UUID requestId = UUID.randomUUID();
        AnalysisResults entity = new AnalysisResults();

        JsonNode root = new ObjectMapper().readTree("""
                {
                  "request_id": "%s",
                  "user_id": 42,
                  "action": "ANALYSIS",
                  "status": "SUCCESS",
                  "data": null
                }
                """.formatted(requestId));

        PythonAnalysisRequestDto response =
                new ObjectMapper().treeToValue(
                        root,
                        PythonAnalysisRequestDto.class
                );

        when(repository.findById(requestId))
                .thenReturn(Optional.of(entity));

        when(objectMapper.treeToValue(
                root,
                PythonAnalysisRequestDto.class
        )).thenReturn(response);

        listener.onMessage(root);

        verify(mapper)
                .mapAnalysisResponse(entity, response);

        verify(repository).save(entity);
    }

    @Test
    void onMessageShouldMapPredictionResult() throws Exception {
        UUID requestId = UUID.randomUUID();
        AnalysisResults entity = new AnalysisResults();

        JsonNode root = new ObjectMapper().readTree("""
                {
                  "request_id": "%s",
                  "action": "PREDICTION",
                  "status": "SUCCESS",
                  "predicted_sales": 300.00,
                  "platform": "VK",
                  "planned_costs": 100.00
                }
                """.formatted(requestId));

        PredictionRequestDto response =
                new ObjectMapper().treeToValue(
                        root,
                        PredictionRequestDto.class
                );

        when(repository.findById(requestId))
                .thenReturn(Optional.of(entity));

        when(objectMapper.treeToValue(
                root,
                PredictionRequestDto.class
        )).thenReturn(response);

        listener.onMessage(root);

        verify(mapper)
                .mapPredictionResponse(entity, response);

        verify(repository).save(entity);
    }

    @Test
    void onMessageShouldRejectUnknownRequest() {
        UUID requestId = UUID.randomUUID();

        JsonNode root = new ObjectMapper()
                .createObjectNode()
                .put("request_id", requestId.toString())
                .put("action", "UNKNOWN");

        when(repository.findById(requestId))
                .thenReturn(Optional.empty());

        assertThrows(
                RuntimeException.class,
                () -> listener.onMessage(root)
        );

        verify(repository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void onMessageShouldMapErrorResult() throws Exception {
        UUID requestId = UUID.randomUUID();
        AnalysisResults entity = new AnalysisResults();

        JsonNode root = new ObjectMapper().readTree("""
                {
                  "request_id": "%s",
                  "action": "ERROR",
                  "status": "ERROR",
                  "data": null
                }
                """.formatted(requestId));

        PythonAnalysisRequestDto response =
                new ObjectMapper().treeToValue(
                        root,
                        PythonAnalysisRequestDto.class
                );

        when(repository.findById(requestId))
                .thenReturn(Optional.of(entity));

        when(objectMapper.treeToValue(
                root,
                PythonAnalysisRequestDto.class
        )).thenReturn(response);

        listener.onMessage(root);

        verify(mapper)
                .mapAnalysisResponse(entity, response);

        verify(repository).save(entity);
    }
}
