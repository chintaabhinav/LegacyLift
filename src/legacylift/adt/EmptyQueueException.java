package legacylift.adt;

/** A class of runtime exceptions thrown when an operation that needs an
    entry is attempted on an empty queue (dequeue or getFront).
    Adapted from Carrano &amp; Henry, Chapter 7 (EmptyQueueException). */
public class EmptyQueueException extends RuntimeException
{
   private static final long serialVersionUID = 1L;

   /** Creates an exception with no detail message.
       Precondition: None.
       Postcondition: the exception is ready to be thrown.
       Time complexity: O(1). */
   public EmptyQueueException()
   {
      this(null);
   } // end default constructor

   /** Creates an exception with a detail message.
       Precondition: None.
       Postcondition: the exception is ready to be thrown.
       Time complexity: O(1).
       @param message  A description of the problem (may be null). */
   public EmptyQueueException(String message)
   {
      super(message);
   } // end constructor
} // end EmptyQueueException
