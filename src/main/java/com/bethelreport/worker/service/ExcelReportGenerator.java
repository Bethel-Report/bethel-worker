package com.bethelreport.worker.service;

import com.bethelreport.worker.dto.ReportData;
import com.bethelreport.worker.dto.ReportData.BethelInfo;
import com.bethelreport.worker.dto.ReportData.FinancialEntry;
import com.bethelreport.worker.dto.ReportData.FormAnswer;
import com.bethelreport.worker.dto.ReportData.MemberInfo;
import com.bethelreport.worker.dto.ReportData.PeriodInfo;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@SuppressWarnings({"PMD.AvoidCatchingGenericException", "PMD.AssignmentInOperand"})
public class ExcelReportGenerator {

  private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

  public byte[] generate(ReportData data) {
    log.info("Gerando relatório no formato solicitado");
    try (XSSFWorkbook workbook = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      CellStyle headerStyle = createHeaderStyle(workbook);

      createInfoSheet(workbook, data, headerStyle);
      if (data.bethel() != null) {
        createFormAnswersSheet(workbook, data.answers(), headerStyle);
        createMembersSheet(workbook, data.members(), headerStyle);
      }
      createFinancialSheet(workbook, data.financialEntries(), headerStyle);

      workbook.write(out);
      return out.toByteArray();
    } catch (Exception ex) {
      throw new IllegalStateException("Falha ao gerar Excel", ex);
    }
  }

  private void createInfoSheet(XSSFWorkbook workbook, ReportData data, CellStyle headerStyle) {
    Sheet sheet = workbook.createSheet("Informações");
    BethelInfo bethel = data.bethel();

    int rowNum = 0;
    if (bethel != null) {
      createRow(
          sheet, rowNum++, headerStyle, "Bethel Nº " + bethel.number() + " - " + bethel.name());
      createRow(sheet, rowNum++, null, "Cidade: " + bethel.city());
      rowNum++;
    }
    PeriodInfo period = data.period();
    createRow(sheet, rowNum++, headerStyle, "Período");
    createRow(sheet, rowNum++, null, "Início: " + DATE_FMT.format(period.periodStart()));
    createRow(sheet, rowNum, null, "Fim: " + DATE_FMT.format(period.periodEnd()));

    sheet.autoSizeColumn(0);
  }

  private void createFormAnswersSheet(
      XSSFWorkbook workbook, List<FormAnswer> answers, CellStyle headerStyle) {
    Sheet sheet = workbook.createSheet("Dados do Relatório");
    int rowNum = 0;

    Row header = sheet.createRow(rowNum++);
    createCell(header, 0, "Seção", headerStyle);
    createCell(header, 1, "Campo", headerStyle);
    createCell(header, 2, "Valor", headerStyle);
    createCell(header, 3, "Tipo", headerStyle);
    createCell(header, 4, "Financeiro", headerStyle);

    for (FormAnswer answer : answers) {
      Row row = sheet.createRow(rowNum++);
      createCell(row, 0, answer.section() != null ? answer.section() : "", null);
      createCell(row, 1, answer.label(), null);
      createCell(row, 2, answer.value() != null ? answer.value() : "", null);
      createCell(row, 3, answer.fieldType(), null);
      createCell(row, 4, answer.financial() ? "Sim" : "Não", null);
    }

    for (int i = 0; i < 5; i++) {
      sheet.autoSizeColumn(i);
    }
  }

  private void createMembersSheet(
      XSSFWorkbook workbook, List<MemberInfo> members, CellStyle headerStyle) {
    Sheet sheet = workbook.createSheet("Membros");
    int rowNum = 0;

    Row header = sheet.createRow(rowNum++);
    createCell(header, 0, "Nome", headerStyle);
    createCell(header, 1, "Nascimento", headerStyle);
    createCell(header, 2, "Situação", headerStyle);

    for (MemberInfo member : members) {
      Row row = sheet.createRow(rowNum++);
      createCell(row, 0, member.name(), null);
      createCell(row, 1, member.birthday() != null ? DATE_FMT.format(member.birthday()) : "", null);
      createCell(row, 2, member.active() ? "Ativo" : "Inativo", null);
    }

    for (int i = 0; i < 3; i++) {
      sheet.autoSizeColumn(i);
    }
  }

  private void createFinancialSheet(
      XSSFWorkbook workbook, List<FinancialEntry> entries, CellStyle headerStyle) {
    Sheet sheet = workbook.createSheet("Movimentações Financeiras");
    int rowNum = 0;

    Row header = sheet.createRow(rowNum++);
    createCell(header, 0, "Data", headerStyle);
    createCell(header, 1, "Tipo", headerStyle);
    createCell(header, 2, "Valor", headerStyle);
    createCell(header, 3, "Descrição", headerStyle);

    for (FinancialEntry entry : entries) {
      Row row = sheet.createRow(rowNum++);
      createCell(row, 0, DATE_FMT.format(entry.transactionDate()), null);
      createCell(row, 1, entry.type(), null);
      createCell(row, 2, entry.amount().toString(), null);
      createCell(row, 3, entry.description(), null);
    }

    for (int i = 0; i < 4; i++) {
      sheet.autoSizeColumn(i);
    }
  }

  private CellStyle createHeaderStyle(XSSFWorkbook workbook) {
    CellStyle style = workbook.createCellStyle();
    XSSFFont font = workbook.createFont();
    font.setBold(true);
    font.setColor(IndexedColors.WHITE.getIndex());
    style.setFont(font);
    style.setFillForegroundColor(IndexedColors.INDIGO.getIndex());
    style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
    return style;
  }

  private void createRow(Sheet sheet, int rowNum, CellStyle style, String value) {
    Row row = sheet.createRow(rowNum);
    createCell(row, 0, value, style);
  }

  private void createCell(Row row, int col, String value, CellStyle style) {
    Cell cell = row.createCell(col);
    cell.setCellValue(value);
    if (style != null) {
      cell.setCellStyle(style);
    }
  }
}
