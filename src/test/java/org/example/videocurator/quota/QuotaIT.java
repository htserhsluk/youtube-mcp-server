package org.example.videocurator.quota;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.example.videocurator.domain.CuratorException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class QuotaIT {
  @Container
  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

  @Test
  void exhaustedSearchBudgetRollsBackTheGeneralReservation() {
    var dataSource =
        new DriverManagerDataSource(
            postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    Flyway.configure().dataSource(dataSource).load().migrate();
    var db = new JdbcTemplate(dataSource);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    var clock = Clock.fixed(Instant.parse("2026-12-04T12:00:00Z"), ZoneOffset.UTC);
    var quota = new QuotaService(db, tx, clock, 3, 1);

    try (var reservation = quota.reserve(0, 1)) {
      reservation.search();
    }
    var error = assertThrows(CuratorException.class, () -> quota.reserve(3, 1));
    assertEquals("QUOTA_BUDGET_EXCEEDED", error.code());

    try (var readOnly = quota.reserve(3, 0)) {
      readOnly.general(3);
    }
    assertEquals(
        3L,
        db.queryForObject(
            "SELECT consumed FROM quota_buckets WHERE bucket = ?",
            Long.class,
            QuotaService.GENERAL));
    assertEquals(
        1L,
        db.queryForObject(
            "SELECT consumed FROM quota_buckets WHERE bucket = ?",
            Long.class,
            QuotaService.SEARCH));
    assertEquals(0L, db.queryForObject("SELECT sum(reserved) FROM quota_buckets", Long.class));
  }
}
