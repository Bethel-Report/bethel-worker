package com.bethelreport.worker.messaging;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class GenerationResultPublisher {

  private final RabbitTemplate rabbitTemplate;
  private final String exchange;
  private final String routingKey;

  public GenerationResultPublisher(
      RabbitTemplate rabbitTemplate,
      @Value("${app.messaging.report.result.exchange}") String exchange,
      @Value("${app.messaging.report.result.routing-key}") String routingKey) {
    this.rabbitTemplate = rabbitTemplate;
    this.exchange = exchange;
    this.routingKey = routingKey;
  }

  public void publish(GenerationResultMessage message) {
    log.info(
        "Publicando resultado da geração {}: {}", message.generationRequestId(), message.status());
    rabbitTemplate.convertAndSend(exchange, routingKey, message);
  }
}
