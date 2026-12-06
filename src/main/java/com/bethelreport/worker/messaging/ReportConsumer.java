package com.bethelreport.worker.messaging;

import com.bethelreport.worker.observability.WorkerJobTelemetry;
import com.bethelreport.worker.service.ReportGenerationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class ReportConsumer {

  private final ReportGenerationService reportGenerationService;

  public ReportConsumer(ReportGenerationService reportGenerationService) {
    this.reportGenerationService = reportGenerationService;
  }

  @RabbitListener(queues = "${app.messaging.report.queue}")
  public void consume(GenerationJobMessage message) {
    log.info(
        "Mensagem de geração de relatório recebida: id={}, tipo={}, formato={}",
        message.generationRequestId(),
        message.type(),
        message.format());
    WorkerJobTelemetry.record("report", () -> reportGenerationService.process(message));
  }
}
