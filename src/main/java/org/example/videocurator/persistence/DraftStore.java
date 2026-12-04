package org.example.videocurator.persistence;

import static org.example.videocurator.domain.Models.*;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.example.videocurator.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

public final class DraftStore {
  private final JdbcTemplate db;
  private final TransactionTemplate tx;
  private final ObjectMapper json;
  private final Clock clock;
  private final LocalApproval localApproval;

  public DraftStore(JdbcTemplate db, TransactionTemplate tx, ObjectMapper json, Clock clock) {
    this(db, tx, json, clock, LocalApproval.defaultDirectory());
  }

  public DraftStore(
      JdbcTemplate db,
      TransactionTemplate tx,
      ObjectMapper json,
      Clock clock,
      Path approvalDirectory) {
    this.db = db;
    this.tx = tx;
    this.json = json;
    this.clock = clock;
    this.localApproval = new LocalApproval(approvalDirectory);
  }

  public record Draft(
      UUID id,
      Proposal proposal,
      String fingerprint,
      String state,
      String remoteId,
      List<Map<String, Object>> journal) {
    @com.fasterxml.jackson.annotation.JsonProperty("itemCount")
    public int itemCount() {
      return proposal.videos().size();
    }
  }

  public String canonical(Proposal p) {
    try {
      return json.writeValueAsString(p);
    } catch (Exception e) {
      throw new IllegalStateException("Proposal serialization failed");
    }
  }

