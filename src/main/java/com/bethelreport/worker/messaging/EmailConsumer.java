package com.bethelreport.worker.messaging;

import com.bethelreport.worker.observability.WorkerJobTelemetry;
import com.bethelreport.worker.service.EmailService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class EmailConsumer {

  private final EmailService emailService;

  public EmailConsumer(EmailService emailService) {
    this.emailService = emailService;
  }

  @RabbitListener(queues = "${app.messaging.email.queue}")
  public void consume(EmailMessage message) {
    WorkerJobTelemetry.record(
        "email",
        () -> {
          emailService.send(message);
          return true;
        });
  }
}
