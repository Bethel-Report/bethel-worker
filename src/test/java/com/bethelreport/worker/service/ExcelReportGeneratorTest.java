package com.bethelreport.worker.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.bethelreport.worker.dto.ReportData;
import com.bethelreport.worker.dto.ReportData.BethelInfo;
import com.bethelreport.worker.dto.ReportData.FinancialEntry;
import com.bethelreport.worker.dto.ReportData.FormAnswer;
import com.bethelreport.worker.dto.ReportData.MemberInfo;
import com.bethelreport.worker.dto.ReportData.PeriodInfo;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class ExcelReportGeneratorTest {

  private final ExcelReportGenerator generator = new ExcelReportGenerator();

  @Test
  void shouldGenerateExcelWithAllSheets() throws Exception {
    ReportData data = createTestData();

    byte[] result = generator.generate(data);

    assertThat(result).isNotNull();
    try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(result))) {
      assertThat(workbook.getNumberOfSheets()).isEqualTo(4);
      assertThat(workbook.getSheetName(0)).isEqualTo("Informações");
      assertThat(workbook.getSheetName(1)).isEqualTo("Dados do Relatório");
      assertThat(workbook.getSheetName(2)).isEqualTo("Membros");
      assertThat(workbook.getSheetName(3)).isEqualTo("Movimentações Financeiras");
    }
  }

  @Test
  void shouldGenerateExcelWithCorrectMemberData() throws Exception {
    ReportData data = createTestData();

    byte[] result = generator.generate(data);

    try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(result))) {
      XSSFSheet membersSheet = workbook.getSheet("Membros");
      assertThat(membersSheet.getRow(1).getCell(0).getStringCellValue()).isEqualTo("Maria");
      assertThat(membersSheet.getRow(1).getCell(2).getStringCellValue()).isEqualTo("Ativo");
    }
  }

  @Test
  void shouldGenerateExcelWithEmptyLists() throws Exception {
    ReportData data =
        new ReportData(
            new BethelInfo(1L, 1, "Bethel", "Cidade"),
            new PeriodInfo(LocalDate.now(), LocalDate.now()),
            List.of(),
            List.of(),
            List.of());

    byte[] result = generator.generate(data);

    assertThat(result).isNotNull();
    try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(result))) {
      assertThat(workbook.getNumberOfSheets()).isEqualTo(4);
    }
  }

  private ReportData createTestData() {
    return new ReportData(
        new BethelInfo(1L, 1, "Bethel Teste", "São Paulo"),
        new PeriodInfo(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)),
        List.of(new FormAnswer("Seção 1", "Campo 1", "Valor 1", "TEXT", false)),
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
