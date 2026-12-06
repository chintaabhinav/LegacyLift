package legacylift.adt;

/** An interface for the ADT queue: entries leave in the same order they
    arrived (first in, first out). Null entries are not allowed.
    Adapted from Carrano &amp; Henry, Listing 7-1, with size() added.
    Used in LegacyLift for breadth-first impact analysis over the
    dependency graph. */
public interface QueueInterface<T>
{
   /** Adds a new entry to the back of this queue.
       Precondition: newEntry is not null.
       Postcondition: newEntry is at the back of the queue and the size
       has increased by 1.
       @param newEntry  An object to be added.
       @throws IllegalArgumentException  if newEntry is null. */
   public void enqueue(T newEntry);

   /** Removes and returns the entry at the front of this queue.
       Precondition: the queue is not empty.
       Postcondition: the former front entry is removed and the size has
       decreased by 1.
       @return  The object at the front of the queue.
       @throws EmptyQueueException  if the queue is empty before the
               operation. */
   public T dequeue();

   /** Retrieves the entry at the front of this queue without removing it.
       Precondition: the queue is not empty.
       Postcondition: the queue is unchanged.
       @return  The object at the front of the queue.
       @throws EmptyQueueException  if the queue is empty. */
   public T getFront();

   /** Detects whether this queue is empty.
       Precondition: None.
       Postcondition: the queue is unchanged.
       @return  True if the queue is empty, or false otherwise. */
   public boolean isEmpty();

   /** Removes all entries from this queue.
       Precondition: None.
       Postcondition: isEmpty() is true and size() is 0. */
   public void clear();

   /** Gets the number of entries in this queue.
       Precondition: None.
       Postcondition: the queue is unchanged.
       @return  The number of entries. */
   public int size();
} // end QueueInterface
