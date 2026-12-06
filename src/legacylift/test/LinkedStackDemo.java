package legacylift.test;

import java.util.EmptyStackException;
import legacylift.adt.StackInterface;
import legacylift.ds.LinkedStack;

/** A demo driver for LinkedStack, in the style of LinkedBagDemo1.
    Tests an empty stack, one entry, many entries, and edge cases.
    Original (LegacyLift). */
public class LinkedStackDemo
{
   public static void main(String[] args)
   {
      StackInterface<String> stack = new LinkedStack<>();

      System.out.println("--- Testing an empty stack ---");
      check("isEmpty() is true", stack.isEmpty());
      check("size() is 0", stack.size() == 0);
      check("peek() throws EmptyStackException", throwsOnPeek(stack));
      check("pop() throws EmptyStackException", throwsOnPop(stack));
      check("size() still 0 after failed pop()", stack.size() == 0);

      System.out.println("\n--- Testing one entry ---");
      stack.push("A");
      check("isEmpty() is false", !stack.isEmpty());
      check("size() is 1", stack.size() == 1);
      check("peek() returns A", "A".equals(stack.peek()));
      check("peek() does not remove (size still 1)", stack.size() == 1);
      check("pop() returns A", "A".equals(stack.pop()));
      check("isEmpty() is true after pop()", stack.isEmpty());
      check("size() is 0 after pop()", stack.size() == 0);

      System.out.println("\n--- Testing many entries ---");
      String[] items = {"A", "B", "C", "D", "E"};
      for (int index = 0; index < items.length; index++)
         stack.push(items[index]);
      check("size() is 5", stack.size() == 5);
      check("peek() returns E (last pushed)", "E".equals(stack.peek()));
      boolean lifoOrder = true;
      for (int index = items.length - 1; index >= 0; index--)
      {
         if (!items[index].equals(stack.pop()))
            lifoOrder = false;
      } // end for
      check("pop() returns E, D, C, B, A (LIFO order)", lifoOrder);
      check("isEmpty() is true after popping all", stack.isEmpty());
      check("size() is 0 after popping all", stack.size() == 0);

      System.out.println("\n--- Testing edge cases ---");
      for (int count = 0; count < 10000; count++)
         stack.push("x" + count);
      check("size() is 10000 after 10000 pushes", stack.size() == 10000);
      check("peek() returns x9999", "x9999".equals(stack.peek()));
      stack.clear();
      check("clear(): isEmpty() is true", stack.isEmpty());
      check("clear(): size() is 0", stack.size() == 0);
      check("clear(): pop() throws EmptyStackException", throwsOnPop(stack));
      stack.push(null);
      check("null entry: size() is 1", stack.size() == 1);
      check("null entry: pop() returns null", stack.pop() == null);
      stack.push("P");
      stack.push("Q");
      stack.pop();
      stack.push("R");
      check("mixed push/pop: size() is 2", stack.size() == 2);
      check("mixed push/pop: peek() returns R", "R".equals(stack.peek()));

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

   // Returns true if peek() on the given stack throws EmptyStackException.
   private static boolean throwsOnPeek(StackInterface<String> aStack)
   {
      try
      {
         aStack.peek();
         return false;
      }
      catch (EmptyStackException e)
      {
         return true;
      } // end try
   } // end throwsOnPeek

   // Returns true if pop() on the given stack throws EmptyStackException.
   private static boolean throwsOnPop(StackInterface<String> aStack)
   {
      try
      {
         aStack.pop();
         return false;
      }
      catch (EmptyStackException e)
      {
         return true;
      } // end try
   } // end throwsOnPop
} // end LinkedStackDemo
