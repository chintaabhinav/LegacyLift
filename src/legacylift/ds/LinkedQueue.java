package legacylift.ds;

import legacylift.adt.EmptyQueueException;
import legacylift.adt.QueueInterface;

/** A class of queues whose entries are stored in a chain of nodes.
    firstNode is the front (where entries leave) and lastNode is the back
    (where entries arrive), so enqueue and dequeue are both O(1).
    Null entries are not allowed.
    Adapted from Carrano &amp; Henry, Chapter 8 (linked implementation of a
    queue), with size() and null checks added. */
public final class LinkedQueue<T> implements QueueInterface<T>
{
   private Node firstNode; // References the node at the front of the queue
   private Node lastNode;  // References the node at the back of the queue
   private int numberOfEntries;

   /** Creates an empty queue.
       Precondition: None.
       Postcondition: the queue is empty.
       Time complexity: O(1). */
   public LinkedQueue()
   {
      firstNode = null;
      lastNode = null;
      numberOfEntries = 0;
   } // end default constructor

   /** Adds a new entry to the back of this queue.
       Precondition: newEntry is not null.
       Postcondition: newEntry is at the back and the size has increased by 1.
       Time complexity: O(1) - lastNode gives direct access to the back.
       @param newEntry  An object to be added.
       @throws IllegalArgumentException  if newEntry is null. */
   public void enqueue(T newEntry)
   {
      if (newEntry == null)
         throw new IllegalArgumentException("Null entries are not allowed in a queue.");

      Node newNode = new Node(newEntry, null);
      if (isEmpty())
         firstNode = newNode;           // First entry is also the front
      else
         lastNode.setNextNode(newNode); // Link after the current back
      lastNode = newNode;
      numberOfEntries++;
   } // end enqueue

   /** Removes and returns the entry at the front of this queue.
       Precondition: the queue is not empty.
       Postcondition: the former front entry is removed and the size has
       decreased by 1.
       Time complexity: O(1).
       @return  The object at the front of the queue.
       @throws EmptyQueueException  if the queue is empty. */
   public T dequeue()
   {
      T front = getFront(); // Throws EmptyQueueException if empty
      firstNode = firstNode.getNextNode();
      if (firstNode == null)
         lastNode = null; // Queue is now empty: no back node either
      numberOfEntries--;
      return front;
   } // end dequeue

   /** Retrieves the entry at the front of this queue.
       Precondition: the queue is not empty.
       Postcondition: the queue is unchanged.
       Time complexity: O(1).
       @return  The object at the front of the queue.
       @throws EmptyQueueException  if the queue is empty. */
   public T getFront()
   {
      if (isEmpty())
         throw new EmptyQueueException("Queue is empty.");
      return firstNode.getData();
   } // end getFront

   /** Detects whether this queue is empty.
       Precondition: None.
       Postcondition: the queue is unchanged.
       Time complexity: O(1).
       @return  True if the queue is empty, or false otherwise. */
   public boolean isEmpty()
   {
      return firstNode == null;
   } // end isEmpty

   /** Removes all entries from this queue.
       Precondition: None.
       Postcondition: firstNode, lastNode, and numberOfEntries are reset;
       isEmpty() is true and size() is 0.
       Time complexity: O(1) - the chain is left for garbage collection.
       */
   public void clear()
   {
      firstNode = null;
      lastNode = null;
      numberOfEntries = 0;
   } // end clear

   /** Gets the number of entries in this queue.
       Precondition: None.
       Postcondition: the queue is unchanged.
       Time complexity: O(1).
       @return  The number of entries. */
   public int size()
   {
      return numberOfEntries;
   } // end size

   private class Node
   {
      private final T data; // Entry in queue
      private Node next;    // Link to next node

      private Node(T dataPortion, Node nextNode)
      {
         data = dataPortion;
         next = nextNode;
      } // end constructor

      private T getData()
      {
         return data;
      } // end getData

      private Node getNextNode()
      {
         return next;
      } // end getNextNode

      private void setNextNode(Node nextNode)
      {
         next = nextNode;
      } // end setNextNode
   } // end Node
} // end LinkedQueue
