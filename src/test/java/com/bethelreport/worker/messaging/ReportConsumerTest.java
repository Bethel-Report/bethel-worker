package com.bethelreport.worker.messaging;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import com.bethelreport.worker.service.ReportGenerationService;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReportConsumerTest {

  @Mock private ReportGenerationService reportGenerationService;

  @InjectMocks private ReportConsumer reportConsumer;

  @Test
  void shouldProcessGenerationJobSuccessfully() {
    GenerationJobMessage message =
        new GenerationJobMessage(
            1L,
            10L,
            "FINANCEIRO",
            "PDF",
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 6, 30),
            "council@example.com");

    reportConsumer.consume(message);

    verify(reportGenerationService).process(message);
  }

  @Test
  void shouldPropagateExceptionOnFailure() {
    GenerationJobMessage message =
        new GenerationJobMessage(
            1L,
            10L,
            "FINANCEIRO",
            "PDF",
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 6, 30),
            "council@example.com");
    doThrow(new IllegalArgumentException("Erro de processamento"))
        .when(reportGenerationService)
        .process(any());

    assertThatThrownBy(() -> reportConsumer.consume(message))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
