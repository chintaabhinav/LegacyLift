package legacylift.ds;

import java.util.Iterator;
import java.util.NoSuchElementException;
import legacylift.adt.DictionaryInterface;

/** A class that implements the ADT dictionary by using hashing with
    open addressing and linear probing (the approach of Carrano & Henry,
    Chapter 22). The hash table size is always prime and the table is
    enlarged when the load factor would exceed 0.5.
    Null keys and null values are not allowed.
    Uses in LegacyLift: rule lookup by token, duplicate code detection,
    class name -&gt; graph vertex, and the AI response cache.
    Original code in the style of Carrano & Henry. */
public class HashedDictionary<K, V> implements DictionaryInterface<K, V>
{
   /** The largest number of entries any HashedDictionary may hold. */
   public static final int MAX_CAPACITY = 1_000_000;

   private static final int DEFAULT_CAPACITY = 5;
   private static final double MAX_LOAD_FACTOR = 0.5;

   private Entry<K, V>[] hashTable; // null = never used
   private int numberOfEntries;     // Number of current (not removed) entries
   private boolean integrityOK;

   // Marks a slot whose entry was removed. Searches continue past it;
   // additions may reuse it.
   private final Entry<K, V> AVAILABLE = new Entry<>(null, null);

   /** Creates an empty dictionary that can hold about 5 entries
       before it is enlarged.
       Precondition: None.
       Postcondition: the dictionary is empty and ready for use.
       Time complexity: O(1). */
   public HashedDictionary()
   {
      this(DEFAULT_CAPACITY);
   } // end default constructor

   /** Creates an empty dictionary that can hold a given number of
       entries before it is enlarged. The hash table size is the
       smallest prime that keeps the load factor at most 0.5.
       Precondition: 1 &lt;= initialCapacity &lt;= MAX_CAPACITY.
       Postcondition: the dictionary is empty and ready for use.
       Time complexity: O(initialCapacity) to allocate the table.
       @param initialCapacity  The integer number of entries desired.
       @throws IllegalArgumentException  if initialCapacity &lt; 1.
       @throws IllegalStateException  if initialCapacity &gt; MAX_CAPACITY. */
   public HashedDictionary(int initialCapacity)
   {
      integrityOK = false;
      if (initialCapacity < 1)
         throw new IllegalArgumentException("Initial capacity must be at least 1.");
      checkCapacity(initialCapacity);

      int tableSize = getNextPrime((int) Math.ceil(initialCapacity / MAX_LOAD_FACTOR));
      hashTable = newTable(tableSize);
      numberOfEntries = 0;
      integrityOK = true;
   } // end constructor

   /** Adds a new entry, or replaces the value of an existing key.
       Precondition: key and value are not null.
       Postcondition: getValue(key) returns value. If key was new, the
       size has increased by 1; otherwise the size is unchanged.
       Time complexity: O(1) average; O(n) worst case (many collisions
       or when the table is enlarged).
       @param key    An object search key of the new entry.
       @param value  An object associated with the search key.
       @return  Either null if the new entry was added, or the value
                that was replaced.
       @throws IllegalArgumentException  if key or value is null.
       @throws IllegalStateException  if adding a new key would exceed
               MAX_CAPACITY.
       @throws SecurityException  if the dictionary is corrupt. */
   public V add(K key, V value)
   {
      checkIntegrity();
      checkNotNull(key, "key");
      checkNotNull(value, "value");

      V oldValue = null;
      int index = probe(getHashIndex(key), key);
      Entry<K, V> slot = hashTable[index];

      if ((slot != null) && (slot != AVAILABLE)) // Key found; replace value
      {
         oldValue = slot.getValue();
         slot.setValue(value);
      }
      else // Key not found; add new entry
      {
         if (numberOfEntries == MAX_CAPACITY)
            throw new IllegalStateException("Attempt to add more than the "
                                            + "allowed maximum of "
                                            + MAX_CAPACITY + " entries");
         hashTable[index] = new Entry<>(key, value);
         numberOfEntries++;
         if (isHashTableTooFull())
            enlargeHashTable();
      } // end if
      return oldValue;
   } // end add

   /** Removes the entry with a given search key.
       Returns null if the key is not present. Null is unambiguous
       because null values cannot be stored.
       Precondition: key is not null.
       Postcondition: contains(key) is false. If key was present, the
       size has decreased by 1; otherwise the dictionary is unchanged.
       Time complexity: O(1) average; O(n) worst case.
       @param key  An object search key of the entry to be removed.
       @return  The value that was associated with the search key, or
                null if key is not present.
       @throws IllegalArgumentException  if key is null.
       @throws SecurityException  if the dictionary is corrupt. */
   public V remove(K key)
   {
      checkIntegrity();
      checkNotNull(key, "key");

      int index = locate(getHashIndex(key), key);
      if (index == -1)
         return null; // Key not present

      V removedValue = hashTable[index].getValue();
      hashTable[index] = AVAILABLE;
      numberOfEntries--;
      return removedValue;
   } // end remove

