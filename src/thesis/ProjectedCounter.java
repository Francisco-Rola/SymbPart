package thesis;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** The counting extension in the bundled OpenSMT exports a projected DIMACS file. */
final class ProjectedCounter {
  private static final Pattern COUNT = Pattern.compile("(?m)^s mc ([0-9]+)\\s*$");
  private final String opensmt = executable("opensmt");
  private final String approxmc = executable("approxmc");
  private final int timeout = Settings.positive("timeoutSeconds", 60);
  private final double epsilon = Settings.fraction("epsilon", 0.8);
  private final double delta = Settings.fraction("delta", 0.2);

  private static String executable(String name) {
    Path path =
        Paths.get(System.getProperty("symbpart." + name, "resources/" + name)).toAbsolutePath();
    if (!Files.isRegularFile(path) || !Files.isExecutable(path)) {
      throw new IllegalStateException(
          "Missing executable " + path + ". Set -Dsymbpart." + name + "=/path/to/" + name);
    }
    return path.toString();
  }

  private String run(Path dir, String... args) throws IOException {
    Path log = dir.resolve("process.log");
    Process p =
        new ProcessBuilder(args)
            .directory(dir.toFile())
            .redirectErrorStream(true)
            .redirectOutput(log.toFile())
            .start();
    try {
      if (!p.waitFor(timeout, TimeUnit.SECONDS)) {
        p.destroyForcibly().waitFor();
        throw new IOException(args[0] + " timed out after " + timeout + " seconds");
      }
    } catch (InterruptedException interrupted) {
      p.destroyForcibly();
      Thread.currentThread().interrupt();
      throw new IOException("Interrupted " + args[0], interrupted);
    }
    String output = new String(Files.readAllBytes(log), StandardCharsets.UTF_8);
    // This OpenSMT build can print a parser error and still exit successfully.
    if (p.exitValue() != 0 || output.contains("(error") || output.contains("; Error")) {
      throw new IOException(args[0] + " failed (" + p.exitValue() + "): " + output);
    }
    return output;
  }

  private int solve(String body, boolean count) {
    if (timeout < 1) throw new IllegalArgumentException("timeoutSeconds must be positive");
    try {
      Path dir = Files.createTempDirectory("symbpart-");
      try {
        String options = count ? "(set-option :count-models true)\n" : "";
        String output = count ? "(set-option :print-clauses-file \"./query.cnf\")\n" : "";
        String query =
            options
                + "(set-logic QF_BV)\n"
                + output
                + body
                + (count ? "(count-models projected)\n" : "(check-sat)\n")
                + "(exit)\n";
        Files.write(dir.resolve("query.smt2"), query.getBytes(StandardCharsets.UTF_8));
        String status = run(dir, opensmt, "query.smt2").trim();
        if (!count) {
          if ("sat".equals(status)) return 1;
          if ("unsat".equals(status)) return 0;
          throw new IOException("Expected sat or unsat from OpenSMT: " + status);
        }
        Path cnf = dir.resolve("query.cnf");
        try (Stream<String> lines = Files.lines(cnf)) {
          if (!lines.anyMatch(line -> line.matches("c ind( [1-9][0-9]*){64} 0\\s*"))) {
            throw new IOException("Expected a 64-bit item projection from the extended OpenSMT");
          }
        }
        String result = run(dir, approxmc, "query.cnf", "--epsilon=" + epsilon, "--delta=" + delta);
        Matcher match = COUNT.matcher(result);
        if (!match.find()) throw new IOException("Missing ApproxMC model count: " + result);
        int value;
        try {
          value = Integer.parseInt(match.group(1));
        } catch (NumberFormatException overflow) {
          throw new IOException(
              "Count exceeds the supported graph weight: " + match.group(1), overflow);
        }
        if (match.find()) throw new IOException("Ambiguous ApproxMC model count");
        return value;
      } finally {
        try (Stream<Path> paths = Files.walk(dir)) {
          for (Path path : (Iterable<Path>) paths.sorted(Comparator.reverseOrder())::iterator) {
            Files.delete(path);
          }
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException("Solver query failed: " + e.getMessage(), e);
    }
  }

  /** Count distinct keys, even when many assignments produce one key. */
  int count(Pair<VertexRho, VertexPhi> access, List<Pair<VertexRho, VertexPhi>> owners) {
    return solve(query(access, owners), true);
  }

  boolean intersects(Pair<VertexRho, VertexPhi> a, Pair<VertexRho, VertexPhi> b) {
    return a.getKey().getTable().equals(b.getKey().getTable())
        && solve(query(a, java.util.Collections.singletonList(b)), false) == 1;
  }

  private String query(Pair<VertexRho, VertexPhi> access, List<Pair<VertexRho, VertexPhi>> owners) {
    StringBuilder declarations = new StringBuilder("(declare-fun item () (_ BitVec 64))\n");
    String current = predicate(access, 0, declarations);
    List<String> alternatives = new ArrayList<>();
    for (Pair<VertexRho, VertexPhi> owner : owners) {
      alternatives.add(predicate(owner, alternatives.size() + 1, declarations));
    }
    String overlap =
        alternatives.isEmpty()
            ? ""
            : "(assert "
                + (alternatives.size() == 1
                    ? alternatives.get(0)
                    : "(or " + String.join(" ", alternatives) + ")")
                + ")\n";
    return declarations + "(assert " + current + ")\n" + overlap;
  }

  // Every access has independent input variables. Only the key is shared.
  private String predicate(
      Pair<VertexRho, VertexPhi> access, int index, StringBuilder declarations) {
    VertexRho rho = access.getKey();
    Map<String, String> inputs = new HashMap<>();
    List<String> tests = new ArrayList<>();
    for (String variable : new TreeSet<>(rho.getVariables())) {
      Pair<Integer, Integer> bounds = access.getValue().getPhi().get(variable);
      if (bounds == null || bounds.getKey() < 0 || bounds.getValue() < bounds.getKey()) {
        throw new IllegalArgumentException("Missing or invalid bounds for " + variable);
      }
      String symbol = "x" + index + "_" + inputs.size();
      inputs.put(variable, symbol);
      declarations.append("(declare-fun ").append(symbol).append(" () (_ BitVec 64))\n");
      range(tests, symbol, bounds.getKey(), (long) bounds.getValue() + 1);
    }
    String expression = rho.getRho().substring(rho.getRho().indexOf('>') + 1);
    String key = KeyExpression.parseRhoExpr(expression).smt(inputs);
    tests.add("(= " + (index == 0 ? "(! item :named projected)" : "item") + " " + key + ")");
    if (rho.tableSplitExists())
      range(tests, "item", rho.getLowerTableLimit(), rho.getUpperTableLimit());
    return tests.size() == 1 ? tests.get(0) : "(and " + String.join(" ", tests) + ")";
  }

  private static void range(List<String> tests, String symbol, long low, long high) {
    if (low < 0 || high < low) throw new IllegalArgumentException("Invalid range");
    if (low > 0) tests.add("(bvult " + KeyExpression.literal(low - 1) + " " + symbol + ")");
    tests.add("(bvult " + symbol + " " + KeyExpression.literal(high) + ")");
  }
}
