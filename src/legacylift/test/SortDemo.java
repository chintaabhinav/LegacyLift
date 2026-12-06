package legacylift.test;

import java.util.Comparator;
import java.util.Random;
import legacylift.ds.InsertionSort;
import legacylift.ds.MergeSort;

/** A demo driver for InsertionSort and MergeSort, in the style of
    LinkedBagDemo1. Every test runs on both sorts.
    Tests an empty array, one item, already sorted, reverse sorted,
    all equal, partial sorts, random data, stability, the two-pass
    multi-key sort used for the issue report, and invalid arguments.
    Original (LegacyLift). */
public class SortDemo
{
   private static final String[] NAMES = {"InsertionSort", "MergeSort"};
   private static final Comparator<Integer> ASCENDING = Comparator.naturalOrder();

   public static void main(String[] args)
   {
      for (int which = 0; which < NAMES.length; which++)
      {
         System.out.println("========== " + NAMES[which] + " ==========");
         testBasics(which);
         testStability(which);
         testTwoPassSort(which);
         testInvalidArguments(which);
         System.out.println();
      } // end for
      System.out.println("Done.");
   } // end main

   private static void testBasics(int which)
   {
      System.out.println("--- Basic cases ---");
      Integer[] empty = {};
      sort(which, empty, 0, ASCENDING);
      check("empty array: no exception, length 0", empty.length == 0);

      Integer[] untouched = {3, 1, 2};
      sort(which, untouched, 0, ASCENDING);
      check("n = 0 on [3, 1, 2]: array unchanged", same(untouched, 3, 1, 2));

      Integer[] one = {42};
      sort(which, one, 1, ASCENDING);
      check("one item: [42]", same(one, 42));

      Integer[] sorted = {1, 2, 3, 4, 5};
      sort(which, sorted, 5, ASCENDING);
      check("already sorted: [1, 2, 3, 4, 5]", same(sorted, 1, 2, 3, 4, 5));

      Integer[] reverse = {5, 4, 3, 2, 1};
      sort(which, reverse, 5, ASCENDING);
      check("reverse sorted -> [1, 2, 3, 4, 5]", same(reverse, 1, 2, 3, 4, 5));

      Integer[] equal = {7, 7, 7, 7};
      sort(which, equal, 4, ASCENDING);
      check("all equal: [7, 7, 7, 7]", same(equal, 7, 7, 7, 7));

      Integer[] withDuplicates = {3, 1, 3, 2, 1};
      sort(which, withDuplicates, 5, ASCENDING);
      check("duplicates: [3, 1, 3, 2, 1] -> [1, 1, 2, 3, 3]",
            same(withDuplicates, 1, 1, 2, 3, 3));

      Integer[] partial = {9, 8, 7, 3, 2, 1};
      sort(which, partial, 3, ASCENDING);
      check("n = 3 sorts only the first 3: [7, 8, 9, 3, 2, 1]",
            same(partial, 7, 8, 9, 3, 2, 1));

      Integer[] descending = {2, 5, 1, 4};
      sort(which, descending, 4, Comparator.reverseOrder());
      check("reverse comparator: [5, 4, 2, 1]", same(descending, 5, 4, 2, 1));

      Integer[] random = randomIntegers(1000, new Random(6205));
      long sumBefore = sum(random);
      sort(which, random, random.length, ASCENDING);
      check("1000 random integers: sorted, same total",
            isSorted(random, ASCENDING) && sum(random) == sumBefore);
   } // end testBasics

   private static void testStability(int which)
   {
      System.out.println("--- Stability ---");
      // Ids show original order; several issues share a file
      Issue[] issues = {
         new Issue(1, "B.java", 2), new Issue(2, "A.java", 3),
         new Issue(3, "B.java", 1), new Issue(4, "A.java", 1),
         new Issue(5, "C.java", 2), new Issue(6, "A.java", 2)
      };
      sort(which, issues, issues.length, BY_FILE);
      check("sorted by file: ids 2, 4, 6, 1, 3, 5 " + ids(issues),
            sameIds(issues, 2, 4, 6, 1, 3, 5));
      check("equal files keep original order (A: 2,4,6  B: 1,3)",
            keepsOriginalOrderWithinEqualKeys(issues, BY_FILE));

      Issue[] allSame = {
         new Issue(1, "X.java", 1), new Issue(2, "X.java", 1),
         new Issue(3, "X.java", 1), new Issue(4, "X.java", 1)
      };
      sort(which, allSame, allSame.length, BY_FILE);
      check("all keys equal: order unchanged (1, 2, 3, 4)", sameIds(allSame, 1, 2, 3, 4));

      Issue[] many = new Issue[500];
      Random generator = new Random(6205);
      for (int index = 0; index < many.length; index++)
         many[index] = new Issue(index, "F" + generator.nextInt(10) + ".java",
                                 generator.nextInt(4));
      sort(which, many, many.length, BY_FILE);
      check("500 issues, 10 files: sorted and stable",
            isSorted(many, BY_FILE) && keepsOriginalOrderWithinEqualKeys(many, BY_FILE));
   } // end testStability

