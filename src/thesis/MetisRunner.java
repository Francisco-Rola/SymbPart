package thesis;

import java.io.*;
import java.nio.file.*;
import java.util.*;

final class MetisRunner {
  static List<String> partition(Path input, int partitions, int count, boolean weightedVertices) {
    int timeout = Settings.positive("metisTimeoutSeconds", 300);
    Path output = Paths.get(input + ".part." + partitions);
    try {
      Files.deleteIfExists(output);
      String executable = Settings.value("gpmetis", "./resources/gpmetis");
      List<String> command = new ArrayList<>();
      command.add(executable);
      if (weightedVertices) command.add("-ufactor=100");
      command.add(input.toString());
      command.add(String.valueOf(partitions));
      Process process = new ProcessBuilder(command).inheritIO().start();
      try {
        if (!process.waitFor(timeout, java.util.concurrent.TimeUnit.SECONDS)) {
          process.destroyForcibly();
          throw new IllegalStateException("gpmetis exceeded " + timeout + " seconds");
        }
        int status = process.exitValue();
        if (status != 0) throw new IllegalStateException("gpmetis exited with status " + status);
      } catch (InterruptedException interrupted) {
        process.destroyForcibly();
        Thread.currentThread().interrupt();
        throw new IllegalStateException("Interrupted gpmetis", interrupted);
      }
      List<String> rows = Files.readAllLines(output);
      if (rows.size() != count)
        throw new IllegalStateException("Expected " + count + " assignments from " + output);
      for (String line : rows) {
        int part = Integer.parseInt(line.trim());
        if (part < 0 || part >= partitions)
          throw new IllegalStateException("Invalid partition " + part);
      }
      System.out.println("Partition assignments: " + output);
      return rows;
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot run gpmetis or load " + output, e);
    }
  }
}
