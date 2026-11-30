package com.bethelreport.worker.service;

import com.bethelreport.worker.dto.ReportData;
import com.bethelreport.worker.messaging.EmailMessage;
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
  private final EmailService emailService;
  private final StorageService storageService;
  private final GenerationResultPublisher resultPublisher;

  public ReportGenerationService(
      ReportDataService reportDataService,
      PdfReportGenerator pdfReportGenerator,
      ExcelReportGenerator excelReportGenerator,
      EmailService emailService,
      StorageService storageService,
      GenerationResultPublisher resultPublisher) {
    this.reportDataService = reportDataService;
    this.pdfReportGenerator = pdfReportGenerator;
    this.excelReportGenerator = excelReportGenerator;
    this.emailService = emailService;
    this.storageService = storageService;
    this.resultPublisher = resultPublisher;
  }

  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  public void process(GenerationJobMessage message) {
    validateMessage(message);
    Long requestId = message.generationRequestId();
    log.info(
        "Processando solicitação {} - tipo: {}, formato: {}",
        requestId,
        message.type(),
        message.format());
    resultPublisher.publish(new GenerationResultMessage(requestId, "PROCESSING", null));
    try {
      generateAndEmail(message);
    } catch (DataAccessException | IllegalStateException ex) {
      log.warn("Erro transitório ao processar solicitação {}. Será retentado.", requestId, ex);
      throw new TransientProcessingException(ex);
    } catch (Exception ex) {
      log.error("Erro permanente ao processar solicitação {}: {}", requestId, ex.getMessage(), ex);
      resultPublisher.publish(new GenerationResultMessage(requestId, "FAILED", ex.getMessage()));
    }
  }

  private void validateMessage(GenerationJobMessage message) {
    validateRequestIdentity(message);
    validateBethel(message);
    validateSelection(message);
    validatePeriod(message);
    validateRecipient(message);
  }

  private void validateRequestIdentity(GenerationJobMessage message) {
    if (message == null || message.generationRequestId() == null) {
      throw new IllegalArgumentException("Mensagem sem identificador de solicitação.");
    }
  }

  private void validateBethel(GenerationJobMessage message) {
    if (message.bethelId() == null) {
      throw new IllegalArgumentException("Bethel obrigatório na solicitação.");
    }
  }

  private void validateSelection(GenerationJobMessage message) {
    if (!isSupportedType(message.type()) || !isSupportedFormat(message.format())) {
      throw new IllegalArgumentException("Tipo ou formato de relatório inválido.");
    }
  }

  private void validatePeriod(GenerationJobMessage message) {
    if (message.periodStart() == null || message.periodEnd() == null) {
      throw new IllegalArgumentException("Intervalo de datas obrigatório.");
    }
    if (message.periodStart().isAfter(message.periodEnd())) {
      throw new IllegalArgumentException("Intervalo de datas inválido.");
    }
  }

  private void validateRecipient(GenerationJobMessage message) {
    if (message.recipientEmail() == null || message.recipientEmail().isBlank()) {
      throw new IllegalArgumentException("Email do solicitante obrigatório.");
    }
  }

  private boolean isSupportedType(String type) {
    return "FINANCEIRO".equals(type) || "MEMBROS".equals(type) || "FORMULARIOS".equals(type);
  }

  private boolean isSupportedFormat(String format) {
    return "PDF".equals(format) || "XLSX".equals(format);
  }

  private void generateAndEmail(GenerationJobMessage message) {
    ReportData data =
        reportDataService.consolidate(
            message.bethelId(), message.type(), message.periodStart(), message.periodEnd());
    GeneratedFile file = generateFile(data, message.format());
    String filename = "relatorio-" + message.generationRequestId() + "." + file.extension();
    String storageKey =
        "reports/" + message.bethelId() + "/" + message.generationRequestId() + "/" + filename;
    storageService.upload(storageKey, file.content(), file.contentType());
    String subject = "Relatório " + message.type() + " - Bethel " + message.bethelId();
    String body =
        "Segue em anexo o relatório solicitado para o período de "
            + message.periodStart()
            + " a "
            + message.periodEnd()
            + ".";
    emailService.send(
        new EmailMessage(message.recipientEmail(), subject, body, null),
        file.content(),
        filename,
        file.contentType());
    log.info(
        "Solicitação {} enviada por email para {}",
        message.generationRequestId(),
        message.recipientEmail());
    resultPublisher.publish(
        new GenerationResultMessage(message.generationRequestId(), "COMPLETED", storageKey, null));
  }

  private GeneratedFile generateFile(ReportData data, String format) {
    if ("XLSX".equals(format)) {
      return new GeneratedFile(
          excelReportGenerator.generate(data),
          "xlsx",
          "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    }
    return new GeneratedFile(pdfReportGenerator.generate(data), "pdf", "application/pdf");
  }

  private record GeneratedFile(byte[] content, String extension, String contentType) {}

  public static class TransientProcessingException extends RuntimeException {
    public TransientProcessingException(Throwable cause) {
      super(cause);
    }
  }
}
