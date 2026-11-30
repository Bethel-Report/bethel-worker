package com.bethelreport.worker.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import com.bethelreport.worker.TestcontainersConfiguration;
import com.bethelreport.worker.messaging.EmailMessage;
import com.bethelreport.worker.messaging.GenerationJobMessage;
import com.bethelreport.worker.messaging.GenerationResultMessage;
import com.bethelreport.worker.service.EmailService;
import com.bethelreport.worker.service.StorageService;
import java.time.Duration;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@Import(TestcontainersConfiguration.class)
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class ReportConsumerIntegrationTest {

  @MockitoBean private EmailService emailService;
  @MockitoBean private StorageService storageService;

  @Autowired private RabbitTemplate rabbitTemplate;

  @Autowired private JdbcClient jdbcClient;

  private Long bethelId;

  @BeforeEach
  void setUp() {
    jdbcClient
        .sql(
            """
            INSERT INTO bethels (number, name, city, address, email, sponsoring_lodge)
            VALUES (:num, :name, :city, :address, :email, :lodge)""")
        .param("num", 1)
        .param("name", "Bethel Teste")
        .param("city", "São Paulo")
        .param("address", "Rua Teste")
        .param("email", "bethel@test.com")
        .param("lodge", "Loja Teste")
        .update();

    bethelId = jdbcClient.sql("SELECT id FROM bethels WHERE number = 1").query(Long.class).single();

    jdbcClient
        .sql(
            """
            INSERT INTO users (email, name, birthday, city, address)
            VALUES (:email, :name, :birthday, :city, :address)""")
        .param("email", "teste@example.com")
        .param("name", "Usuário Teste")
        .param("birthday", LocalDate.of(2000, 1, 1))
        .param("city", "São Paulo")
        .param("address", "Rua Teste")
        .update();

    Long userId =
        jdbcClient
            .sql("SELECT id FROM users WHERE email = 'teste@example.com'")
            .query(Long.class)
            .single();

    jdbcClient
        .sql(
            """
            INSERT INTO permissions (user_id, role, bethel_id)
            VALUES (:userId, :role, :bethelId)""")
        .param("userId", userId)
        .param("role", "MEMBRO_ATIVO")
        .param("bethelId", bethelId)
        .update();

    jdbcClient
        .sql(
            """
            INSERT INTO forms (name, reference_year, status, created_at)
            VALUES (:name, :year, :status, CURRENT_TIMESTAMP)""")
        .param("name", "Formulário Padrão")
        .param("year", 2026)
        .param("status", "PUBLISHED")
        .update();

    Long formId =
        jdbcClient
            .sql("SELECT id FROM forms WHERE name = 'Formulário Padrão'")
            .query(Long.class)
            .single();

    jdbcClient
        .sql(
            """
            INSERT INTO form_fields (form_id, label, type, display_order, section, financial)
            VALUES (:formId, :label, :type, :order, :section, :financial)""")
        .param("formId", formId)
        .param("label", "Total de membros")
        .param("type", "NUMBER")
        .param("order", 1)
        .param("section", "Dados Gerais")
        .param("financial", false)
        .update();

    Long fieldId =
        jdbcClient
            .sql("SELECT id FROM form_fields WHERE label = 'Total de membros'")
            .query(Long.class)
            .single();

    jdbcClient
        .sql(
            """
            INSERT INTO reports (bethel_id, form_id, status, created_at)
            VALUES (:bethelId, :formId, :status, CURRENT_TIMESTAMP)""")
        .param("bethelId", bethelId)
        .param("formId", formId)
        .param("status", "SUBMITTED")
        .update();

    Long reportId =
        jdbcClient
            .sql("SELECT id FROM reports WHERE bethel_id = :bethelId")
            .param("bethelId", bethelId)
            .query(Long.class)
            .single();

    jdbcClient
        .sql(
            """
            INSERT INTO report_answers (report_id, field_id, value)
            VALUES (:reportId, :fieldId, :value)""")
        .param("reportId", reportId)
        .param("fieldId", fieldId)
        .param("value", "42")
        .update();
  }

  @Test
  void shouldConsumeAndProcessReportJob() {
    GenerationJobMessage message =
        new GenerationJobMessage(
            1L,
            bethelId,
            "FINANCEIRO",
            "PDF",
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 12, 31),
            "teste@example.com");

    rabbitTemplate.convertAndSend("report.exchange", "report.generate", message);

    await()
        .atMost(Duration.ofSeconds(30))
        .untilAsserted(
            () ->
                verify(emailService)
                    .send(
                        any(EmailMessage.class),
                        any(byte[].class),
                        any(String.class),
                        any(String.class)));

    GenerationResultMessage processing = receiveResult("PROCESSING");
    assertThat(processing.generationRequestId()).isEqualTo(1L);

    GenerationResultMessage result = receiveResult("COMPLETED");
    assertThat(result.generationRequestId()).isEqualTo(1L);
    assertThat(result.storageKey()).isEqualTo("reports/" + bethelId + "/1/relatorio-1.pdf");
    verify(emailService)
        .send(
            org.mockito.ArgumentMatchers.argThat(
                email -> email.recipientEmail().equals("teste@example.com")),
            any(byte[].class),
            org.mockito.ArgumentMatchers.eq("relatorio-1.pdf"),
            org.mockito.ArgumentMatchers.eq("application/pdf"));
  }

  @Test
  void shouldPublishErrorOnProcessingFailure() {
    doThrow(new RuntimeException("Erro permanente de geração"))
        .when(emailService)
        .send(any(EmailMessage.class), any(byte[].class), any(String.class), any(String.class));

    GenerationJobMessage message =
        new GenerationJobMessage(
            2L,
            bethelId,
            "FINANCEIRO",
            "PDF",
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 12, 31),
            "teste@example.com");

    rabbitTemplate.convertAndSend("report.exchange", "report.generate", message);

    GenerationResultMessage processing = receiveResult("PROCESSING");
    assertThat(processing.generationRequestId()).isEqualTo(2L);

    GenerationResultMessage result = receiveResult("FAILED");
    assertThat(result.generationRequestId()).isEqualTo(2L);
    assertThat(result.failureReason()).isNotNull();
  }

  private GenerationResultMessage receiveResult(String expectedStatus) {
    java.util.concurrent.atomic.AtomicReference<GenerationResultMessage> resultRef =
        new java.util.concurrent.atomic.AtomicReference<>();
    await()
        .atMost(Duration.ofSeconds(30))
        .untilAsserted(
            () -> {
              GenerationResultMessage result =
                  (GenerationResultMessage)
                      rabbitTemplate.receiveAndConvert("report.result.queue", 500);
              assertThat(result).isNotNull();
              assertThat(result.status()).isEqualTo(expectedStatus);
              resultRef.set(result);
            });
    return resultRef.get();
  }
}
