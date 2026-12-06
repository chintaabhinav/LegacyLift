package legacylift.test;

import java.util.Comparator;
import java.util.Random;
import legacylift.ds.InsertionSort;
import legacylift.ds.MergeSort;

/** A timing demo comparing InsertionSort and MergeSort on random
    integers, in the same format as DuplicateTimingDemo.
    Algorithm A: InsertionSort, O(n^2).
    Algorithm B: MergeSort, O(n log n).
    Each algorithm runs 5 times per size on a fresh copy of the same
    data, and the median time is reported.
    Original (LegacyLift). */
public class SortTimingDemo
{
   private static final long SEED = 6205; // Fixed so every run uses the same data
   private static final int RUNS = 5;     // Timed runs per algorithm per size
   private static final Comparator<Integer> ASCENDING = Comparator.naturalOrder();

   public static void main(String[] args)
   {
      // Warm up the JVM so the first timed runs are not unfairly slow.
      // A single small run is not enough: the JIT compiler only optimizes
      // a method after it has run many times, so warm up with several
      // medium-sized sorts.
      Integer[] warmUp = randomIntegers(5000, new Random(SEED + 1));
      for (int run = 0; run < 10; run++)
      {
         InsertionSort.sort(copyOf(warmUp), warmUp.length, ASCENDING);
         MergeSort.sort(copyOf(warmUp), warmUp.length, ASCENDING);
      } // end for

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

   // Times each sort RUNS times on copies of the same random data, prints
   // the median times, and checks results. Returns {median A ms, median B ms}.
   private static double[] timeBoth(int n)
   {
      Integer[] original = randomIntegers(n, new Random(SEED));
      long[] timesA = new long[RUNS];
      long[] timesB = new long[RUNS];
      Integer[] resultA = null;
      Integer[] resultB = null;

      for (int run = 0; run < RUNS; run++)
      {
         resultA = copyOf(original); // Copying is not timed
         long start = System.nanoTime();
         InsertionSort.sort(resultA, n, ASCENDING);
         timesA[run] = System.nanoTime() - start;

         resultB = copyOf(original);
         start = System.nanoTime();
         MergeSort.sort(resultB, n, ASCENDING);
         timesB[run] = System.nanoTime() - start;
      } // end for

      double msA = median(timesA) / 1e6;
      double msB = median(timesB) / 1e6;

      System.out.println("n = " + n + " random integers, median of " + RUNS + " runs");
      System.out.printf("   Algorithm A (InsertionSort, O(n^2)):   %10.3f ms%n", msA);
      System.out.printf("   Algorithm B (MergeSort, O(n log n)):   %10.3f ms%n", msB);
      System.out.printf("   B is about %.0f times faster than A%n", msA / msB);
      check("A's result is sorted", isSorted(resultA));
      check("B's result is sorted", isSorted(resultB));
      check("A and B give identical results", sameContents(resultA, resultB));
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
      System.out.println("   n change         | n grew | A grew (expect n^2) | B grew (expect n log n)");
      System.out.println("   -----------------+--------+---------------------+------------------------");
      for (int index = 1; index < sizes.length; index++)
      {
         double nFactor = (double) sizes[index] / sizes[index - 1];
         double nLogNFactor = (sizes[index] * log2(sizes[index]))
                              / (sizes[index - 1] * log2(sizes[index - 1]));
         System.out.printf("   %6d -> %-6d | %5.0fx | %8.1fx (%5.0fx)  | %6.1fx (%4.1fx)%n",
                           sizes[index - 1], sizes[index], nFactor,
                           medianA[index] / medianA[index - 1], nFactor * nFactor,
                           medianB[index] / medianB[index - 1], nLogNFactor);
      } // end for
      System.out.println();
   } // end printSummary

   private static double log2(int x)
   {
      return Math.log(x) / Math.log(2);
   } // end log2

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

   private static Integer[] randomIntegers(int n, Random generator)
   {
      Integer[] result = new Integer[n];
      for (int index = 0; index < n; index++)
         result[index] = generator.nextInt();
      return result;
   } // end randomIntegers

   private static Integer[] copyOf(Integer[] source)
   {
      Integer[] copy = new Integer[source.length];
      for (int index = 0; index < source.length; index++)
         copy[index] = source[index];
      return copy;
   } // end copyOf

   private static boolean isSorted(Integer[] a)
   {
      for (int index = 1; index < a.length; index++)
      {
         if (a[index - 1] > a[index])
            return false;
      } // end for
      return true;
   } // end isSorted

   private static boolean sameContents(Integer[] first, Integer[] second)
   {
      if (first.length != second.length)
         return false;
      for (int index = 0; index < first.length; index++)
      {
         if (!first[index].equals(second[index]))
            return false;
      } // end for
      return true;
   } // end sameContents

   // Prints OK or ERROR for one check.
   private static void check(String description, boolean passed)
   {
      if (passed)
         System.out.println("   OK    " + description);
      else
         System.out.println("   ERROR " + description);
   } // end check
} // end SortTimingDemo
