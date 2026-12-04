package org.example.videocurator.persistence;

import com.sun.jna.platform.win32.*;
import com.sun.jna.platform.win32.WinNT.*;
import java.io.IOException;
import java.nio.file.Path;

/** Validates effective Windows access using SIDs and the full native ACL. */
final class WindowsApprovalAccess {
  private static final String SYSTEM = "S-1-5-18";
  private static final String ADMINISTRATORS = "S-1-5-32-544";

  private WindowsApprovalAccess() {}

  static void check(Path path) throws IOException {
    try {
      var descriptor = Advapi32Util.getFileSecurityDescriptor(path.toFile(), false);
      var owner = descriptor.getOwner();
      var acl = descriptor.getDiscretionaryACL();
      String user = currentUserSid();
      if (owner == null
          || acl == null
          || !trusted(Advapi32Util.convertSidToStringSid(owner), user)) {
        throw new IOException("Insecure approval owner or missing ACL");
      }
      for (var entry : acl.getACEs()) {
        if (entry instanceof ACCESS_DENIED_ACE) continue;
        if (!(entry instanceof ACCESS_ALLOWED_ACE allowed)) {
          throw new IOException("Unsupported approval ACL entry");
        }
        // Inheritance-only entries do not grant access to this object. Each file is checked too.
        if ((allowed.AceFlags & WinNT.INHERIT_ONLY_ACE) == 0
            && !trusted(allowed.getSidString(), user)) {
          throw new IOException("Insecure approval ACL");
        }
      }
    } catch (Win32Exception e) {
      throw new IOException("Windows approval permissions could not be verified", e);
    }
  }

  private static String currentUserSid() throws IOException {
    var token = new HANDLEByReference();
    if (!Advapi32.INSTANCE.OpenProcessToken(
        Kernel32.INSTANCE.GetCurrentProcess(), WinNT.TOKEN_QUERY, token))
      throw new IOException("Windows approval identity could not be verified");
    try {
      return Advapi32Util.getTokenAccount(token.getValue()).sidString;
    } finally {
      Kernel32.INSTANCE.CloseHandle(token.getValue());
    }
  }

  private static boolean trusted(String sid, String user) {
    return sid.equals(user) || sid.equals(SYSTEM) || sid.equals(ADMINISTRATORS);
  }
}
