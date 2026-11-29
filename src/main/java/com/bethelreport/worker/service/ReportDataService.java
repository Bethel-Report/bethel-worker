package com.bethelreport.worker.service;

import com.bethelreport.worker.dto.ReportData;
import com.bethelreport.worker.dto.ReportData.BethelInfo;
import com.bethelreport.worker.dto.ReportData.FinancialEntry;
import com.bethelreport.worker.dto.ReportData.FormAnswer;
import com.bethelreport.worker.dto.ReportData.MemberInfo;
import com.bethelreport.worker.dto.ReportData.PeriodInfo;
import java.time.LocalDate;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class ReportDataService {

  private static final String PARAM_BETHEL_ID = "bethelId";

  private final JdbcClient jdbcClient;

  public ReportDataService(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  public ReportData consolidate(
      Long bethelId, String type, LocalDate periodStart, LocalDate periodEnd) {
    log.info(
        "Consolidando dados para bethel {} - tipo: {}, período {} a {}",
        bethelId,
        type,
        periodStart,
        periodEnd);

    BethelInfo bethel = fetchBethelInfo(bethelId);
    PeriodInfo period = new PeriodInfo(periodStart, periodEnd);

    List<FormAnswer> answers =
        "MEMBROS".equals(type) ? List.of() : fetchFormAnswers(bethelId, periodStart, periodEnd);

    List<MemberInfo> members = "FINANCEIRO".equals(type) ? List.of() : fetchMembers(bethelId);

    List<FinancialEntry> financialEntries =
        "MEMBROS".equals(type)
            ? List.of()
            : fetchFinancialEntries(bethelId, periodStart, periodEnd);

    return new ReportData(bethel, period, answers, members, financialEntries);
  }

  private BethelInfo fetchBethelInfo(Long bethelId) {
    return jdbcClient
        .sql(
            """
            SELECT id AS bethelId, number, name, city
            FROM bethels WHERE id = :bethelId""")
        .param(PARAM_BETHEL_ID, bethelId)
        .query(BethelInfo.class)
        .single();
  }

  private List<MemberInfo> fetchMembers(Long bethelId) {
    return jdbcClient
        .sql(
            """
            SELECT DISTINCT u.id AS memberId, u.name, u.birthday, u.active
            FROM users u
            JOIN permissions p ON p.user_id = u.id
            WHERE p.bethel_id = :bethelId AND p.active = TRUE AND u.deleted_at IS NULL
            ORDER BY u.name""")
        .param(PARAM_BETHEL_ID, bethelId)
        .query(MemberInfo.class)
        .list();
  }

  private List<FinancialEntry> fetchFinancialEntries(
      Long bethelId, LocalDate periodStart, LocalDate periodEnd) {
    return jdbcClient
        .sql(
            """
            SELECT id AS transactionId, type, amount, transaction_date AS transactionDate,
                   description
            FROM financial_transactions
            WHERE bethel_id = :bethelId
              AND transaction_date BETWEEN :periodStart AND :periodEnd
            ORDER BY transaction_date""")
        .param(PARAM_BETHEL_ID, bethelId)
        .param("periodStart", periodStart)
        .param("periodEnd", periodEnd)
        .query(FinancialEntry.class)
        .list();
  }

  private List<FormAnswer> fetchFormAnswers(
      Long bethelId, LocalDate periodStart, LocalDate periodEnd) {
    return jdbcClient
        .sql(
            """
            SELECT ff.section, ff.label, ra.value,
                   ff.type AS fieldType, ff.financial
            FROM reports r
            JOIN report_answers ra ON r.id = ra.report_id
            JOIN form_fields ff ON ra.field_id = ff.id
            JOIN forms f ON r.form_id = f.id
            WHERE r.bethel_id = :bethelId
              AND r.status = 'SUBMITTED'
              AND f.reference_year BETWEEN EXTRACT(YEAR FROM CAST(:periodStart AS DATE))
                                       AND EXTRACT(YEAR FROM CAST(:periodEnd AS DATE))
            ORDER BY ff.display_order""")
        .param(PARAM_BETHEL_ID, bethelId)
        .param("periodStart", periodStart)
        .param("periodEnd", periodEnd)
        .query(FormAnswer.class)
        .list();
  }
}
