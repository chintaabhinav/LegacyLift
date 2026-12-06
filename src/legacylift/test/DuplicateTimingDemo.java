package legacylift.test;

import java.util.Random;
import legacylift.adt.DictionaryInterface;
import legacylift.ds.HashedDictionary;

/** A timing demo comparing two ways to find duplicate strings,
    in the style of the Algorithm A/B/C timing output of Lecture 14.
    Algorithm A: pairwise comparison, like hasDuplicates, O(n^2).
    Algorithm B: one pass with a HashedDictionary, O(n) average.
    Each algorithm runs 5 times per size and the median time is reported,
    so the numbers are stable from run to run. Both mark every entry that
    repeats an earlier entry; the demo checks that they mark exactly the
    same entries.
    Original (LegacyLift). */
public class DuplicateTimingDemo
{
   private static final long SEED = 6205; // Fixed so every run uses the same data
   private static final int RUNS = 5;     // Timed runs per algorithm per size

   public static void main(String[] args)
   {
      // Warm up the JVM so the first timed run is not unfairly slow
      String[] warmUp = generateStrings(1000, new Random(SEED));
      findDuplicatesPairwise(warmUp);
      findDuplicatesHashed(warmUp);

      int[] sizes = {1000, 10000, 50000};
      double[] medianA = new double[sizes.length];
      double[] medianB = new double[sizes.length];
      for (int index = 0; index < sizes.length; index++)
      {
         double[] medians = timeBoth(sizes[index]);
         medianA[index] = medians[0];
         medianB[index] = medians[1];
      } // end for

      printSummary(sizes, medianA, medianB);
      System.out.println("Done.");
   } // end main

   // Generates n strings, times each algorithm RUNS times, prints the
   // median times, and checks results. Returns {median A ms, median B ms}.
   private static double[] timeBoth(int n)
   {
      String[] data = generateStrings(n, new Random(SEED));
      int expectedRepeats = n / 10;
      long[] timesA = new long[RUNS];
      long[] timesB = new long[RUNS];
      boolean[] repeatsA = null;
      boolean[] repeatsB = null;

      for (int run = 0; run < RUNS; run++)
      {
         long start = System.nanoTime();
         repeatsA = findDuplicatesPairwise(data);
         timesA[run] = System.nanoTime() - start;

         start = System.nanoTime();
         repeatsB = findDuplicatesHashed(data);
         timesB[run] = System.nanoTime() - start;
      } // end for

      double msA = median(timesA) / 1e6;
      double msB = median(timesB) / 1e6;

      System.out.println("n = " + n + " strings (about 10% duplicates), median of "
                         + RUNS + " runs");
      System.out.printf("   Algorithm A (pairwise, O(n^2)):        %10.3f ms%n", msA);
      System.out.printf("   Algorithm B (HashedDictionary, O(n)):  %10.3f ms%n", msB);
      System.out.printf("   B is about %.0f times faster than A%n", msA / msB);

      int countA = countTrue(repeatsA);
      int countB = countTrue(repeatsB);
      System.out.println("   Repeated entries found: A = " + countA + ", B = " + countB);
      check("A finds the expected " + expectedRepeats + " repeated entries",
            countA == expectedRepeats);
      check("B finds the expected " + expectedRepeats + " repeated entries",
            countB == expectedRepeats);
      check("A and B mark exactly the same entries", sameMarks(repeatsA, repeatsB));
      System.out.println();

      double[] result = {msA, msB};
      return result;
   } // end timeBoth

   // Prints a table of median times and speedups, then how much each
   // algorithm's time grew from each size to the next.
   private static void printSummary(int[] sizes, double[] medianA, double[] medianB)
   {
      System.out.println("Summary (median of " + RUNS + " runs)");
      System.out.println("        n | A median ms | B median ms | speedup");
      System.out.println("   -------+-------------+-------------+--------");
      for (int index = 0; index < sizes.length; index++)
      {
         System.out.printf("   %6d | %11.3f | %11.3f | %6.0fx%n", sizes[index],
                           medianA[index], medianB[index],
                           medianA[index] / medianB[index]);
      } // end for
      System.out.println();

      System.out.println("Growth from one size to the next");
      System.out.println("   n change         | n grew | A grew (expect n^2) | B grew (expect n)");
      System.out.println("   -----------------+--------+---------------------+------------------");
      for (int index = 1; index < sizes.length; index++)
      {
         double nFactor = (double) sizes[index] / sizes[index - 1];
         System.out.printf("   %6d -> %-6d | %5.0fx | %8.1fx (%5.0fx)  | %6.1fx (%3.0fx)%n",
                           sizes[index - 1], sizes[index], nFactor,
                           medianA[index] / medianA[index - 1], nFactor * nFactor,
                           medianB[index] / medianB[index - 1], nFactor);
      } // end for
      System.out.println();
   } // end printSummary

