package legacylift.ds;

import java.util.Arrays;
import legacylift.adt.ListInterface;

/** A class that implements the ADT list by using a resizable array.
    Entry at list position p is stored at array index p - 1.
    Null entries are not allowed.
    Original code in the style of Carrano & Henry (follows the
    integrityOK / checkIntegrity / MAX_CAPACITY / doubleCapacity
    pattern of ResizableArrayBag). */
public class AList<T> implements ListInterface<T>
{
   private T[] list;             // Array of list entries; position p at index p - 1
   private int numberOfEntries;
   private boolean integrityOK;
   private static final int DEFAULT_CAPACITY = 25;
   /** The largest number of entries any AList may hold. */
   public static final int MAX_CAPACITY = 1_000_000;

   /** Creates an empty list whose initial capacity is 25.
       Precondition: None.
       Postcondition: the list is empty and ready for use.
       Time complexity: O(1). */
   public AList()
   {
      this(DEFAULT_CAPACITY);
   } // end default constructor

   /** Creates an empty list having a given initial capacity.
       Precondition: 1 &lt;= initialCapacity &lt;= MAX_CAPACITY.
       Postcondition: the list is empty and ready for use.
       Time complexity: O(initialCapacity) to allocate the array.
       @param initialCapacity  The integer capacity desired.
       @throws IllegalArgumentException  if initialCapacity &lt; 1.
       @throws IllegalStateException  if initialCapacity &gt; MAX_CAPACITY. */
   public AList(int initialCapacity)
   {
      integrityOK = false;
      if (initialCapacity < 1)
         throw new IllegalArgumentException("Initial capacity must be at least 1.");
      checkCapacity(initialCapacity);

      // The cast is safe because the new array contains null entries
      @SuppressWarnings("unchecked")
      T[] tempList = (T[]) new Object[initialCapacity];
      list = tempList;
      numberOfEntries = 0;
      integrityOK = true;
   } // end constructor

   /** Adds a new entry to the end of this list.
       Precondition: newEntry is not null.
       Postcondition: newEntry is at position getLength() and the
       length has increased by 1.
       Time complexity: O(1) amortized; O(n) when the array must grow.
       @param newEntry  The object to be added as a new entry.
       @throws IllegalArgumentException  if newEntry is null.
       @throws IllegalStateException  if the list would exceed MAX_CAPACITY.
       @throws SecurityException  if the list is corrupt. */
   public void add(T newEntry)
   {
      add(numberOfEntries + 1, newEntry);
   } // end add

   /** Adds a new entry at a specified position within this list,
       shifting later entries up one position.
       Precondition: newEntry is not null, and
       1 &lt;= newPosition &lt;= getLength() + 1.
       Postcondition: newEntry is at newPosition, entries that were at
       newPosition and beyond have moved up one position, and the length
       has increased by 1.
       Time complexity: O(n) - up to n entries are shifted.
       @param newPosition  The desired position of the new entry.
       @param newEntry     The object to be added as a new entry.
       @throws IllegalArgumentException  if newEntry is null.
       @throws IndexOutOfBoundsException  if either
               newPosition &lt; 1 or newPosition &gt; getLength() + 1.
       @throws IllegalStateException  if the list would exceed MAX_CAPACITY.
       @throws SecurityException  if the list is corrupt. */
   public void add(int newPosition, T newEntry)
   {
      checkIntegrity();
      checkNotNull(newEntry);
      if ((newPosition < 1) || (newPosition > numberOfEntries + 1))
         throw new IndexOutOfBoundsException(
               "Illegal position given to add operation: " + newPosition);

      ensureCapacity();
      makeRoom(newPosition);
      list[newPosition - 1] = newEntry;
      numberOfEntries++;
   } // end add

   /** Removes the entry at a given position from this list,
       shifting later entries down one position.
       Precondition: 1 &lt;= givenPosition &lt;= getLength().
       Postcondition: the entry formerly at givenPosition is gone, later
       entries have moved down one position, and the length has
       decreased by 1.
       Time complexity: O(n) - up to n - 1 entries are shifted.
       @param givenPosition  The position of the entry to be removed.
       @return  A reference to the removed entry.
       @throws IndexOutOfBoundsException  if either
               givenPosition &lt; 1 or givenPosition &gt; getLength().
       @throws SecurityException  if the list is corrupt. */
   public T remove(int givenPosition)
   {
      checkIntegrity();
      checkPosition(givenPosition, "remove");

      T result = list[givenPosition - 1];
      removeGap(givenPosition);
      list[numberOfEntries - 1] = null; // Let the old last slot be collected
      numberOfEntries--;
      return result;
   } // end remove

   /** Replaces the entry at a given position in this list.
       Precondition: newEntry is not null, and
       1 &lt;= givenPosition &lt;= getLength().
       Postcondition: newEntry is at givenPosition; the length and all
       other entries are unchanged.
       Time complexity: O(1).
       @param givenPosition  The position of the entry to be replaced.
       @param newEntry  The object that will replace the entry.
       @return  The original entry that was replaced.
       @throws IllegalArgumentException  if newEntry is null.
       @throws IndexOutOfBoundsException  if either
               givenPosition &lt; 1 or givenPosition &gt; getLength().
       @throws SecurityException  if the list is corrupt. */
   public T replace(int givenPosition, T newEntry)
   {
      checkIntegrity();
      checkNotNull(newEntry);
      checkPosition(givenPosition, "replace");

      T originalEntry = list[givenPosition - 1];
      list[givenPosition - 1] = newEntry;
      return originalEntry;
   } // end replace

