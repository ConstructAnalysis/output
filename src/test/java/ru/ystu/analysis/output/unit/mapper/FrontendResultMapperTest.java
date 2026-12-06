package ru.ystu.analysis.output.unit.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import ru.ystu.analysis.output.dto.analysis.response.AnalysisResultResponseDto;
import ru.ystu.analysis.output.mapper.FrontendResultMapper;
import ru.ystu.analysis.output.model.AnalysisResults;
import ru.ystu.analysis.output.model.RequestType;
import ru.ystu.analysis.output.model.Status;

class FrontendResultMapperTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final FrontendResultMapper mapper =
            new FrontendResultMapper(objectMapper);

    @Test
    void toDtoShouldParseValidResultJson() throws Exception {
        AnalysisResults entity = new AnalysisResults();
        entity.setStatus(Status.COMPLETED);
        entity.setRequestType(RequestType.ANALYSIS);
        entity.setResultData("""
                {
                  "platforms_analysis": [],
                  "all_data_analysis": {
                    "scope": "all_platforms"
                  }
                }
                """);

        AnalysisResultResponseDto result =
                mapper.toDto(entity);

        assertStatusAndRequestType(result);

        JsonNode resultData = result.resultData();

        assert resultData != null;
        assertEquals(
                "all_platforms",
                resultData
                        .get("all_data_analysis")
                        .get("scope")
                        .asText()
        );
    }

    @Test
    void toDtoShouldReturnNullResultDataForNullJson() {
        AnalysisResults entity = new AnalysisResults();
        entity.setStatus(Status.PROCESSING);
        entity.setRequestType(RequestType.PREDICTION);
        entity.setResultData(null);

        AnalysisResultResponseDto result =
                mapper.toDto(entity);

        assertStatusAndRequestType(result);
        assert result.resultData() == null;
    }

    @Test
    void toDtoShouldReturnNullResultDataForInvalidJson() {
        AnalysisResults entity = new AnalysisResults();
        entity.setStatus(Status.ERROR);
        entity.setRequestType(RequestType.ANALYSIS);
        entity.setResultData("{invalid-json");

        AnalysisResultResponseDto result =
                mapper.toDto(entity);

        assertStatusAndRequestType(result);
        assert result.resultData() == null;
    }

    private void assertStatusAndRequestType(
            AnalysisResultResponseDto result
    ) {
        assert result.status() != null;
        assert result.requestType() != null;
    }

    private void assertEquals(String expected, String actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError(
                    "Expected " + expected + " but got " + actual
            );
        }
    }
}
