package com.bethelreport.worker.service;

import com.bethelreport.worker.dto.ReportData;
import com.bethelreport.worker.messaging.GenerationJobMessage;
import com.bethelreport.worker.messaging.GenerationResultMessage;
import com.bethelreport.worker.messaging.GenerationResultPublisher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class ReportGenerationService {

  private final ReportDataService reportDataService;
  private final PdfReportGenerator pdfReportGenerator;
  private final ExcelReportGenerator excelReportGenerator;
  private final StorageService storageService;
  private final GenerationResultPublisher resultPublisher;

  public ReportGenerationService(
      ReportDataService reportDataService,
      PdfReportGenerator pdfReportGenerator,
      ExcelReportGenerator excelReportGenerator,
      StorageService storageService,
      GenerationResultPublisher resultPublisher) {
    this.reportDataService = reportDataService;
    this.pdfReportGenerator = pdfReportGenerator;
    this.excelReportGenerator = excelReportGenerator;
    this.storageService = storageService;
    this.resultPublisher = resultPublisher;
  }

  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  public void process(GenerationJobMessage message) {
    Long requestId = message.generationRequestId();
    log.info(
        "Processando solicitação {} - tipo: {}, formato: {}",
        requestId,
        message.type(),
        message.format());

    try {
      ReportData data =
          reportDataService.consolidate(
              message.bethelId(), message.type(), message.periodStart(), message.periodEnd());

      byte[] content;
      String extension;
      String contentType;

      if ("XLSX".equals(message.format())) {
        content = excelReportGenerator.generate(data);
        extension = "xlsx";
        contentType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
      } else {
        content = pdfReportGenerator.generate(data);
        extension = "pdf";
        contentType = "application/pdf";
      }

      String fileKey = "reports/" + requestId + "/relatorio." + extension;
      storageService.upload(fileKey, content, contentType);

      log.info("Solicitação {} concluída. Arquivo: {}", requestId, fileKey);
      resultPublisher.publish(new GenerationResultMessage(requestId, "COMPLETED", fileKey, null));
    } catch (DataAccessException | IllegalStateException ex) {
      log.warn("Erro transitório ao processar solicitação {}. Será retentado.", requestId, ex);
      throw new TransientProcessingException(ex);
    } catch (Exception ex) {
      log.error("Erro permanente ao processar solicitação {}: {}", requestId, ex.getMessage(), ex);
      resultPublisher.publish(
          new GenerationResultMessage(requestId, "FAILED", null, ex.getMessage()));
    }
  }

  public static class TransientProcessingException extends RuntimeException {
    public TransientProcessingException(Throwable cause) {
      super(cause);
    }
  }
}
