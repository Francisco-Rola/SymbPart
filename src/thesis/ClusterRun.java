package thesis;

import java.util.concurrent.TimeUnit;
import java.util.function.IntPredicate;

final class ClusterRun {
  interface Transaction {
    void execute() throws Exception;
  }

  static void await(int nodes, IntPredicate ready) {
    long start = System.nanoTime();
    long limit = TimeUnit.SECONDS.toNanos(Settings.positive("readySeconds", 600));
    for (int id = 0; id < nodes; id++) {
      while (!ready.test(id)) {
        if (System.nanoTime() - start >= limit)
          throw new IllegalStateException("Timed out waiting for node " + id);
        try {
          Thread.sleep(100);
        } catch (InterruptedException interrupted) {
          Thread.currentThread().interrupt();
          throw new IllegalStateException("Interrupted waiting for cluster", interrupted);
        }
      }
    }
  }

  static void measure(Transaction transaction) {
    long duration = TimeUnit.SECONDS.toNanos(Settings.positive("runSeconds", 120));
    long interval = TimeUnit.MILLISECONDS.toNanos(Settings.positive("reportMillis", 3000));
    long start = System.nanoTime(), since = start, now = start;
    long count = 0;
    while (now - start < duration) {
      try {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        transaction.execute();
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException("Experiment interrupted", interrupted);
      } catch (Exception failure) {
        throw new IllegalStateException("Transaction failed", failure);
      }
      count++;
      now = System.nanoTime();
      if (now - since >= interval || now - start >= duration) {
        System.out.println("Transactions/s: " + count * 1_000_000_000.0 / (now - since));
        count = 0;
        since = now;
      }
    }
  }
}
