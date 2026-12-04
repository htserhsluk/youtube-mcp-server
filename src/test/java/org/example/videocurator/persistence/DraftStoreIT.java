package org.example.videocurator.persistence;

import static org.example.videocurator.domain.Models.*;
import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.example.videocurator.domain.CuratorException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class DraftStoreIT {
  @Container
  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

  @TempDir Path temp;

  @Test
  void reopensExactDraftAndConsumesItsAccountBoundApprovalOnce() {
    var dataSource =
        new DriverManagerDataSource(
            postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    Flyway.configure().dataSource(dataSource).load().migrate();
    var db = new JdbcTemplate(dataSource);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    var json = new ObjectMapper().registerModule(new JavaTimeModule());
    var clock = Clock.fixed(Instant.parse("2026-12-04T12:00:00Z"), ZoneOffset.UTC);
    var grants = temp.resolve("grants");

    var store = new DraftStore(db, tx, json, clock, grants);
    var video = new Video("AAAAAAAAAAA", "Intro", "", "", "", List.of(), 60L, "en");
    var proposal =
        new Proposal(
            2,
            "fixture-account",
            "Intro",
            "private",
            new Constraints("Intro", 60, 60, "en", 1),
            List.of(video),
            60,
            0,
            clock.instant().plusSeconds(300),
            "fixture",
            "Intro",
            Map.of());
    var draft = store.save(proposal);

    assertEquals(
        "APPROVAL_REQUIRED",
        assertThrows(CuratorException.class, () -> store.claim(draft.id(), proposal.account()))
            .code());
    store.approve(draft.id(), proposal.account(), "APPROVE " + draft.fingerprint());

    var restarted = new DraftStore(db, tx, json, clock, grants);
    assertEquals(proposal, restarted.get(draft.id(), proposal.account()).proposal());
    assertEquals(
        "DRAFT_NOT_FOUND",
        assertThrows(CuratorException.class, () -> restarted.claim(draft.id(), "other-account"))
            .code());
    assertTrue(restarted.claim(draft.id(), proposal.account()));
    assertEquals(
        "WRITE_REVIEW_REQUIRED",
        assertThrows(CuratorException.class, () -> restarted.claim(draft.id(), proposal.account()))
            .code());
  }
}