   /** Retrieves the value associated with a given search key.
       Returns null if the key is not present. Null is unambiguous
       because null values cannot be stored.
       Precondition: key is not null.
       Postcondition: the dictionary is unchanged.
       Time complexity: O(1) average; O(n) worst case.
       @param key  An object search key of the entry to be retrieved.
       @return  The value associated with the search key, or null if
                key is not present.
       @throws IllegalArgumentException  if key is null.
       @throws SecurityException  if the dictionary is corrupt. */
   public V getValue(K key)
   {
      checkIntegrity();
      checkNotNull(key, "key");

      int index = locate(getHashIndex(key), key);
      if (index == -1)
         return null; // Key not present
      return hashTable[index].getValue();
   } // end getValue

   /** Sees whether a given search key is in this dictionary.
       Precondition: key is not null.
       Postcondition: the dictionary is unchanged.
       Time complexity: O(1) average; O(n) worst case.
       @param key  An object search key of the desired entry.
       @return  True if key is associated with an entry in the dictionary.
       @throws IllegalArgumentException  if key is null.
       @throws SecurityException  if the dictionary is corrupt. */
   public boolean contains(K key)
   {
      checkIntegrity();
      checkNotNull(key, "key");
      return locate(getHashIndex(key), key) != -1;
   } // end contains

   /** Creates an iterator over all search keys, in table order.
       The iterator does not support remove(), and the dictionary must
       not be changed while the iterator is in use.
       Precondition: None.
       Postcondition: the dictionary is unchanged.
       Time complexity: O(1) to create; O(table size) to traverse.
       @return  An iterator over the search keys.
       @throws SecurityException  if the dictionary is corrupt. */
   public Iterator<K> getKeyIterator()
   {
      checkIntegrity();
      return new KeyIterator();
   } // end getKeyIterator

   /** Creates an iterator over all values, in the same order as
       getKeyIterator() returns their keys. The iterator does not
       support remove(), and the dictionary must not be changed while
       the iterator is in use.
       Precondition: None.
       Postcondition: the dictionary is unchanged.
       Time complexity: O(1) to create; O(table size) to traverse.
       @return  An iterator over the values.
       @throws SecurityException  if the dictionary is corrupt. */
   public Iterator<V> getValueIterator()
   {
      checkIntegrity();
      return new ValueIterator();
   } // end getValueIterator

   /** Sees whether this dictionary is empty.
       Precondition: None.
       Postcondition: the dictionary is unchanged.
       Time complexity: O(1).
       @return  True if the dictionary is empty. */
   public boolean isEmpty()
   {
      return numberOfEntries == 0;
   } // end isEmpty

   /** Gets the number of entries in this dictionary.
       Precondition: None.
       Postcondition: the dictionary is unchanged.
       Time complexity: O(1).
       @return  The number of key-value pairs in the dictionary. */
   public int getSize()
   {
      return numberOfEntries;
   } // end getSize

   /** Removes all entries. The table keeps its current size.
       Precondition: None.
       Postcondition: getSize() is 0.
       Time complexity: O(table size).
       @throws SecurityException  if the dictionary is corrupt. */
   public void clear()
   {
      checkIntegrity();
      for (int index = 0; index < hashTable.length; index++)
      {
         hashTable[index] = null;
      } // end for
      numberOfEntries = 0;
   } // end clear

   // Returns the home index of key: its hash code reduced to the table
   // size, made non-negative.
   private int getHashIndex(K key)
   {
      int hashIndex = key.hashCode() % hashTable.length;
      if (hashIndex < 0)
         hashIndex = hashIndex + hashTable.length;
      return hashIndex;
   } // end getHashIndex

   // Linear probing for add. Starting at index, returns either the index
   // of the entry containing key, or the index where key should be added
   // (the first removed slot seen, otherwise the first never-used slot).
   // Checks at most hashTable.length slots, so it always stops even when
   // removed markers fill every empty slot.
   private int probe(int index, K key)
   {
      int availableIndex = -1; // First removed slot seen, if any
      int probes = 0;
      while ((probes < hashTable.length) && (hashTable[index] != null))
      {
         Entry<K, V> slot = hashTable[index];
         if (slot == AVAILABLE)
         {
            if (availableIndex == -1)
               availableIndex = index;
         }
         else if (key.equals(slot.getKey()))
         {
            return index; // Key found
         } // end if
         index = (index + 1) % hashTable.length; // Linear probing
         probes++;
      } // end while

      // Key not found: prefer a removed slot, else the never-used slot
      if (availableIndex != -1)
         return availableIndex;
      return index;
   } // end probe

   // Linear probing for search. Returns the index of the entry containing
   // key, or -1 if key is not in the table. Stops at a never-used slot or
   // after checking every slot.
   private int locate(int index, K key)
   {
      int probes = 0;
      while ((probes < hashTable.length) && (hashTable[index] != null))
      {
         Entry<K, V> slot = hashTable[index];
         if ((slot != AVAILABLE) && key.equals(slot.getKey()))
            return index;
         index = (index + 1) % hashTable.length;
         probes++;
      } // end while
      return -1;
   } // end locate

