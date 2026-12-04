package org.example.videocurator.persistence;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.example.videocurator.domain.CuratorException;

/**
 * A PostgreSQL restore cannot recreate a local capability. One byte in a user-private directory
 * records whether an exact-draft grant is available or spent.
 */
final class LocalApproval {
  private static final byte AVAILABLE = 1;
  private static final byte SPENT = 0;
  private final Path directory;

  LocalApproval(Path directory) {
    this.directory = directory;
  }

  static Path defaultDirectory() {
    String local = System.getenv("LOCALAPPDATA");
    return Path.of(
        local == null ? System.getProperty("user.home") : local,
        "EducationalVideoCurator-approvals");
  }

  void issue(String key, Instant draftExpiry) {
    try {
      ensureDirectory();
      Path path = path(key, draftExpiry);
      try (var file =
          FileChannel.open(
              path,
              Set.of(StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE),
              privatePermissions(directory, false))) {
        checkPermissions(path, false);
        write(file, AVAILABLE);
      }
    } catch (FileAlreadyExistsException e) {
      throw new CuratorException(
          "WRITE_REVIEW_REQUIRED",
          "This draft already has a local approval record. Inspect prior writes.");
    } catch (IOException e) {
      throw unavailable();
    }
  }

  void claim(String key, Instant draftExpiry) {
    try {
      checkDirectory();
      if (spend(path(key, draftExpiry), true)) return;
    } catch (NoSuchFileException e) {
      // A restored or legacy approval has no corresponding local capability.
    } catch (IOException | OverlappingFileLockException e) {
      throw unavailable();
    }
    throw new CuratorException(
        "WRITE_REVIEW_REQUIRED",
        "Local approval is missing or already spent. Inspect prior writes before planning a new draft.");
  }

  void revoke(String key) {
    try {
      checkDirectory();
      try (var files = Files.newDirectoryStream(directory, key + "-*.grant")) {
        for (Path file : files) if (spend(file, false)) Files.deleteIfExists(file);
      }
    } catch (NoSuchFileException e) {
      // The local approval directory does not exist.
    } catch (IOException | OverlappingFileLockException e) {
      throw unavailable();
    }
  }

  void cleanup(Instant now) {
    try {
      checkDirectory();
      try (var files = Files.newDirectoryStream(directory, "*.grant")) {
        for (Path file : files) {
          var name = file.getFileName().toString();
          if (name.matches("[0-9a-f]{64}-[0-9]{1,12}\\.grant")) {
            long expires = Long.parseLong(name.substring(65, name.length() - 6));
            if (expires <= now.getEpochSecond()) Files.deleteIfExists(file);
          }
        }
      }
    } catch (NoSuchFileException e) {
      // Installation has never issued a grant, or a directory entry was concurrently removed.
    } catch (IOException e) {
      throw unavailable();
    }
  }

  private static boolean spend(Path path, boolean requireAvailable) throws IOException {
    try {
      checkPermissions(path, false);
      try (var file =
              FileChannel.open(
                  path,
                  StandardOpenOption.READ,
                  StandardOpenOption.WRITE,
                  LinkOption.NOFOLLOW_LINKS);
          var lock = file.lock()) {
        if (requireAvailable) {
          var state = ByteBuffer.allocate(1);
          if (file.size() != 1 || file.read(state, 0) != 1 || state.get(0) != AVAILABLE)
            return false;
        }
        write(file, SPENT);
        return true;
      }
    } catch (NoSuchFileException e) {
      return false;
    }
  }

  private static void write(FileChannel file, byte value) throws IOException {
    if (file.write(ByteBuffer.wrap(new byte[] {value}), 0) != 1) {
      throw new IOException("Incomplete local approval write");
    }
    file.force(true);
  }

  private Path path(String key, Instant draftExpiry) {
    // Round up so cleanup cannot precede the exact timestamp in the immutable proposal.
    return directory.resolve(key + "-" + (draftExpiry.getEpochSecond() + 1) + ".grant");
  }

  private void ensureDirectory() throws IOException {
    try {
      Files.createDirectory(directory, privatePermissions(directory.getParent(), true));
    } catch (FileAlreadyExistsException e) {
      // Another local process already initialized the same directory.
    }
    checkDirectory();
  }

  private void checkDirectory() throws IOException {
    checkPermissions(directory, true);
  }

  private static FileAttribute<?> privatePermissions(Path parent, boolean directory)
      throws IOException {
    if (Files.getFileAttributeView(parent, AclFileAttributeView.class) == null) {
      return PosixFilePermissions.asFileAttribute(
          PosixFilePermissions.fromString(directory ? "rwx------" : "rw-------"));
    }
    var builder =
        AclEntry.newBuilder()
            .setType(AclEntryType.ALLOW)
            .setPrincipal(Files.getOwner(parent))
            .setPermissions(EnumSet.allOf(AclEntryPermission.class));
    if (directory) builder.setFlags(AclEntryFlag.FILE_INHERIT, AclEntryFlag.DIRECTORY_INHERIT);
    var owner = builder.build();
    return new FileAttribute<List<AclEntry>>() {
      @Override
      public String name() {
        return "acl:acl";
      }

      @Override
      public List<AclEntry> value() {
        return List.of(owner);
      }
    };
  }

  private static void checkPermissions(Path path, boolean directory) throws IOException {
    var attributes =
        Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    if (directory ? !attributes.isDirectory() : !attributes.isRegularFile()) {
      throw new IOException("Invalid local approval path");
    }
    if (Files.getFileAttributeView(path, AclFileAttributeView.class, LinkOption.NOFOLLOW_LINKS)
        != null) {
      WindowsApprovalAccess.check(path);
      return;
    }
    var permissions =
        Files.readAttributes(path, PosixFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    if (!permissions.owner().equals(Files.getOwner(path.getParent()))
        || !PosixFilePermissions.toString(permissions.permissions())
            .equals(directory ? "rwx------" : "rw-------")) {
      throw new IOException("Insecure local approval permissions");
    }
  }

  private static CuratorException unavailable() {
    return new CuratorException(
        "APPROVAL_STORAGE_UNAVAILABLE", "Local approval storage could not be used safely.");
  }
}
