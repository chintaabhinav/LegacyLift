package legacylift.test;

import legacylift.adt.ListInterface;
import legacylift.ds.AList;

/** A demo driver for AList, in the style of LinkedBagDemo1.
    Tests an empty list, adding at the end, front, and middle, removing
    from the front, middle, and end, replace, invalid positions, null
    entries, and growing past the initial capacity.
    Original (LegacyLift). */
public class AListDemo
{
   public static void main(String[] args)
   {
      System.out.println("--- Testing an empty list ---");
      ListInterface<String> list = new AList<>();
      check("isEmpty() is true", list.isEmpty());
      check("getLength() is 0", list.getLength() == 0);
      check("toArray() has length 0", contentsAre(list));
      check("contains(\"A\") is false", !list.contains("A"));
      check("getEntry(1) throws IndexOutOfBoundsException",
            throwsException(() -> list.getEntry(1), IndexOutOfBoundsException.class));
      check("remove(1) throws IndexOutOfBoundsException",
            throwsException(() -> list.remove(1), IndexOutOfBoundsException.class));
      check("replace(1, \"A\") throws IndexOutOfBoundsException",
            throwsException(() -> list.replace(1, "A"), IndexOutOfBoundsException.class));

      System.out.println("\n--- Testing add at end ---");
      list.add("A");
      check("one entry: getLength() is 1", list.getLength() == 1);
      check("one entry: getEntry(1) is A", "A".equals(list.getEntry(1)));
      check("one entry: isEmpty() is false", !list.isEmpty());
      list.add("B");
      list.add("C");
      check("after add B, C: list is [A, B, C]", contentsAre(list, "A", "B", "C"));
      list.add(4, "D"); // position getLength() + 1 is the end
      check("add(4, D) at end: list is [A, B, C, D]", contentsAre(list, "A", "B", "C", "D"));

      System.out.println("\n--- Testing add at front and middle (shifting) ---");
      list.add(1, "Front");
      check("add(1, Front): list is [Front, A, B, C, D]",
            contentsAre(list, "Front", "A", "B", "C", "D"));
      list.add(3, "Mid");
      check("add(3, Mid): list is [Front, A, Mid, B, C, D]",
            contentsAre(list, "Front", "A", "Mid", "B", "C", "D"));
      check("getLength() is 6", list.getLength() == 6);
      check("contains(\"Mid\") is true", list.contains("Mid"));
      check("contains(\"Z\") is false", !list.contains("Z"));

      System.out.println("\n--- Testing remove from front, middle, and end ---");
      check("remove(1) returns Front", "Front".equals(list.remove(1)));
      check("list is [A, Mid, B, C, D]", contentsAre(list, "A", "Mid", "B", "C", "D"));
      check("remove(2) returns Mid", "Mid".equals(list.remove(2)));
      check("list is [A, B, C, D]", contentsAre(list, "A", "B", "C", "D"));
      check("remove(4) returns D", "D".equals(list.remove(4)));
      check("list is [A, B, C]", contentsAre(list, "A", "B", "C"));
      check("getLength() is 3", list.getLength() == 3);
      check("contains(\"D\") is false after removal", !list.contains("D"));

      System.out.println("\n--- Testing replace ---");
      check("replace(2, X) returns B", "B".equals(list.replace(2, "X")));
      check("list is [A, X, C]", contentsAre(list, "A", "X", "C"));
      check("getLength() still 3", list.getLength() == 3);

      System.out.println("\n--- Testing invalid positions ---");
      check("getEntry(0) throws IndexOutOfBoundsException",
            throwsException(() -> list.getEntry(0), IndexOutOfBoundsException.class));
      check("getEntry(-1) throws IndexOutOfBoundsException",
            throwsException(() -> list.getEntry(-1), IndexOutOfBoundsException.class));
      check("getEntry(4) throws IndexOutOfBoundsException (length is 3)",
            throwsException(() -> list.getEntry(4), IndexOutOfBoundsException.class));
      check("add(0, Y) throws IndexOutOfBoundsException",
            throwsException(() -> list.add(0, "Y"), IndexOutOfBoundsException.class));
      check("add(5, Y) throws IndexOutOfBoundsException (length + 2)",
            throwsException(() -> list.add(5, "Y"), IndexOutOfBoundsException.class));
      check("remove(0) throws IndexOutOfBoundsException",
            throwsException(() -> list.remove(0), IndexOutOfBoundsException.class));
      check("remove(4) throws IndexOutOfBoundsException",
            throwsException(() -> list.remove(4), IndexOutOfBoundsException.class));
      check("replace(4, Y) throws IndexOutOfBoundsException",
            throwsException(() -> list.replace(4, "Y"), IndexOutOfBoundsException.class));
      check("list unchanged after invalid calls: [A, X, C]", contentsAre(list, "A", "X", "C"));

      System.out.println("\n--- Testing null entries ---");
      check("add(null) throws IllegalArgumentException",
            throwsException(() -> list.add(null), IllegalArgumentException.class));
      check("add(1, null) throws IllegalArgumentException",
            throwsException(() -> list.add(1, null), IllegalArgumentException.class));
      check("replace(1, null) throws IllegalArgumentException",
            throwsException(() -> list.replace(1, null), IllegalArgumentException.class));
      check("contains(null) throws IllegalArgumentException",
            throwsException(() -> list.contains(null), IllegalArgumentException.class));
      check("list unchanged after null calls: [A, X, C]", contentsAre(list, "A", "X", "C"));

      System.out.println("\n--- Testing clear ---");
      list.clear();
      check("clear(): isEmpty() is true", list.isEmpty());
      check("clear(): getLength() is 0", list.getLength() == 0);
      list.add("After");
      check("add after clear(): list is [After]", contentsAre(list, "After"));

      System.out.println("\n--- Testing growth past initial capacity ---");
      ListInterface<Integer> numbers = new AList<>(3);
      for (int count = 1; count <= 50; count++)
         numbers.add(count);
      check("capacity 3, added 50: getLength() is 50", numbers.getLength() == 50);
      boolean inOrder = true;
      for (int position = 1; position <= 50; position++)
      {
         if (numbers.getEntry(position) != position)
            inOrder = false;
      } // end for
      check("all 50 entries in order after resizing", inOrder);
      numbers.add(1, 0); // shift across the resized array
      check("add(1, 0) after growth: first is 0, last is 50",
            numbers.getEntry(1) == 0 && numbers.getEntry(51) == 50);

      System.out.println("\n--- Testing capacity limits ---");
      check("new AList<>(0) throws IllegalArgumentException",
            throwsException(() -> new AList<String>(0), IllegalArgumentException.class));
      final int max = AList.MAX_CAPACITY;
      check("new AList<>(MAX_CAPACITY + 1) throws IllegalStateException",
            throwsException(() -> new AList<String>(max + 1), IllegalStateException.class));
      ListInterface<Integer> full = new AList<>();
      for (int count = 1; count <= max; count++)
         full.add(count);
      check("default list grows to exactly MAX_CAPACITY (" + max + ")",
            full.getLength() == max);
      check("adding one more entry throws IllegalStateException",
            throwsException(() -> full.add(max + 1), IllegalStateException.class));
      check("length still MAX_CAPACITY after failed add", full.getLength() == max);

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

   // Returns true if the list holds exactly the expected entries, in order.
   private static boolean contentsAre(ListInterface<String> aList, String... expected)
   {
      Object[] actual = aList.toArray(); // runtime type is Object[]
      if (actual.length != expected.length || aList.getLength() != expected.length)
         return false;
      for (int index = 0; index < expected.length; index++)
      {
         if (!expected[index].equals(actual[index]))
            return false;
      } // end for
      return true;
   } // end contentsAre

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
} // end AListDemo
