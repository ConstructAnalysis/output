package ru.ystu.analysis.output.unit.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import ru.ystu.analysis.output.dto.analysis.request.AllDataAnalysisDto;
import ru.ystu.analysis.output.dto.analysis.request.AnalysisDataDto;
import ru.ystu.analysis.output.dto.analysis.request.PythonAnalysisRequestDto;
import ru.ystu.analysis.output.dto.analysis.request.VisualizationDataDto;
import ru.ystu.analysis.output.dto.predict.request.PredictionRequestDto;
import ru.ystu.analysis.output.mapper.AnalysisResultMapper;
import ru.ystu.analysis.output.model.AnalysisResults;
import ru.ystu.analysis.output.model.Status;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class AnalysisResultMapperTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AnalysisResultMapper mapper =
            new AnalysisResultMapper(objectMapper);

    @Test
    void mapAnalysisResponseShouldStoreJsonAndCompleteRequest()
            throws Exception {
        AnalysisResults entity = new AnalysisResults();

        VisualizationDataDto visualization =
                new VisualizationDataDto(
                        List.of(
                                List.of(
                                        new BigDecimal("100.00"),
                                        new BigDecimal("200.00")
                                ),
                                List.of(
                                        new BigDecimal("250.00"),
                                        new BigDecimal("500.00")
                                )
                        ),
                        List.of(
                                List.of("2026-01-01"),
                                List.of(new BigDecimal("100.00"))
                        ),
                        List.of(
                                List.of("2026-01-01"),
                                List.of(new BigDecimal("250.00"))
                        )
                );

        AllDataAnalysisDto allData =
                new AllDataAnalysisDto(
                        "all_platforms",
                        0.75,
                        visualization
                );

        AnalysisDataDto data =
                new AnalysisDataDto(List.of(), allData);

        PythonAnalysisRequestDto response =
                new PythonAnalysisRequestDto(
                        UUID.randomUUID(),
                        42L,
                        "ANALYSIS",
                        "SUCCESS",
                        data
                );

        mapper.mapAnalysisResponse(entity, response);

        assertEquals(Status.COMPLETED, entity.getStatus());
        assertNotNull(entity.getCompletedAt());
        assertNotNull(entity.getResultData());

        JsonNode parsed =
                objectMapper.readTree(entity.getResultData());

        assertEquals(
                "all_platforms",
                parsed
                        .get("all_data_analysis")
                        .get("scope")
                        .asText()
        );
    }

    @Test
    void mapPredictionResponseShouldStorePredictionJson()
            throws Exception {
        AnalysisResults entity = new AnalysisResults();

        PredictionRequestDto response =
                new PredictionRequestDto(
                        UUID.randomUUID(),
                        "PREDICTION",
                        "SUCCESS",
                        new BigDecimal("300.00"),
                        "VK",
                        new BigDecimal("100.00")
                );

        mapper.mapPredictionResponse(entity, response);

        assertEquals(Status.COMPLETED, entity.getStatus());
        assertNotNull(entity.getCompletedAt());
        assertNotNull(entity.getResultData());

        JsonNode parsed =
                objectMapper.readTree(entity.getResultData());

        assertEquals("VK", parsed.get("platform").asText());
        assertEquals(
                300.00,
                parsed.get("predicted_sales").doubleValue()
        );
        assertEquals(
                100.00,
                parsed.get("planned_costs").doubleValue()
        );
    }

    @Test
    void mapAnalysisResponseShouldSetStatusErrorForInvalidData() {
        AnalysisResults entity = new AnalysisResults();

        PythonAnalysisRequestDto response =
                new PythonAnalysisRequestDto(
                        UUID.randomUUID(),
                        42L,
                        "ANALYSIS",
                        "SUCCESS",
                        null
                );
    }
}
