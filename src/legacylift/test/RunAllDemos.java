package legacylift.test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;

/** Runs every demo driver in sequence, in one JVM, and prints a final table
    of each demo's OK and ERROR counts with a total line. Each demo's own
    output is still shown as it runs; it is also captured, and the lines
    that start with "OK" or "ERROR" are counted. A demo that throws an
    exception counts as one extra ERROR.
    The two timing demos take longer (about 25 s), so they run last and only with the
    --with-timing flag.
    Exit code: 0 if there is no ERROR, 1 otherwise.
    Usage: java -cp bin legacylift.test.RunAllDemos [--with-timing]
    Run from the LegacyLift project folder (the demos read rules/). The demos
    find the legacy-bank sample with SampleLocator: -Dlegacylift.sample, then
    ../samples/legacy-bank, then ../legacy-bank, then samples/legacy-bank.
    Original (LegacyLift). */
public class RunAllDemos
{
   private static final long STACK_SIZE = 256L * 1024 * 1024; // Same as the scan thread

   public static void main(String[] args)
   {
      System.setProperty("java.awt.headless", "true"); // Before any demo touches Swing
      boolean withTiming = (args.length > 0) && args[0].equals("--with-timing");

      ListInterface<Result> results = new AList<>();
      results.add(run("LinkedStackDemo", LinkedStackDemo::main));
      results.add(run("BalanceCheckerDemo", BalanceCheckerDemo::main));
      results.add(run("AListDemo", AListDemo::main));
      results.add(run("HashedDictionaryDemo", HashedDictionaryDemo::main));
      results.add(run("DirectedGraphDemo", DirectedGraphDemo::main));
      results.add(run("SortDemo", SortDemo::main));
      results.add(run("LinkedQueueDemo", LinkedQueueDemo::main));
      results.add(run("FileAnalyzerDemo", FileAnalyzerDemo::main));
      results.add(run("AccuracyDemo", AccuracyDemo::main));
      results.add(run("AnalysisDemo", AnalysisDemo::main));
      results.add(run("PlannerDemo", PlannerDemo::main));
      results.add(run("GuiModelDemo", GuiModelDemo::main));
      results.add(run("TransformDemo", TransformDemo::main));
      results.add(run("TransformUiDemo", TransformUiDemo::main));
      results.add(run("OpenProjectDemo", OpenProjectDemo::main));
      if (withTiming)
      {
         results.add(run("DuplicateTimingDemo", DuplicateTimingDemo::main));
         results.add(run("SortTimingDemo", SortTimingDemo::main));
      } // end if

      int errors = printTable(results, withTiming);
      System.exit((errors > 0) ? 1 : 0); // exit also stops Swing's event thread
   } // end main

   // Runs one demo, showing its output and counting its OK and ERROR lines.
   private static Result run(String name, Demo demo)
   {
      PrintStream original = System.out;
      ByteArrayOutputStream captured = new ByteArrayOutputStream();
      System.out.println("\n==================== " + name + " ====================");
      String[] crash = new String[1];
      long start = System.currentTimeMillis();
      try (PrintStream tee = new PrintStream(new TeeStream(original, captured), true,
                                             StandardCharsets.UTF_8))
      {
         System.setOut(tee);
         // Each demo runs on a thread with a large stack, like the app's scan
         // thread, so DirectedGraph's recursive DFS on a 5000-class chain fits
         Thread worker = new Thread(null, () ->
         {
            try
            {
               demo.run(new String[0]);
            }
            catch (Exception | Error e) // Includes stack overflows
            {
               crash[0] = e.getClass().getSimpleName() + ": " + e.getMessage();
            } // end try
         }, "demo", STACK_SIZE);
         worker.start();
         worker.join();
      }
      catch (InterruptedException e)
      {
         crash[0] = "interrupted";
         Thread.currentThread().interrupt();
      }
      finally
      {
         System.out.flush();
         System.setOut(original);
      } // end try
      long millis = System.currentTimeMillis() - start;

      int ok = 0;
      int error = 0;
      String[] lines = captured.toString(StandardCharsets.UTF_8).split("\n");
      for (String line : lines)
      {
         String trimmed = line.trim(); // Timing demos indent their checks
         if (trimmed.startsWith("OK "))
            ok++;
         else if (trimmed.startsWith("ERROR "))
            error++;
      } // end for
      if (crash[0] != null)
      {
         error++;
         System.out.println("ERROR " + name + " stopped with " + crash[0]);
      } // end if
      return new Result(name, ok, error, millis, crash[0] != null);
   } // end run

   // Prints the summary table and returns the total number of errors.
   private static int printTable(ListInterface<Result> results, boolean withTiming)
   {
      System.out.println("\n==================== Summary ====================");
      String format = "%-32s %5s %6s %9s%n";
      System.out.printf(format, "Demo", "OK", "ERROR", "Time");
      System.out.println("-".repeat(55));
      int totalOk = 0;
      int totalError = 0;
      long totalMillis = 0;
      for (int position = 1; position <= results.getLength(); position++)
      {
         Result result = results.getEntry(position);
         System.out.printf(format, result.name + (result.crashed ? " (crashed)" : ""),
                           result.ok, result.error, seconds(result.millis));
         totalOk += result.ok;
         totalError += result.error;
         totalMillis += result.millis;
      } // end for
      System.out.println("-".repeat(55));
      System.out.printf(format, "Total (" + results.getLength() + " demos)", totalOk, totalError,
                        seconds(totalMillis));
      if (!withTiming)
         System.out.println("(Timing demos skipped; add --with-timing to run them.)");
      System.out.println((totalError == 0) ? "ALL PASSED" : "FAILED: " + totalError + " ERROR(s)");
      return totalError;
   } // end printTable

   private static String seconds(long millis)
   {
      return String.format("%.1f s", millis / 1000.0);
   } // end seconds

   // A demo's main method.
   private interface Demo
   {
      void run(String[] args) throws Exception;
   } // end Demo

   // One demo's counts.
   private static final class Result
   {
      private final String name;
      private final int ok;
      private final int error;
      private final long millis;
      private final boolean crashed;

      private Result(String name, int ok, int error, long millis, boolean crashed)
      {
         this.name = name;
         this.ok = ok;
         this.error = error;
         this.millis = millis;
         this.crashed = crashed;
      } // end constructor
   } // end Result

   // Writes every byte to two streams: the console and a capture buffer.
   private static final class TeeStream extends OutputStream
   {
      private final OutputStream first;
      private final OutputStream second;

      private TeeStream(OutputStream first, OutputStream second)
      {
         this.first = first;
         this.second = second;
      } // end constructor

      @Override
      public void write(int b) throws IOException
      {
         first.write(b);
         second.write(b);
      } // end write

      @Override
      public void write(byte[] bytes, int offset, int length) throws IOException
      {
         first.write(bytes, offset, length);
         second.write(bytes, offset, length);
      } // end write

      @Override
      public void flush() throws IOException
      {
         first.flush();
         second.flush();
      } // end flush

      @Override
      public void close() throws IOException
      {
         flush(); // Never close the console
      } // end close
   } // end TeeStream
} // end RunAllDemos