   private static void testTwoPassSort(int which)
   {
      System.out.println("--- Two-pass multi-key sort (issue report) ---");
      Issue[] report = {
         new Issue(1, "B.java", 1), new Issue(2, "A.java", 2),
         new Issue(3, "B.java", 3), new Issue(4, "A.java", 3),
         new Issue(5, "C.java", 1), new Issue(6, "A.java", 1),
         new Issue(7, "B.java", 2)
      };
      sort(which, report, report.length, BY_SEVERITY_DESCENDING); // pass 1
      sort(which, report, report.length, BY_FILE);                // pass 2 (stable)
      // Expected: A(3,2,1) = ids 4,2,6; B(3,2,1) = ids 3,7,1; C(1) = id 5
      check("result ids are 4, 2, 6, 3, 7, 1, 5 " + ids(report),
            sameIds(report, 4, 2, 6, 3, 7, 1, 5));
      check("files in order, and within each file severity is high to low",
            isSorted(report, BY_FILE.thenComparing(BY_SEVERITY_DESCENDING)));

      Issue[] many = new Issue[1000];
      Random generator = new Random(6205);
      for (int index = 0; index < many.length; index++)
         many[index] = new Issue(index, "F" + generator.nextInt(25) + ".java",
                                 generator.nextInt(5));
      sort(which, many, many.length, BY_SEVERITY_DESCENDING);
      sort(which, many, many.length, BY_FILE);
      check("1000 issues: two passes equal one sort by (file, severity)",
            isSorted(many, BY_FILE.thenComparing(BY_SEVERITY_DESCENDING)));
   } // end testTwoPassSort

   private static void testInvalidArguments(int which)
   {
      System.out.println("--- Invalid arguments ---");
      Integer[] data = {3, 1, 2};
      check("null array throws IllegalArgumentException",
            throwsException(() -> sort(which, null, 0, ASCENDING),
                            IllegalArgumentException.class));
      check("null comparator throws IllegalArgumentException",
            throwsException(() -> sort(which, data, 3, null), IllegalArgumentException.class));
      check("n = -1 throws IndexOutOfBoundsException",
            throwsException(() -> sort(which, data, -1, ASCENDING),
                            IndexOutOfBoundsException.class));
      check("n = length + 1 throws IndexOutOfBoundsException",
            throwsException(() -> sort(which, data, 4, ASCENDING),
                            IndexOutOfBoundsException.class));
      check("array unchanged after invalid calls", same(data, 3, 1, 2));
   } // end testInvalidArguments

   // Calls the sort selected by which (0 = insertion, 1 = merge).
   private static <T> void sort(int which, T[] a, int n, Comparator<? super T> c)
   {
      if (which == 0)
         InsertionSort.sort(a, n, c);
      else
         MergeSort.sort(a, n, c);
   } // end sort

   // ----- Issue record and comparators -----

   private static class Issue
   {
      private final int id;       // Original position, to check stability
      private final String file;
      private final int severity; // Higher is more severe

      private Issue(int issueId, String fileName, int severityLevel)
      {
         id = issueId;
         file = fileName;
         severity = severityLevel;
      } // end constructor
   } // end Issue

   private static final Comparator<Issue> BY_FILE =
      (first, second) -> first.file.compareTo(second.file);
   private static final Comparator<Issue> BY_SEVERITY_DESCENDING =
      (first, second) -> Integer.compare(second.severity, first.severity);

   // ----- Helpers -----

   // Returns true if, among entries the comparator calls equal, ids increase.
   private static boolean keepsOriginalOrderWithinEqualKeys(Issue[] a, Comparator<Issue> c)
   {
      for (int index = 1; index < a.length; index++)
      {
         if ((c.compare(a[index - 1], a[index]) == 0) && (a[index - 1].id > a[index].id))
            return false;
      } // end for
      return true;
   } // end keepsOriginalOrderWithinEqualKeys

   private static <T> boolean isSorted(T[] a, Comparator<? super T> c)
   {
      for (int index = 1; index < a.length; index++)
      {
         if (c.compare(a[index - 1], a[index]) > 0)
            return false;
      } // end for
      return true;
   } // end isSorted

   private static boolean same(Integer[] actual, int... expected)
   {
      if (actual.length != expected.length)
         return false;
      for (int index = 0; index < expected.length; index++)
      {
         if (actual[index] != expected[index])
            return false;
      } // end for
      return true;
   } // end same

   private static boolean sameIds(Issue[] actual, int... expectedIds)
   {
      if (actual.length != expectedIds.length)
         return false;
      for (int index = 0; index < expectedIds.length; index++)
      {
         if (actual[index].id != expectedIds[index])
            return false;
      } // end for
      return true;
   } // end sameIds

   private static String ids(Issue[] a)
   {
      String result = "(got";
      for (int index = 0; index < a.length; index++)
         result = result + " " + a[index].id;
      return result + ")";
   } // end ids

   private static Integer[] randomIntegers(int n, Random generator)
   {
      Integer[] result = new Integer[n];
      for (int index = 0; index < n; index++)
         result[index] = generator.nextInt(1000);
      return result;
   } // end randomIntegers

   private static long sum(Integer[] a)
   {
      long total = 0;
      for (int index = 0; index < a.length; index++)
         total = total + a[index];
      return total;
   } // end sum

   // Prints OK or ERROR for one check.
   private static void check(String description, boolean passed)
   {
      if (passed)
         System.out.println("OK    " + description);
      else
         System.out.println("ERROR " + description);
   } // end check

   // Returns true if running action throws an exception of the given type.
   private static boolean throwsException(Runnable action,
                                          Class<? extends RuntimeException> type)
   {
      try
      {
         action.run();
         return false;
      }
      catch (RuntimeException e)
      {
         return type.isInstance(e);
      } // end try
   } // end throwsException
} // end SortDemo
