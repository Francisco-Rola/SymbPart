package thesis;

import java.util.Random;

/** One stream per trace generator, optionally reproducible across JVM runs. */
final class WorkloadRandom {
  private final Random source;

  WorkloadRandom() {
    String seed = System.getProperty("symbpart.seed");
    source = seed == null ? new Random() : new Random(Long.parseLong(seed));
  }

  int nextInt(int origin, int bound) {
    return origin + source.nextInt(Math.subtractExact(bound, origin));
  }
}
