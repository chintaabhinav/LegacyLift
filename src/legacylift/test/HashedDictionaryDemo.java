package legacylift.test;

import java.util.Iterator;
import java.util.NoSuchElementException;
import legacylift.adt.DictionaryInterface;
import legacylift.ds.HashedDictionary;

/** A demo driver for HashedDictionary, in the style of LinkedBagDemo1.
    Tests an empty dictionary, one entry, many entries, replacing values,
    removal, collisions, negative hash codes, null arguments, iterators,
    resizing, and the capacity limit.
    Original (LegacyLift). */
public class HashedDictionaryDemo
{
   public static void main(String[] args)
   {
      System.out.println("--- Testing an empty dictionary ---");
      DictionaryInterface<String, Integer> dictionary = new HashedDictionary<>();
      check("isEmpty() is true", dictionary.isEmpty());
      check("getSize() is 0", dictionary.getSize() == 0);
      check("contains(\"A\") is false", !dictionary.contains("A"));
      check("getValue(\"A\") returns null (missing key)", dictionary.getValue("A") == null);
      check("remove(\"A\") returns null (missing key)", dictionary.remove("A") == null);
      check("getSize() still 0 after missing-key remove", dictionary.getSize() == 0);
      Iterator<String> emptyKeys = dictionary.getKeyIterator();
      check("key iterator hasNext() is false", !emptyKeys.hasNext());
      check("key iterator next() throws NoSuchElementException",
            throwsException(() -> emptyKeys.next(), NoSuchElementException.class));

      System.out.println("\n--- Testing one entry ---");
      check("add(\"A\", 1) returns null (new key)", dictionary.add("A", 1) == null);
      check("getSize() is 1", dictionary.getSize() == 1);
      check("isEmpty() is false", !dictionary.isEmpty());
      check("contains(\"A\") is true", dictionary.contains("A"));
      check("getValue(\"A\") is 1", dictionary.getValue("A") == 1);

      System.out.println("\n--- Testing replacing a value ---");
      check("add(\"A\", 99) returns old value 1", dictionary.add("A", 99) == 1);
      check("getValue(\"A\") is now 99", dictionary.getValue("A") == 99);
      check("getSize() still 1", dictionary.getSize() == 1);

      System.out.println("\n--- Testing remove ---");
      check("remove(\"A\") returns 99", dictionary.remove("A") == 99);
      check("contains(\"A\") is false after remove", !dictionary.contains("A"));
      check("getSize() is 0 after remove", dictionary.getSize() == 0);
      check("remove(\"A\") again returns null", dictionary.remove("A") == null);
      check("getValue(\"A\") after remove returns null", dictionary.getValue("A") == null);
      check("re-add(\"A\", 5) returns null", dictionary.add("A", 5) == null);
      check("getValue(\"A\") is 5", dictionary.getValue("A") == 5);

      System.out.println("\n--- Testing many entries (resizing from default capacity) ---");
      DictionaryInterface<String, Integer> many = new HashedDictionary<>();
      for (int count = 0; count < 1000; count++)
         many.add("key" + count, count);
      check("added 1000: getSize() is 1000", many.getSize() == 1000);
      boolean allFound = true;
      for (int count = 0; count < 1000; count++)
      {
         if (!many.contains("key" + count) || many.getValue("key" + count) != count)
            allFound = false;
      } // end for
      check("all 1000 keys map to the right values after resizing", allFound);
      check("contains(\"key1000\") is false", !many.contains("key1000"));
      for (int count = 0; count < 1000; count = count + 2)
         many.remove("key" + count);
      check("removed 500 even keys: getSize() is 500", many.getSize() == 500);
      boolean oddsRemain = true;
      for (int count = 0; count < 1000; count++)
      {
         boolean shouldExist = (count % 2 == 1);
         if (many.contains("key" + count) != shouldExist)
            oddsRemain = false;
      } // end for
      check("only odd keys remain", oddsRemain);

      System.out.println("\n--- Testing iterators ---");
      int keyCount = 0;
      boolean keysValid = true;
      Iterator<String> keys = many.getKeyIterator();
      Iterator<Integer> values = many.getValueIterator();
      while (keys.hasNext())
      {
         String key = keys.next();
         Integer value = values.next();
         if (!key.equals("key" + value) || many.getValue(key) != value)
            keysValid = false;
         keyCount++;
      } // end while
      check("key iterator visits 500 keys", keyCount == 500);
      check("value iterator matches key iterator order", keysValid);
      check("value iterator is also finished", !values.hasNext());
      check("iterator remove() throws UnsupportedOperationException",
            throwsException(() -> many.getKeyIterator().remove(),
                            UnsupportedOperationException.class));

      System.out.println("\n--- Testing collisions ---");
      DictionaryInterface<CollidingKey, String> colliding = new HashedDictionary<>();
      CollidingKey k1 = new CollidingKey("one");
      CollidingKey k2 = new CollidingKey("two");
      CollidingKey k3 = new CollidingKey("three");
      colliding.add(k1, "1");
      colliding.add(k2, "2");
      colliding.add(k3, "3");
      check("3 keys with the same hash code: all found",
            "1".equals(colliding.getValue(k1)) && "2".equals(colliding.getValue(k2))
            && "3".equals(colliding.getValue(k3)));
      colliding.remove(k2);
      check("after removing middle key, third key still found (probes past removed slot)",
            "3".equals(colliding.getValue(k3)));
      check("removed key is not found", !colliding.contains(k2));
      check("getValue(removed key) returns null", colliding.getValue(k2) == null);
      colliding.add(k3, "3b");
      check("re-adding existing key past removed slot replaces it (no duplicate)",
            colliding.getSize() == 2 && "3b".equals(colliding.getValue(k3)));

      System.out.println("\n--- Testing edge cases ---");
      DictionaryInterface<String, Integer> edge = new HashedDictionary<>();
      edge.add("polygenelubricants", 1); // hashCode() is Integer.MIN_VALUE
      check("key with hash code Integer.MIN_VALUE works",
            edge.getValue("polygenelubricants") == 1);
      DictionaryInterface<Integer, Integer> negatives = new HashedDictionary<>();
      negatives.add(-7, 7);
      check("negative Integer key works", negatives.getValue(-7) == 7);
      DictionaryInterface<Integer, Integer> churn = new HashedDictionary<>(1);
      for (int count = 0; count < 10000; count++)
      {
         churn.add(count, count);
         churn.remove(count);
      } // end for
      check("10000 add/remove cycles in a tiny table finish (no endless probing)",
            churn.isEmpty());
      check("missing key search after churn returns false", !churn.contains(-1));
      edge.clear();
      check("clear(): isEmpty() is true", edge.isEmpty());
      check("clear(): contains() is false", !edge.contains("polygenelubricants"));

      System.out.println("\n--- Testing null arguments ---");
      check("add(null, 1) throws IllegalArgumentException",
            throwsException(() -> dictionary.add(null, 1), IllegalArgumentException.class));
      check("add(\"B\", null) throws IllegalArgumentException",
            throwsException(() -> dictionary.add("B", null), IllegalArgumentException.class));
      check("getValue(null) throws IllegalArgumentException",
            throwsException(() -> dictionary.getValue(null), IllegalArgumentException.class));
      check("remove(null) throws IllegalArgumentException",
            throwsException(() -> dictionary.remove(null), IllegalArgumentException.class));
      check("contains(null) throws IllegalArgumentException",
            throwsException(() -> dictionary.contains(null), IllegalArgumentException.class));
      check("dictionary unchanged after null calls (size 1, A -> 5)",
            dictionary.getSize() == 1 && dictionary.getValue("A") == 5);

      System.out.println("\n--- Testing capacity limits ---");
      final int max = HashedDictionary.MAX_CAPACITY;
      check("new HashedDictionary<>(0) throws IllegalArgumentException",
            throwsException(() -> new HashedDictionary<String, String>(0),
                            IllegalArgumentException.class));
      check("new HashedDictionary<>(MAX_CAPACITY + 1) throws IllegalStateException",
            throwsException(() -> new HashedDictionary<String, String>(max + 1),
                            IllegalStateException.class));
      DictionaryInterface<Integer, Integer> full = new HashedDictionary<>();
      for (int count = 0; count < max; count++)
         full.add(count, count);
      check("default dictionary grows to MAX_CAPACITY (" + max + ")",
            full.getSize() == max);
      check("adding a new key beyond MAX_CAPACITY throws IllegalStateException",
            throwsException(() -> full.add(-1, -1), IllegalStateException.class));
      check("replacing an existing key at MAX_CAPACITY still works",
            full.add(0, 42) == 0 && full.getValue(0) == 42);
      check("size still MAX_CAPACITY", full.getSize() == max);

      System.out.println("\nDone.");
   } // end main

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

   // A key whose hash code is always the same, to force collisions.
   private static class CollidingKey
   {
      private final String name;

      private CollidingKey(String keyName)
      {
         name = keyName;
      } // end constructor

      @Override
      public int hashCode()
      {
         return 7;
      } // end hashCode

      @Override
      public boolean equals(Object other)
      {
         return (other instanceof CollidingKey)
                && name.equals(((CollidingKey) other).name);
      } // end equals
   } // end CollidingKey
} // end HashedDictionaryDemo