   /** Retrieves the entry at a given position in this list.
       Precondition: 1 &lt;= givenPosition &lt;= getLength().
       Postcondition: the list is unchanged.
       Time complexity: O(1).
       @param givenPosition  The position of the desired entry.
       @return  A reference to the indicated entry.
       @throws IndexOutOfBoundsException  if either
               givenPosition &lt; 1 or givenPosition &gt; getLength().
       @throws SecurityException  if the list is corrupt. */
   public T getEntry(int givenPosition)
   {
      checkIntegrity();
      checkPosition(givenPosition, "getEntry");
      return list[givenPosition - 1];
   } // end getEntry

   /** Retrieves all entries in this list in list order.
       Note: the returned array's runtime type is Object[], so assign it
       to an Object[] (or read elements one at a time), not to a
       String[] or other specific array type.
       Precondition: None.
       Postcondition: the list is unchanged.
       Time complexity: O(n).
       @return  A newly allocated array of all the entries in the list.
       @throws SecurityException  if the list is corrupt. */
   public T[] toArray()
   {
      checkIntegrity();

      // The cast is safe because the new array contains null entries
      @SuppressWarnings("unchecked")
      T[] result = (T[]) new Object[numberOfEntries];
      for (int index = 0; index < numberOfEntries; index++)
      {
         result[index] = list[index];
      } // end for
      return result;
   } // end toArray

   /** Sees whether this list contains a given entry, using equals().
       Precondition: anEntry is not null.
       Postcondition: the list is unchanged.
       Time complexity: O(n).
       @param anEntry  The object that is the desired entry.
       @return  True if the list contains anEntry, or false if not.
       @throws IllegalArgumentException  if anEntry is null.
       @throws SecurityException  if the list is corrupt. */
   public boolean contains(T anEntry)
   {
      checkIntegrity();
      checkNotNull(anEntry);

      boolean found = false;
      int index = 0;
      while (!found && (index < numberOfEntries))
      {
         if (anEntry.equals(list[index]))
            found = true;
         index++;
      } // end while
      return found;
   } // end contains

   /** Gets the length of this list.
       Precondition: None.
       Postcondition: the list is unchanged.
       Time complexity: O(1).
       @return  The integer number of entries currently in the list. */
   public int getLength()
   {
      return numberOfEntries;
   } // end getLength

   /** Sees whether this list is empty.
       Precondition: None.
       Postcondition: the list is unchanged.
       Time complexity: O(1).
       @return  True if the list is empty, or false if not. */
   public boolean isEmpty()
   {
      return numberOfEntries == 0;
   } // end isEmpty

   /** Removes all entries from this list. The array keeps its
       current capacity.
       Precondition: None.
       Postcondition: getLength() is 0.
       Time complexity: O(n) - each used slot is set to null.
       @throws SecurityException  if the list is corrupt. */
   public void clear()
   {
      checkIntegrity();
      for (int index = 0; index < numberOfEntries; index++)
      {
         list[index] = null;
      } // end for
      numberOfEntries = 0;
   } // end clear

   // Doubles the capacity of the array if it is full.
   private void ensureCapacity()
   {
      if (numberOfEntries == list.length)
         doubleCapacity();
   } // end ensureCapacity

   // Doubles the size of the array list, but never beyond MAX_CAPACITY.
   // Throws IllegalStateException if the array is already at MAX_CAPACITY.
   private void doubleCapacity()
   {
      if (list.length >= MAX_CAPACITY)
         throw new IllegalStateException("Attempt to create a list whose "
                                         + "capacity exceeds allowed maximum of "
                                         + MAX_CAPACITY);
      int newLength = Math.min(2 * list.length, MAX_CAPACITY);
      checkCapacity(newLength);
      list = Arrays.copyOf(list, newLength);
   } // end doubleCapacity

   // Makes room for a new entry at newPosition by shifting the entries at
   // positions newPosition through numberOfEntries up one position.
   // Precondition: 1 <= newPosition <= numberOfEntries + 1 and the array
   //               has room for one more entry.
   private void makeRoom(int newPosition)
   {
      int newIndex = newPosition - 1;
      int lastIndex = numberOfEntries - 1;
      for (int index = lastIndex; index >= newIndex; index--)
      {
         list[index + 1] = list[index];
      } // end for
   } // end makeRoom

   // Closes the gap left by removing the entry at givenPosition by shifting
   // the entries at positions givenPosition + 1 through numberOfEntries
   // down one position.
   // Precondition: 1 <= givenPosition <= numberOfEntries.
   private void removeGap(int givenPosition)
   {
      int removedIndex = givenPosition - 1;
      int lastIndex = numberOfEntries - 1;
      for (int index = removedIndex; index < lastIndex; index++)
      {
         list[index] = list[index + 1];
      } // end for
   } // end removeGap

   // Throws IndexOutOfBoundsException unless 1 <= givenPosition <= numberOfEntries.
   private void checkPosition(int givenPosition, String operation)
   {
      if ((givenPosition < 1) || (givenPosition > numberOfEntries))
         throw new IndexOutOfBoundsException("Illegal position given to "
                                             + operation + " operation: "
                                             + givenPosition);
   } // end checkPosition

   // Throws IllegalArgumentException if anEntry is null.
   private void checkNotNull(T anEntry)
   {
      if (anEntry == null)
         throw new IllegalArgumentException("Null entries are not allowed in a list.");
   } // end checkNotNull

   // Throws an exception if the client requests a capacity that is too large.
   private void checkCapacity(int capacity)
   {
      if (capacity > MAX_CAPACITY)
         throw new IllegalStateException("Attempt to create a list whose "
                                         + "capacity exceeds allowed maximum of "
                                         + MAX_CAPACITY);
   } // end checkCapacity

   // Throws an exception if this object is not initialized.
   private void checkIntegrity()
   {
      if (!integrityOK)
         throw new SecurityException("AList object is corrupt.");
   } // end checkIntegrity
} // end AList
