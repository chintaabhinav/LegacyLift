package legacylift.adt;

import java.util.Iterator;

/** An interface for the ADT dictionary: a collection of key-value
    pairs in which each key is unique.
    Null keys and null values are not allowed.
    Method set adapted from Carrano & Henry, Listing 20-1.
    Used in LegacyLift for lookups by name, such as class name to
    dependency-graph vertex and the AI response cache. */
public interface DictionaryInterface<K, V>
{
   /** Adds a new entry to this dictionary. If the given search key
       already exists in the dictionary, replaces the corresponding value.
       Precondition: key and value are not null.
       Postcondition: getValue(key) returns value. If key was new, the
       size has increased by 1; otherwise the size is unchanged.
       @param key    An object search key of the new entry.
       @param value  An object associated with the search key.
       @return  Either null if the new entry was added to the dictionary,
                or the value that was associated with key if that value
                was replaced.
       @throws IllegalArgumentException  if key or value is null.
       @throws IllegalStateException  if adding a new key would exceed
               the dictionary's maximum capacity.
       @throws SecurityException  if the dictionary is corrupt. */
   public V add(K key, V value);

   /** Removes a specific entry from this dictionary.
       Returns null if the key is not present. Null is unambiguous
       because null values cannot be stored.
       Precondition: key is not null.
       Postcondition: contains(key) is false. If key was present, the
       size has decreased by 1; otherwise the dictionary is unchanged.
       @param key  An object search key of the entry to be removed.
       @return  The value that was associated with the search key, or
                null if key is not present.
       @throws IllegalArgumentException  if key is null.
       @throws SecurityException  if the dictionary is corrupt. */
   public V remove(K key);

   /** Retrieves from this dictionary the value associated with a given
       search key.
       Returns null if the key is not present. Null is unambiguous
       because null values cannot be stored.
       Precondition: key is not null.
       Postcondition: the dictionary is unchanged.
       @param key  An object search key of the entry to be retrieved.
       @return  The value associated with the search key, or null if
                key is not present.
       @throws IllegalArgumentException  if key is null.
       @throws SecurityException  if the dictionary is corrupt. */
   public V getValue(K key);

   /** Sees whether a specific entry is in this dictionary.
       Precondition: key is not null.
       Postcondition: the dictionary is unchanged.
       @param key  An object search key of the desired entry.
       @return  True if key is associated with an entry in the dictionary.
       @throws IllegalArgumentException  if key is null.
       @throws SecurityException  if the dictionary is corrupt. */
   public boolean contains(K key);

   /** Creates an iterator that traverses all search keys in this
       dictionary. The order is unspecified. The iterator does not
       support remove(), and the dictionary must not be changed while
       the iterator is in use.
       Precondition: None.
       Postcondition: the dictionary is unchanged.
       @return  An iterator that provides sequential access to the
                search keys in the dictionary.
       @throws SecurityException  if the dictionary is corrupt. */
   public Iterator<K> getKeyIterator();

   /** Creates an iterator that traverses all values in this dictionary.
       Values are returned in the same order as getKeyIterator() returns
       their keys. The iterator does not support remove(), and the
       dictionary must not be changed while the iterator is in use.
       Precondition: None.
       Postcondition: the dictionary is unchanged.
       @return  An iterator that provides sequential access to the values
                in this dictionary.
       @throws SecurityException  if the dictionary is corrupt. */
   public Iterator<V> getValueIterator();

   /** Sees whether this dictionary is empty.
       Precondition: None.
       Postcondition: the dictionary is unchanged.
       @return  True if the dictionary is empty. */
   public boolean isEmpty();

   /** Gets the size of this dictionary.
       Precondition: None.
       Postcondition: the dictionary is unchanged.
       @return  The number of entries (key-value pairs) currently
                in the dictionary. */
   public int getSize();

   /** Removes all entries from this dictionary.
       Precondition: None.
       Postcondition: getSize() is 0.
       @throws SecurityException  if the dictionary is corrupt. */
   public void clear();
} // end DictionaryInterface
