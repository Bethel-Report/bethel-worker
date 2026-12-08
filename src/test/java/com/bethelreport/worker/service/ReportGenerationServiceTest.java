package com.bethelreport.worker.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.bethelreport.worker.dto.ReportData;
import com.bethelreport.worker.dto.ReportData.BethelInfo;
import com.bethelreport.worker.dto.ReportData.PeriodInfo;
import com.bethelreport.worker.messaging.EmailMessage;
import com.bethelreport.worker.messaging.GenerationJobMessage;
import com.bethelreport.worker.messaging.GenerationResultMessage;
import com.bethelreport.worker.messaging.GenerationResultPublisher;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

@ExtendWith(MockitoExtension.class)
class ReportGenerationServiceTest {

  @Mock private ReportDataService reportDataService;
  @Mock private PdfReportGenerator pdfReportGenerator;
  @Mock private ExcelReportGenerator excelReportGenerator;
  @Mock private EmailService emailService;
  @Mock private StorageService storageService;
  @Mock private GenerationResultPublisher resultPublisher;

  @InjectMocks private ReportGenerationService reportGenerationService;

  private ReportData reportData;
  private static final LocalDate PERIOD_START = LocalDate.of(2026, 1, 1);
  private static final LocalDate PERIOD_END = LocalDate.of(2026, 6, 30);

  @BeforeEach
  void setUp() {
    reportData =
        new ReportData(
            new BethelInfo(10L, 1, "Bethel Teste", "São Paulo"),
            new PeriodInfo(PERIOD_START, PERIOD_END),
            List.of(),
            List.of(),
            List.of());
  }

  @Test
  void shouldProcessPdfReportSuccessfully() {
    GenerationJobMessage message =
        new GenerationJobMessage(
            1L, 10L, "FINANCEIRO", "PDF", PERIOD_START, PERIOD_END, "council@example.com");
    when(reportDataService.consolidate(10L, "FINANCEIRO", PERIOD_START, PERIOD_END))
        .thenReturn(reportData);
    when(pdfReportGenerator.generate(reportData)).thenReturn(new byte[] {1, 2, 3});

    reportGenerationService.process(message);

    verify(emailService)
        .send(
            any(EmailMessage.class),
            any(byte[].class),
            eq("relatorio-1.pdf"),
            eq("application/pdf"));
    verify(storageService)
        .upload("reports/10/1/relatorio-1.pdf", new byte[] {1, 2, 3}, "application/pdf");
    verify(resultPublisher)
        .publish(
            new GenerationResultMessage(1L, "COMPLETED", "reports/10/1/relatorio-1.pdf", null));
  }

  @Test
  void shouldProcessExcelReportSuccessfully() {
    GenerationJobMessage message =
        new GenerationJobMessage(
            1L, 10L, "FINANCEIRO", "XLSX", PERIOD_START, PERIOD_END, "council@example.com");
    when(reportDataService.consolidate(10L, "FINANCEIRO", PERIOD_START, PERIOD_END))
        .thenReturn(reportData);
    when(excelReportGenerator.generate(reportData)).thenReturn(new byte[] {1, 2, 3});

    reportGenerationService.process(message);

    verify(emailService)
        .send(
            any(EmailMessage.class),
            any(byte[].class),
            eq("relatorio-1.xlsx"),
            eq("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
    verify(storageService)
        .upload(
            "reports/10/1/relatorio-1.xlsx",
            new byte[] {1, 2, 3},
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    verify(resultPublisher)
        .publish(
            new GenerationResultMessage(1L, "COMPLETED", "reports/10/1/relatorio-1.xlsx", null));
  }

  @Test
  void shouldPublishErrorOnPermanentFailure() {
    GenerationJobMessage message =
        new GenerationJobMessage(
            1L, 10L, "FINANCEIRO", "PDF", PERIOD_START, PERIOD_END, "council@example.com");
    when(reportDataService.consolidate(any(), any(), any(), any()))
        .thenThrow(new RuntimeException("Erro permanente"));

    reportGenerationService.process(message);

    verify(resultPublisher).publish(new GenerationResultMessage(1L, "FAILED", "Erro permanente"));
  }

  @Test
  void shouldPropagateTransientDatabaseError() {
    GenerationJobMessage message =
        new GenerationJobMessage(
            1L, 10L, "FINANCEIRO", "PDF", PERIOD_START, PERIOD_END, "council@example.com");
    when(reportDataService.consolidate(any(), any(), any(), any()))
        .thenThrow(new DataAccessResourceFailureException("Connection refused"));

    assertThatThrownBy(() -> reportGenerationService.process(message))
        .isInstanceOf(ReportGenerationService.TransientProcessingException.class);

    verify(resultPublisher).publish(new GenerationResultMessage(1L, "PROCESSING", null));
  }

  @Test
  void shouldPropagateTransientMailError() {
    GenerationJobMessage message =
        new GenerationJobMessage(
            1L, 10L, "FINANCEIRO", "PDF", PERIOD_START, PERIOD_END, "council@example.com");
    when(reportDataService.consolidate(any(), any(), any(), any())).thenReturn(reportData);
    when(pdfReportGenerator.generate(reportData)).thenReturn(new byte[] {1, 2, 3});
    doThrow(new IllegalStateException("Mail service error"))
        .when(emailService)
        .send(any(EmailMessage.class), any(byte[].class), any(String.class), any(String.class));

    assertThatThrownBy(() -> reportGenerationService.process(message))
        .isInstanceOf(ReportGenerationService.TransientProcessingException.class);

    verify(resultPublisher).publish(new GenerationResultMessage(1L, "PROCESSING", null));
  }
}