  public String digest(String canonical) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(canonical.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  public Draft save(Proposal p) {
    UUID id = UUID.randomUUID();
    String text = canonical(p);
    db.update(
        "INSERT INTO drafts(id,account,proposal,fingerprint,expires_at) VALUES (?,?,?,?,?)",
        id,
        p.account(),
        text,
        digest(text),
        Timestamp.from(p.expiresAt()));
    return get(id, p.account());
  }

  public Draft get(UUID id, String account) {
    var rows =
        db.queryForList(
            """
            SELECT d.*, COALESCE(
              (SELECT json_agg(json_build_object('step',j.step,'status',j.status,
                      'remote_id',j.remote_id,'error_code',j.error_code) ORDER BY j.step)
               FROM write_journal j WHERE j.draft_id=d.id), '[]'::json)::text AS journal
            FROM drafts d WHERE d.id=? AND d.account=?
            """,
            id,
            account);
    if (rows.isEmpty())
      throw new CuratorException("DRAFT_NOT_FOUND", "No draft for this local account.");
    var r = rows.getFirst();
    String text = (String) r.get("proposal");
    if (!digest(text).equals(r.get("fingerprint")))
      throw new CuratorException("DRAFT_MISMATCH", "Stored proposal fingerprint does not match.");
    try {
      return new Draft(
          id,
          json.readValue(text, Proposal.class),
          (String) r.get("fingerprint"),
          (String) r.get("state"),
          (String) r.get("remote_id"),
          json.readValue((String) r.get("journal"), new TypeReference<>() {}));
    } catch (CuratorException e) {
      throw e;
    } catch (Exception e) {
      throw new CuratorException("DRAFT_INVALID", "Stored proposal cannot be read safely.");
    }
  }

  /** Only called by the interactive CLI, never registered as an MCP tool. */
  public void approve(UUID id, String account, String phrase) {
    tx.executeWithoutResult(
        s -> {
          db.queryForList("SELECT id FROM drafts WHERE id=? FOR UPDATE", id);
          Draft d = get(id, account);
          if (!d.state().equals("PROPOSED"))
            throw new CuratorException("DRAFT_STATE", "Only a proposed draft can be approved.");
          if (!d.proposal().expiresAt().isAfter(clock.instant()))
            throw new CuratorException("DRAFT_EXPIRED", "Draft expired.");
          if (!MessageDigest.isEqual(
              ("APPROVE " + d.fingerprint()).getBytes(StandardCharsets.UTF_8),
              Objects.toString(phrase, "").getBytes(StandardCharsets.UTF_8)))
            throw new CuratorException("APPROVAL_MISMATCH", "Typed fingerprint did not match.");
          Instant expires = clock.instant().plusSeconds(600);
          if (expires.isAfter(d.proposal().expiresAt())) expires = d.proposal().expiresAt();
          db.update(
              "INSERT INTO approvals(draft_id,account,fingerprint,expires_at) VALUES (?,?,?,?)",
              id,
              account,
              d.fingerprint(),
              Timestamp.from(expires));
          localApproval.issue(approvalKey(d), d.proposal().expiresAt());
          db.update("UPDATE drafts SET state='APPROVED' WHERE id=?", id);
        });
  }

  public boolean claim(UUID id, String account) {
    return Boolean.TRUE.equals(
        tx.execute(
            s -> {
              db.queryForList("SELECT id FROM drafts WHERE id=? FOR UPDATE", id);
              Draft d = get(id, account);
              if (d.state().equals("CREATED")) return false;
              if (!d.proposal().expiresAt().isAfter(clock.instant()))
                throw new CuratorException("DRAFT_EXPIRED", "Draft expired.");
              if (!d.state().equals("APPROVED"))
                throw new CuratorException(
                    d.state().equals("PROPOSED") ? "APPROVAL_REQUIRED" : "WRITE_REVIEW_REQUIRED",
                    "Local approval required, or prior write needs reconciliation; no replay attempted.");
              int n =
                  db.update(
                      "UPDATE approvals SET consumed_at=? WHERE draft_id=? AND account=? AND fingerprint=? AND consumed_at IS NULL AND expires_at>?",
                      Timestamp.from(clock.instant()),
                      id,
                      account,
                      d.fingerprint(),
                      Timestamp.from(clock.instant()));
              if (n != 1)
                throw new CuratorException(
                    "APPROVAL_REQUIRED", "Valid unconsumed exact-draft approval required.");
              // Spend outside PostgreSQL before its commit and before any provider mutation.
              localApproval.claim(approvalKey(d), d.proposal().expiresAt());
              db.update("UPDATE drafts SET state='CREATING' WHERE id=?", id);
              return true;
            }));
  }

  private String approvalKey(Draft draft) {
    return approvalKey(draft.id(), draft.fingerprint());
  }

  private String approvalKey(UUID id, String fingerprint) {
    return digest(id + ":" + fingerprint);
  }

  public void journal(UUID id, String step, String status, String remote, String error) {
    db.update(
        """
        INSERT INTO write_journal(draft_id,step,status,remote_id,error_code) VALUES (?,?,?,?,?)
        ON CONFLICT(draft_id,step) DO UPDATE SET status=EXCLUDED.status,
          remote_id=COALESCE(EXCLUDED.remote_id, write_journal.remote_id),
          error_code=EXCLUDED.error_code,updated_at=now()
        """,
        id,
        step,
        status,
        remote,
        error);
  }

  public void state(UUID id, String state, String remote, String error) {
    db.update(
        "UPDATE drafts SET state=?,remote_id=COALESCE(?,remote_id),error_code=? WHERE id=?",
        state,
        remote,
        error,
        id);
  }

  public void confirmCreate(UUID id, String playlist) {
    tx.executeWithoutResult(
        s -> {
          journal(id, "000-create", "CONFIRMED", playlist, null);
          state(id, "CREATING", playlist, null);
        });
  }

  public void recordFailure(UUID id, String state, String code, String newlyCreatedPlaylist) {
    tx.executeWithoutResult(
        s -> {
          if (newlyCreatedPlaylist != null)
            journal(id, "000-create", "CONFIRMED", newlyCreatedPlaylist, null);
          state(id, state, newlyCreatedPlaylist, code);
          journal(id, "999-failure", state, null, code);
        });
  }

  public int deleteAccount(String account) {
    return tx.execute(
        s -> {
          db.queryForList("SELECT id FROM drafts WHERE account=? ORDER BY id FOR UPDATE", account);
          var approved =
              db.queryForList(
                  """
                  SELECT d.id, a.fingerprint FROM drafts d JOIN approvals a ON a.draft_id=d.id
                  WHERE d.account=?
                  """,
                  account);
          for (var row : approved) {
            localApproval.revoke(
                approvalKey((UUID) row.get("id"), (String) row.get("fingerprint")));
          }
          return db.update("DELETE FROM drafts WHERE account=?", account);
        });
  }

  /** Fresh local human authorization; no model-facing route. Only a finished partial attempt. */
  public void claimRepair(UUID id, String account, String phrase) {
    tx.executeWithoutResult(
        s -> {
          db.queryForList("SELECT id FROM drafts WHERE id=? FOR UPDATE", id);
          Draft d = get(id, account);
          if (!d.state().equals("PARTIAL") || d.remoteId() == null)
            throw new CuratorException(
                "WRITE_REVIEW_REQUIRED",
                "Only a partial attempt with a known playlist can be repaired. Never resume an active/ambiguous create.");
          if (!("REPAIR " + d.fingerprint()).equals(phrase))
            throw new CuratorException(
                "APPROVAL_MISMATCH", "Review and type the exact repair fingerprint.");
          db.update("UPDATE drafts SET state='REPAIRING' WHERE id=?", id);
          invalidateItemConfirmations(id);
          journal(id, "998-repair", "HUMAN_AUTHORIZED", null, null);
        });
  }

  public void reconcileRepairItems(UUID id, int confirmedPrefixLength) {
    tx.executeWithoutResult(
        s -> {
          invalidateItemConfirmations(id);
          for (int i = 0; i < confirmedPrefixLength; i++)
            journal(id, String.format(Locale.ROOT, "%03d-item", i + 1), "CONFIRMED", null, null);
        });
  }

  private void invalidateItemConfirmations(UUID id) {
    db.update(
        """
        UPDATE write_journal SET status='ATTEMPTED',updated_at=now()
        WHERE draft_id=? AND step ~ '^[0-9]{3}-item$' AND status='CONFIRMED'
        """,
        id);
  }

  public void resolve(UUID id, String account, String phrase) {
    tx.executeWithoutResult(
        s -> {
          db.queryForList("SELECT id FROM drafts WHERE id=? FOR UPDATE", id);
          Draft d = get(id, account);
          if (!Set.of("PARTIAL", "NEEDS_MANUAL_REVIEW", "CREATING", "REPAIRING").contains(d.state())
              || !("RESOLVE " + d.fingerprint()).equals(phrase))
            throw new CuratorException(
                "APPROVAL_MISMATCH",
                "Stop all writers, inspect the remote account and type the exact resolution fingerprint.");
          db.update("UPDATE drafts SET state='RESOLVED' WHERE id=?", id);
          journal(id, "999-resolution", "MANUALLY_RESOLVED", d.remoteId(), null);
        });
  }

  public int cleanupExpired() {
    localApproval.cleanup(clock.instant());
    return tx.execute(
        s -> {
          Instant now = clock.instant();
          int removed =
              db.update(
                  "DELETE FROM drafts WHERE (expires_at<=? AND state IN ('PROPOSED','APPROVED')) OR created_at<=?",
                  Timestamp.from(now),
                  Timestamp.from(now.minus(Duration.ofDays(7))));
          LocalDate quotaCutoff =
              org.example.videocurator.quota.QuotaService.quotaDate(
                      Clock.fixed(now, clock.getZone()))
                  .minusDays(7);
          db.update("DELETE FROM quota_reservations WHERE quota_date<?", quotaCutoff);
          db.update("DELETE FROM quota_buckets WHERE quota_date<?", quotaCutoff);
          return removed;
        });
  }
}
