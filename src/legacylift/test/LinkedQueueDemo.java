package legacylift.test;

import legacylift.adt.EmptyQueueException;
import legacylift.adt.QueueInterface;
import legacylift.ds.LinkedQueue;

/** A demo driver for LinkedQueue, in the style of LinkedBagDemo1.
    Tests an empty queue, one entry, FIFO order, enqueue after the queue
    empties (lastNode reset), clear, null entries, 10,000 entries, and
    mixed enqueue/dequeue.
    Original (LegacyLift). */
public class LinkedQueueDemo
{
   public static void main(String[] args)
   {
      System.out.println("--- Testing an empty queue ---");
      QueueInterface<String> queue = new LinkedQueue<>();
      check("isEmpty() is true", queue.isEmpty());
      check("size() is 0", queue.size() == 0);
      check("getFront() throws EmptyQueueException",
            throwsException(() -> queue.getFront(), EmptyQueueException.class));
      check("dequeue() throws EmptyQueueException",
            throwsException(() -> queue.dequeue(), EmptyQueueException.class));
      check("size() still 0 after failed dequeue()", queue.size() == 0);

      System.out.println("\n--- Testing one entry ---");
      queue.enqueue("A");
      check("isEmpty() is false", !queue.isEmpty());
      check("size() is 1", queue.size() == 1);
      check("getFront() returns A", "A".equals(queue.getFront()));
      check("getFront() does not remove (size still 1)", queue.size() == 1);
      check("dequeue() returns A", "A".equals(queue.dequeue()));
      check("isEmpty() is true after dequeue()", queue.isEmpty());

      System.out.println("\n--- Testing FIFO order ---");
      String[] items = {"A", "B", "C", "D", "E"};
      for (int index = 0; index < items.length; index++)
         queue.enqueue(items[index]);
      check("size() is 5", queue.size() == 5);
      check("getFront() returns A (first in)", "A".equals(queue.getFront()));
      boolean fifo = true;
      for (int index = 0; index < items.length; index++)
      {
         if (!items[index].equals(queue.dequeue()))
            fifo = false;
      } // end for
      check("dequeue() returns A, B, C, D, E (FIFO order)", fifo);
      check("empty after dequeuing all", queue.isEmpty() && queue.size() == 0);

      System.out.println("\n--- Testing enqueue after the queue empties (lastNode reset) ---");
      queue.enqueue("X");
      queue.dequeue();          // Empties the queue: lastNode must become null
      queue.enqueue("Y");       // Must become both front and back
      queue.enqueue("Z");
      check("after emptying, enqueue Y, Z: getFront() is Y", "Y".equals(queue.getFront()));
      check("size() is 2", queue.size() == 2);
      check("dequeue() returns Y then Z",
            "Y".equals(queue.dequeue()) && "Z".equals(queue.dequeue()));
      check("empty again", queue.isEmpty());

      System.out.println("\n--- Testing clear ---");
      queue.enqueue("P");
      queue.enqueue("Q");
      queue.enqueue("R");
      queue.clear();
      check("clear(): isEmpty() is true", queue.isEmpty());
      check("clear(): size() is 0", queue.size() == 0);
      check("clear(): dequeue() throws EmptyQueueException",
            throwsException(() -> queue.dequeue(), EmptyQueueException.class));
      queue.enqueue("Old");
      queue.clear();
      queue.enqueue("New");
      check("enqueue, clear, enqueue again: getFront() is the new entry",
            "New".equals(queue.getFront()));
      check("enqueue, clear, enqueue again: size() is 1", queue.size() == 1);
      queue.enqueue("Next");
      check("then enqueue another: order is New, Next",
            "New".equals(queue.dequeue()) && "Next".equals(queue.dequeue()));
      queue.clear();
      queue.clear();
      check("clear() on an empty queue is harmless", queue.isEmpty() && queue.size() == 0);

      System.out.println("\n--- Testing null entries ---");
      check("enqueue(null) throws IllegalArgumentException",
            throwsException(() -> queue.enqueue(null), IllegalArgumentException.class));
      check("queue unchanged after enqueue(null)", queue.isEmpty() && queue.size() == 0);

      System.out.println("\n--- Testing 10,000 entries ---");
      QueueInterface<Integer> numbers = new LinkedQueue<>();
      for (int count = 0; count < 10000; count++)
         numbers.enqueue(count);
      check("size() is 10000", numbers.size() == 10000);
      check("getFront() is 0", numbers.getFront() == 0);
      boolean inOrder = true;
      for (int count = 0; count < 10000; count++)
      {
         if (numbers.dequeue() != count)
            inOrder = false;
      } // end for
      check("all 10000 come out in order 0..9999", inOrder);
      check("empty afterwards", numbers.isEmpty() && numbers.size() == 0);

      System.out.println("\n--- Testing mixed enqueue/dequeue ---");
      int nextExpected = 0;
      boolean mixedOK = true;
      for (int value = 0; value < 1000; value++)
      {
         numbers.enqueue(value);
         if (value % 3 == 2) // After every third enqueue, dequeue twice
         {
            for (int times = 0; times < 2; times++)
            {
               if (numbers.dequeue() != nextExpected)
                  mixedOK = false;
               nextExpected++;
            } // end for
         } // end if
      } // end for
      check("1000 enqueues with 666 dequeues mixed in: each dequeue is the oldest", mixedOK);
      check("size() is 334", numbers.size() == 334);
      check("getFront() is 666", numbers.getFront() == 666);
      while (!numbers.isEmpty())
      {
         if (numbers.dequeue() != nextExpected)
            mixedOK = false;
         nextExpected++;
      } // end while
      check("remaining 334 drain in order through 999", mixedOK && nextExpected == 1000);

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
} // end LinkedQueueDemo
