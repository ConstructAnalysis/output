package ru.ystu.analysis.output.unit.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.ystu.analysis.output.controller.AnalysisResultsController;
import ru.ystu.analysis.output.dto.analysis.response.AnalysisResultResponseDto;
import ru.ystu.analysis.output.security.JwtUtils;
import ru.ystu.analysis.output.service.AnalysisResultsService;

import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AnalysisResultsController.class)
@AutoConfigureMockMvc(addFilters = false)
class AnalysisResultsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AnalysisResultsService service;

    @MockitoBean
    private JwtUtils jwtUtils;

    @Test
    void getResultShouldReturnOkForOwnRequest() throws Exception {
        UUID requestId = UUID.randomUUID();

        AnalysisResultResponseDto dto =
                new AnalysisResultResponseDto(null, null, null);

        when(service.getResult(requestId, 42L))
                .thenReturn(Optional.of(dto));

        mockMvc.perform(get("/api/results/{requestId}", requestId)
                        .principal(authenticationFor(42L)))
                .andExpect(status().isOk());

        verify(service).getResult(requestId, 42L);
    }

    @Test
    void getResultShouldReturnNotFoundForMissingResult() throws Exception {
        UUID requestId = UUID.randomUUID();

        when(service.getResult(requestId, 42L))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/api/results/{requestId}", requestId)
                        .principal(authenticationFor(42L)))
                .andExpect(status().isNotFound());

        verify(service).getResult(requestId, 42L);
    }

    private UsernamePasswordAuthenticationToken authenticationFor(Long userId) {
        return new UsernamePasswordAuthenticationToken(
                userId.toString(),
                null,
                Collections.emptyList()
        );
    }
}