   // Returns true if the load factor is above MAX_LOAD_FACTOR.
   private boolean isHashTableTooFull()
   {
      return numberOfEntries > MAX_LOAD_FACTOR * hashTable.length;
   } // end isHashTableTooFull

   // Enlarges the table to the next prime at least twice its size and
   // rehashes every current entry. Removed markers are dropped.
   private void enlargeHashTable()
   {
      Entry<K, V>[] oldTable = hashTable;
      hashTable = newTable(getNextPrime(2 * oldTable.length));
      numberOfEntries = 0;

      for (int index = 0; index < oldTable.length; index++)
      {
         Entry<K, V> slot = oldTable[index];
         if ((slot != null) && (slot != AVAILABLE))
         {
            int newIndex = probe(getHashIndex(slot.getKey()), slot.getKey());
            hashTable[newIndex] = slot;
            numberOfEntries++;
         } // end if
      } // end for
   } // end enlargeHashTable

   // Allocates a table of the given size with all slots never used.
   private Entry<K, V>[] newTable(int size)
   {
      // The cast is safe because the new array contains null entries
      // (Java cannot create a generic array directly, hence Entry<?, ?>)
      @SuppressWarnings("unchecked")
      Entry<K, V>[] temp = (Entry<K, V>[]) new Entry<?, ?>[size];
      return temp;
   } // end newTable

   // Returns the smallest prime number that is at least integer.
   private static int getNextPrime(int integer)
   {
      if (integer <= 2)
         return 2;
      if (integer % 2 == 0)
         integer++;
      while (!isPrime(integer))
      {
         integer = integer + 2;
      } // end while
      return integer;
   } // end getNextPrime

   // Returns true if integer is prime (integer >= 2).
   private static boolean isPrime(int integer)
   {
      if (integer < 2)
         return false;
      if (integer % 2 == 0)
         return integer == 2;
      for (int divisor = 3; divisor <= integer / divisor; divisor = divisor + 2)
      {
         if (integer % divisor == 0)
            return false;
      } // end for
      return true;
   } // end isPrime

   // Throws IllegalArgumentException if anObject is null.
   private void checkNotNull(Object anObject, String name)
   {
      if (anObject == null)
         throw new IllegalArgumentException("Null " + name
                                            + " is not allowed in a dictionary.");
   } // end checkNotNull

   // Throws an exception if the client requests a capacity that is too large.
   private void checkCapacity(int capacity)
   {
      if (capacity > MAX_CAPACITY)
         throw new IllegalStateException("Attempt to create a dictionary whose "
                                         + "capacity exceeds allowed maximum of "
                                         + MAX_CAPACITY);
   } // end checkCapacity

   // Throws an exception if this object is not initialized.
   private void checkIntegrity()
   {
      if (!integrityOK)
         throw new SecurityException("HashedDictionary object is corrupt.");
   } // end checkIntegrity

   // Walks the table in index order, stopping at current entries.
   private class TableIterator
   {
      private int currentIndex; // Next table index to examine

      private TableIterator()
      {
         currentIndex = 0;
         skipToCurrentEntry();
      } // end constructor

      // Moves currentIndex forward to the next slot holding a current entry.
      private void skipToCurrentEntry()
      {
         while ((currentIndex < hashTable.length)
                && ((hashTable[currentIndex] == null)
                    || (hashTable[currentIndex] == AVAILABLE)))
         {
            currentIndex++;
         } // end while
      } // end skipToCurrentEntry

      protected boolean hasNextEntry()
      {
         return currentIndex < hashTable.length;
      } // end hasNextEntry

      protected Entry<K, V> nextEntry()
      {
         if (!hasNextEntry())
            throw new NoSuchElementException("No more entries in dictionary.");
         Entry<K, V> result = hashTable[currentIndex];
         currentIndex++;
         skipToCurrentEntry();
         return result;
      } // end nextEntry
   } // end TableIterator

   private class KeyIterator extends TableIterator implements Iterator<K>
   {
      public boolean hasNext()
      {
         return hasNextEntry();
      } // end hasNext

      public K next()
      {
         return nextEntry().getKey();
      } // end next
   } // end KeyIterator

   private class ValueIterator extends TableIterator implements Iterator<V>
   {
      public boolean hasNext()
      {
         return hasNextEntry();
      } // end hasNext

      public V next()
      {
         return nextEntry().getValue();
      } // end next
   } // end ValueIterator

   private static class Entry<S, T>
   {
      private S key;
      private T value;

      private Entry(S searchKey, T dataValue)
      {
         key = searchKey;
         value = dataValue;
      } // end constructor

      private S getKey()
      {
         return key;
      } // end getKey

      private T getValue()
      {
         return value;
      } // end getValue

      private void setValue(T newValue)
      {
         value = newValue;
      } // end setValue
   } // end Entry
} // end HashedDictionary
