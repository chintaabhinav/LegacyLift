package legacylift.ds;

import java.util.Comparator;

/** A class with a recursive, stable merge sort for arrays.
    One temporary array is allocated per call to sort and reused by
    every merge, instead of allocating a new array at each level.
    Used in LegacyLift to sort the issue report by file, then by
    severity (stability makes multi-key sorting work).
    Original code in the style of Carrano &amp; Henry. */
public final class MergeSort
{
   private MergeSort()
   {
   } // end private constructor (no objects; static methods only)

   /** Sorts the first n entries of an array into ascending order, as
       defined by a comparator. The sort is stable: entries that compare
       as equal keep their original relative order.
       Precondition: a and c are not null, and 0 &lt;= n &lt;= a.length.
       Postcondition: a[0] through a[n - 1] are in ascending order;
       entries at index n and beyond are unchanged.
       Time complexity: O(n log n) in every case; O(n) extra space for
       the temporary array.
       @param a  An array of objects to be sorted.
       @param n  The number of entries, starting at index 0, to sort.
       @param c  The comparator that defines the order.
       @throws IllegalArgumentException  if a or c is null.
       @throws IndexOutOfBoundsException  if n &lt; 0 or n &gt; a.length. */
   public static <T> void sort(T[] a, int n, Comparator<? super T> c)
   {
      checkArguments(a, n, c);
      if (n < 2)
         return; // Nothing to sort

      // Allocated once and reused by every merge.
      // The cast is safe because tempArray never leaves this class.
      @SuppressWarnings("unchecked")
      T[] tempArray = (T[]) new Object[n];
      mergeSort(a, tempArray, 0, n - 1, c);
   } // end sort

   // Recursively sorts a[first] through a[last].
   private static <T> void mergeSort(T[] a, T[] tempArray, int first, int last,
                                     Comparator<? super T> c)
   {
      if (first < last)
      {
         int mid = first + (last - first) / 2; // Avoids int overflow
         mergeSort(a, tempArray, first, mid, c);
         mergeSort(a, tempArray, mid + 1, last, c);

         // If the halves are already in order, there is nothing to merge
         if (c.compare(a[mid], a[mid + 1]) > 0)
            merge(a, tempArray, first, mid, last, c);
      } // end if
   } // end mergeSort

   // Merges the sorted halves a[first..mid] and a[mid+1..last] into
   // tempArray, then copies the result back. When entries are equal,
   // takes the one from the left half first ("<="); that keeps the
   // sort stable.
   private static <T> void merge(T[] a, T[] tempArray, int first, int mid, int last,
                                 Comparator<? super T> c)
   {
      int beginHalf1 = first;
      int endHalf1 = mid;
      int beginHalf2 = mid + 1;
      int endHalf2 = last;
      int index = first; // Next available location in tempArray

      while ((beginHalf1 <= endHalf1) && (beginHalf2 <= endHalf2))
      {
         if (c.compare(a[beginHalf1], a[beginHalf2]) <= 0)
         {
            tempArray[index] = a[beginHalf1];
            beginHalf1++;
         }
         else
         {
            tempArray[index] = a[beginHalf2];
            beginHalf2++;
         } // end if
         index++;
      } // end while

      // Copy whatever remains of either half
      while (beginHalf1 <= endHalf1)
      {
         tempArray[index] = a[beginHalf1];
         beginHalf1++;
         index++;
      } // end while
      while (beginHalf2 <= endHalf2)
      {
         tempArray[index] = a[beginHalf2];
         beginHalf2++;
         index++;
      } // end while

      for (index = first; index <= last; index++)
         a[index] = tempArray[index];
   } // end merge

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
} // end MergeSort
