package com.bethelreport.worker.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.bethelreport.worker.dto.ReportData;
import com.bethelreport.worker.dto.ReportData.BethelInfo;
import com.bethelreport.worker.dto.ReportData.FinancialEntry;
import com.bethelreport.worker.dto.ReportData.FormAnswer;
import com.bethelreport.worker.dto.ReportData.MemberInfo;
import com.bethelreport.worker.dto.ReportData.PeriodInfo;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class PdfReportGeneratorTest {

  private final PdfReportGenerator generator = new PdfReportGenerator();

  @Test
  void shouldGeneratePdfWithAllSections() {
    ReportData data = createTestData();

    byte[] result = generator.generate(data);

    assertThat(result).isNotNull();
    assertThat(result.length).isGreaterThan(0);
    assertThat(new String(result, 0, 5, StandardCharsets.US_ASCII)).startsWith("%PDF");
  }

  @Test
  void shouldGeneratePdfWithEmptyLists() {
    ReportData data =
        new ReportData(
            new BethelInfo(1L, 1, "Bethel", "Cidade"),
            new PeriodInfo(LocalDate.now(), LocalDate.now()),
            List.of(),
            List.of(),
            List.of());

    byte[] result = generator.generate(data);

    assertThat(result).isNotNull();
    assertThat(result.length).isGreaterThan(0);
  }

  private ReportData createTestData() {
    return new ReportData(
        new BethelInfo(1L, 1, "Bethel Teste", "São Paulo"),
        new PeriodInfo(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)),
        List.of(
            new FormAnswer("Seção 1", "Campo 1", "Valor 1", "TEXT", false),
            new FormAnswer("Seção 1", "Campo 2", "100", "NUMBER", true)),
        List.of(new MemberInfo(1L, "Maria", LocalDate.of(2000, 1, 1), true)),
        List.of(
            new FinancialEntry(
                1L,
                "RECEITA",
                new BigDecimal("1500.00"),
                LocalDate.of(2026, 3, 15),
                "Contribuição mensal")));
  }
}
