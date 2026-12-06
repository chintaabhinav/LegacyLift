package legacylift.ds;

import java.util.Comparator;

/** A class with an iterative, stable insertion sort for arrays.
    Follows the insertion sort algorithm of Lectures 25-26
    (insertionSort with insertInOrder), using a Comparator instead of
    Comparable so callers can sort by any key.
    Used in LegacyLift to sort the issue report (small or nearly
    sorted arrays).
    Original code in the style of Carrano &amp; Henry. */
public final class InsertionSort
{
   private InsertionSort()
   {
   } // end private constructor (no objects; static methods only)

   /** Sorts the first n entries of an array into ascending order, as
       defined by a comparator. The sort is stable: entries that compare
       as equal keep their original relative order.
       Precondition: a and c are not null, and 0 &lt;= n &lt;= a.length.
       Postcondition: a[0] through a[n - 1] are in ascending order;
       entries at index n and beyond are unchanged.
       Time complexity: O(n^2) worst and average case; O(n) if the
       array is already sorted.
       @param a  An array of objects to be sorted.
       @param n  The number of entries, starting at index 0, to sort.
       @param c  The comparator that defines the order.
       @throws IllegalArgumentException  if a or c is null.
       @throws IndexOutOfBoundsException  if n &lt; 0 or n &gt; a.length. */
   public static <T> void sort(T[] a, int n, Comparator<? super T> c)
   {
      checkArguments(a, n, c);
      for (int unsorted = 1; unsorted < n; unsorted++)
      {
         // a[0..unsorted-1] is sorted; insert a[unsorted] into it
         T firstUnsorted = a[unsorted];
         insertInOrder(firstUnsorted, a, 0, unsorted - 1, c);
      } // end for
   } // end sort

   // Inserts anEntry into the sorted entries a[begin] through a[end],
   // shifting larger entries right by one. Uses strict "less than", so
   // anEntry stops after any equal entries; that keeps the sort stable.
   private static <T> void insertInOrder(T anEntry, T[] a, int begin, int end,
                                         Comparator<? super T> c)
   {
      int index = end;
      while ((index >= begin) && (c.compare(anEntry, a[index]) < 0))
      {
         a[index + 1] = a[index]; // Make room
         index--;
      } // end while
      a[index + 1] = anEntry; // Insert
   } // end insertInOrder

   // Throws an exception if the arguments to sort are invalid.
   private static <T> void checkArguments(T[] a, int n, Comparator<? super T> c)
   {
      if (a == null)
         throw new IllegalArgumentException("Array to sort must not be null.");
      if (c == null)
         throw new IllegalArgumentException("Comparator must not be null.");
      if ((n < 0) || (n > a.length))
         throw new IndexOutOfBoundsException("Illegal number of entries to sort: " + n
                                             + " (array length " + a.length + ")");
   } // end checkArguments
} // end InsertionSort
