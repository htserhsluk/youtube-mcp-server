package org.example.videocurator;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.CountDownLatch;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
public class McpServerApplication {
  public static void main(String[] args) {
    if (args.length == 0 || args[0].equals("mcp")) {
      var originalInput = System.in;
      var input = new StdioInput(originalInput);
      System.setIn(input);
      try (var context = SpringApplication.run(McpServerApplication.class, args)) {
        input.eof.await();
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      } finally {
        System.setIn(originalInput);
      }
    } else {
      System.setProperty("spring.ai.mcp.server.enabled", "false");
      try (var context = SpringApplication.run(McpServerApplication.class, args)) {
        int code = org.example.videocurator.cli.AdminCli.run(context, args);
        context.close();
        System.exit(code);
      }
    }
  }

  /** Observe the SDK reader's EOF without competing for any protocol input. */
  private static final class StdioInput extends FilterInputStream {
    private final CountDownLatch eof = new CountDownLatch(1);

    StdioInput(InputStream input) {
      super(input);
    }

    @Override
    public int read() throws IOException {
      return observe(super.read());
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws IOException {
      return observe(super.read(buffer, offset, length));
    }

    private int observe(int result) {
      if (result == -1) eof.countDown();
      return result;
    }
  }
}