   // Algorithm A: compares every pair of entries, like hasDuplicates.
   // Unlike hasDuplicates, it does not stop at the first match, because
   // we want every duplicate. Marks entry j if it equals some earlier entry i.
   // Time complexity: O(n^2) - n(n-1)/2 comparisons.
   private static boolean[] findDuplicatesPairwise(String[] array)
   {
      boolean[] isRepeat = new boolean[array.length];
      for (int i = 0; i < array.length - 1; i++)
      {
         for (int j = i + 1; j < array.length; j++)
         {
            if (array[i].equals(array[j]))
               isRepeat[j] = true;
         } // end for
      } // end for
      return isRepeat;
   } // end findDuplicatesPairwise

   // Algorithm B: one pass, remembering each string seen in a dictionary.
   // Marks entry i if its string was already seen.
   // Time complexity: O(n) average - one contains and at most one add per entry.
   private static boolean[] findDuplicatesHashed(String[] array)
   {
      boolean[] isRepeat = new boolean[array.length];
      DictionaryInterface<String, Boolean> seen = new HashedDictionary<>();
      for (int i = 0; i < array.length; i++)
      {
         if (seen.contains(array[i]))
            isRepeat[i] = true;
         else
            seen.add(array[i], Boolean.TRUE);
      } // end for
      return isRepeat;
   } // end findDuplicatesHashed

   // Returns the median of the given times. Sorts a copy with insertion
   // sort (the array is tiny), so the original order is unchanged.
   private static double median(long[] times)
   {
      long[] sorted = new long[times.length];
      for (int index = 0; index < times.length; index++)
         sorted[index] = times[index];

      for (int unsorted = 1; unsorted < sorted.length; unsorted++)
      {
         long next = sorted[unsorted];
         int index = unsorted - 1;
         while ((index >= 0) && (sorted[index] > next))
         {
            sorted[index + 1] = sorted[index];
            index--;
         } // end while
         sorted[index + 1] = next;
      } // end for

      int middle = sorted.length / 2;
      if (sorted.length % 2 == 1)
         return sorted[middle];
      return (sorted[middle - 1] + sorted[middle]) / 2.0;
   } // end median

   // Returns n strings: 90% distinct, plus 10% copies of randomly chosen
   // distinct strings, shuffled into random order.
   private static String[] generateStrings(int n, Random generator)
   {
      int duplicateCount = n / 10;
      int distinctCount = n - duplicateCount;
      String[] result = new String[n];

      for (int index = 0; index < distinctCount; index++)
         result[index] = "token_" + index + "_" + generator.nextInt(1000000);
      for (int index = distinctCount; index < n; index++)
         result[index] = result[generator.nextInt(distinctCount)];

      // Fisher-Yates shuffle
      for (int index = n - 1; index > 0; index--)
      {
         int other = generator.nextInt(index + 1);
         String temp = result[index];
         result[index] = result[other];
         result[other] = temp;
      } // end for
      return result;
   } // end generateStrings

   // Returns the number of true entries in marks.
   private static int countTrue(boolean[] marks)
   {
      int count = 0;
      for (int index = 0; index < marks.length; index++)
      {
         if (marks[index])
            count++;
      } // end for
      return count;
   } // end countTrue

   // Returns true if both arrays mark exactly the same positions.
   private static boolean sameMarks(boolean[] first, boolean[] second)
   {
      if (first.length != second.length)
         return false;
      for (int index = 0; index < first.length; index++)
      {
         if (first[index] != second[index])
            return false;
      } // end for
      return true;
   } // end sameMarks

   // Prints OK or ERROR for one check.
   private static void check(String description, boolean passed)
   {
      if (passed)
         System.out.println("   OK    " + description);
      else
         System.out.println("   ERROR " + description);
   } // end check
} // end DuplicateTimingDemo
