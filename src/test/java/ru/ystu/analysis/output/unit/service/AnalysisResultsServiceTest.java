package ru.ystu.analysis.output.unit.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.ystu.analysis.output.dto.analysis.response.AnalysisResultResponseDto;
import ru.ystu.analysis.output.mapper.FrontendResultMapper;
import ru.ystu.analysis.output.model.AnalysisResults;
import ru.ystu.analysis.output.repository.AnalysisResultsRepository;
import ru.ystu.analysis.output.service.AnalysisResultsService;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalysisResultsServiceTest {

    @Mock
    private AnalysisResultsRepository repository;

    @Mock
    private FrontendResultMapper frontendMapper;

    @InjectMocks
    private AnalysisResultsService service;

    @Test
    void getResultShouldReturnDtoForOwnRequest() {
        UUID requestId = UUID.randomUUID();

        AnalysisResults entity = new AnalysisResults();
        AnalysisResultResponseDto dto =
                new AnalysisResultResponseDto(null, null, null);

        when(repository.findByRequestIdAndUserId(requestId, 42L))
                .thenReturn(Optional.of(entity));

        when(frontendMapper.toDto(entity))
                .thenReturn(dto);

        Optional<AnalysisResultResponseDto> result =
                service.getResult(requestId, 42L);

        assertTrue(result.isPresent());
        assertEquals(dto, result.get());

        verify(repository)
                .findByRequestIdAndUserId(requestId, 42L);

        verify(frontendMapper).toDto(entity);
    }

    @Test
    void getResultShouldReturnEmptyForAnotherUser() {
        UUID requestId = UUID.randomUUID();

        when(repository.findByRequestIdAndUserId(requestId, 99L))
                .thenReturn(Optional.empty());

        Optional<AnalysisResultResponseDto> result =
                service.getResult(requestId, 99L);

        assertTrue(result.isEmpty());
        verify(repository)
                .findByRequestIdAndUserId(requestId, 99L);
    }

    @Test
    void getResultShouldReturnEmptyForUnknownRequest() {
        UUID requestId = UUID.randomUUID();

        when(repository.findByRequestIdAndUserId(requestId, 42L))
                .thenReturn(Optional.empty());

        Optional<AnalysisResultResponseDto> result =
                service.getResult(requestId, 42L);

        assertTrue(result.isEmpty());
    }
}
