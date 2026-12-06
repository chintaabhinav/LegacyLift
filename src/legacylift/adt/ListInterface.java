package legacylift.adt;

/** An interface for the ADT list.
    Entries in a list have positions that begin with 1.
    Null entries are not allowed.
    Method set and 1-based positions adapted from Carrano & Henry, Listing 10-1.
    Used in LegacyLift for dependency-graph adjacency lists, the loaded
    rule list, and scan results. */
public interface ListInterface<T>
{
   /** Adds a new entry to the end of this list.
       Entries currently in the list are unaffected.
       The list's size is increased by 1.
       Precondition: newEntry is not null.
       Postcondition: newEntry is at position getLength() and the
       length has increased by 1.
       @param newEntry  The object to be added as a new entry.
       @throws IllegalArgumentException  if newEntry is null.
       @throws IllegalStateException  if the list would exceed its
               maximum capacity.
       @throws SecurityException  if the list is corrupt. */
   public void add(T newEntry);

   /** Adds a new entry at a specified position within this list.
       Entries originally at and above the specified position
       are at the next higher position within the list.
       The list's size is increased by 1.
       Precondition: newEntry is not null, and
       1 &lt;= newPosition &lt;= getLength() + 1.
       Postcondition: newEntry is at newPosition, entries that were at
       newPosition and beyond have moved up one position, and the length
       has increased by 1.
       @param newPosition  An integer that specifies the desired
                           position of the new entry.
       @param newEntry     The object to be added as a new entry.
       @throws IllegalArgumentException  if newEntry is null.
       @throws IndexOutOfBoundsException  if either
               newPosition &lt; 1 or newPosition &gt; getLength() + 1.
       @throws IllegalStateException  if the list would exceed its
               maximum capacity.
       @throws SecurityException  if the list is corrupt. */
   public void add(int newPosition, T newEntry);

   /** Removes the entry at a given position from this list.
       Entries originally at positions higher than the given
       position are at the next lower position within the list,
       and the list's size is decreased by 1.
       Precondition: 1 &lt;= givenPosition &lt;= getLength().
       Postcondition: the entry formerly at givenPosition is gone, later
       entries have moved down one position, and the length has
       decreased by 1.
       @param givenPosition  An integer that indicates the position of
                             the entry to be removed.
       @return  A reference to the removed entry.
       @throws IndexOutOfBoundsException  if either
               givenPosition &lt; 1 or givenPosition &gt; getLength().
       @throws SecurityException  if the list is corrupt. */
   public T remove(int givenPosition);

   /** Replaces the entry at a given position in this list.
       Precondition: newEntry is not null, and
       1 &lt;= givenPosition &lt;= getLength().
       Postcondition: newEntry is at givenPosition; the length and all
       other entries are unchanged.
       @param givenPosition  An integer that indicates the position of
                             the entry to be replaced.
       @param newEntry  The object that will replace the entry at the
                        position givenPosition.
       @return  The original entry that was replaced.
       @throws IllegalArgumentException  if newEntry is null.
       @throws IndexOutOfBoundsException  if either
               givenPosition &lt; 1 or givenPosition &gt; getLength().
       @throws SecurityException  if the list is corrupt. */
   public T replace(int givenPosition, T newEntry);

   /** Retrieves the entry at a given position in this list.
       Precondition: 1 &lt;= givenPosition &lt;= getLength().
       Postcondition: the list is unchanged.
       @param givenPosition  An integer that indicates the position of
                             the desired entry.
       @return  A reference to the indicated entry.
       @throws IndexOutOfBoundsException  if either
               givenPosition &lt; 1 or givenPosition &gt; getLength().
       @throws SecurityException  if the list is corrupt. */
   public T getEntry(int givenPosition);

   /** Retrieves all entries that are in this list in the order in which
       they occur in the list.
       Precondition: None.
       Postcondition: the list is unchanged.
       @return  A newly allocated array of all the entries in the list.
                If the list is empty, the returned array is empty.
       @throws SecurityException  if the list is corrupt. */
   public T[] toArray();

   /** Sees whether this list contains a given entry.
       Entries are compared with equals().
       Precondition: anEntry is not null.
       Postcondition: the list is unchanged.
       @param anEntry  The object that is the desired entry.
       @return  True if the list contains anEntry, or false if not.
       @throws IllegalArgumentException  if anEntry is null.
       @throws SecurityException  if the list is corrupt. */
   public boolean contains(T anEntry);

   /** Gets the length of this list.
       Precondition: None.
       Postcondition: the list is unchanged.
       @return  The integer number of entries currently in the list. */
   public int getLength();

   /** Sees whether this list is empty.
       Precondition: None.
       Postcondition: the list is unchanged.
       @return  True if the list is empty, or false if not. */
   public boolean isEmpty();

   /** Removes all entries from this list.
       Precondition: None.
       Postcondition: getLength() is 0.
       @throws SecurityException  if the list is corrupt. */
   public void clear();
} // end ListInterface
