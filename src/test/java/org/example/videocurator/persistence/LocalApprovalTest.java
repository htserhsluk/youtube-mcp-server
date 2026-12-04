package org.example.videocurator.persistence;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.jna.platform.win32.Advapi32Util;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.example.videocurator.domain.CuratorException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalApprovalTest {
  private static final String KEY = "a".repeat(64);
  private static final Instant EXPIRY = Instant.parse("2026-12-03T12:00:00Z");

  @TempDir Path temp;

  @Test
  void reopensPrivateGrantAndSpendsItOnce() {
    var directory = temp.resolve("approvals");
    new LocalApproval(directory).issue(KEY, EXPIRY);
    new LocalApproval(directory).claim(KEY, EXPIRY);
    assertEquals(
        "WRITE_REVIEW_REQUIRED",
        assertThrows(CuratorException.class, () -> new LocalApproval(directory).claim(KEY, EXPIRY))
            .code());
  }

  @Test
  void rejectsBroadAccessOnReopenedDirectory() throws Exception {
    var directory = temp.resolve("approvals");
    new LocalApproval(directory).issue(KEY, EXPIRY);
    withEveryoneAccess(
        directory,
        AclEntryPermission.WRITE_DATA,
        () -> {
          assertStorageUnavailable(() -> new LocalApproval(directory).claim(KEY, EXPIRY));
          assertStorageUnavailable(
              () -> new LocalApproval(directory).issue("b".repeat(64), EXPIRY));
        });
    new LocalApproval(directory).claim(KEY, EXPIRY);
  }

  @Test
  void rejectsBroadReadAccessOnGrantFileWithoutSpendingIt() throws Exception {
    var directory = temp.resolve("approvals");
    new LocalApproval(directory).issue(KEY, EXPIRY);
    var grant = directory.resolve(KEY + "-" + (EXPIRY.getEpochSecond() + 1) + ".grant");
    withEveryoneAccess(
        grant,
        AclEntryPermission.READ_DATA,
        () -> assertStorageUnavailable(() -> new LocalApproval(directory).claim(KEY, EXPIRY)));
    new LocalApproval(directory).claim(KEY, EXPIRY);
  }

  private static void withEveryoneAccess(Path path, AclEntryPermission permission, Runnable check)
      throws Exception {
    var view =
        Files.getFileAttributeView(path, AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
    if (view == null) {
      var original = Files.getPosixFilePermissions(path);
      var changed = EnumSet.copyOf(original);
      changed.add(
          permission == AclEntryPermission.WRITE_DATA
              ? PosixFilePermission.OTHERS_WRITE
              : PosixFilePermission.OTHERS_READ);
      Files.setPosixFilePermissions(path, changed);
      try {
        check.run();
      } finally {
        Files.setPosixFilePermissions(path, original);
      }
      return;
    }
    var lookup = path.getFileSystem().getUserPrincipalLookupService();
    var everyone = lookup.lookupPrincipalByName(Advapi32Util.getAccountBySid("S-1-1-0").fqn);
    List<AclEntry> original = view.getAcl();
    var changed = new ArrayList<>(original);
    changed.add(
        AclEntry.newBuilder()
            .setType(AclEntryType.ALLOW)
            .setPrincipal(everyone)
            .setPermissions(permission)
            .build());
    view.setAcl(changed);
    try {
      check.run();
    } finally {
      view.setAcl(original);
    }
  }

  private static void assertStorageUnavailable(Runnable operation) {
    assertEquals(
        "APPROVAL_STORAGE_UNAVAILABLE",
        assertThrows(CuratorException.class, operation::run).code());
  }
}
