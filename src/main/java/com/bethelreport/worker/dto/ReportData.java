package com.bethelreport.worker.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ReportData(
    BethelInfo bethel,
    PeriodInfo period,
    List<FormAnswer> answers,
    List<MemberInfo> members,
    List<FinancialEntry> financialEntries) {

  public record BethelInfo(Long bethelId, Integer number, String name, String city) {}

  public record PeriodInfo(LocalDate periodStart, LocalDate periodEnd) {}

  public record MemberInfo(Long memberId, String name, LocalDate birthday, boolean active) {}

  public record FinancialEntry(
      Long transactionId,
      String type,
      BigDecimal amount,
      LocalDate transactionDate,
      String description) {}

  public record FormAnswer(
      String section, String label, String value, String fieldType, boolean financial) {}
}
