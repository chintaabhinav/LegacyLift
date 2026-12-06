package legacylift.ds;

import java.util.EmptyStackException;
import legacylift.adt.StackInterface;

/** A class of stacks whose entries are stored in a chain of nodes.
    Adapted from Carrano & Henry, Listing 6-1. */
public final class LinkedStack<T> implements StackInterface<T>
{
   private Node topNode; // References the first node in the chain
   private int numberOfEntries;

   public LinkedStack()
   {
      topNode = null;
      numberOfEntries = 0;
   } // end default constructor

   public void push(T newEntry)
   {
      Node newNode = new Node(newEntry, topNode);
      topNode = newNode;
      numberOfEntries++;
   } // end push

   public T peek()
   {
      if (isEmpty())
         throw new EmptyStackException();
      else
         return topNode.getData();
   } // end peek

   // Version from Lecture 18 slide 17: does not call peek()
   public T pop()
   {
      if (topNode != null)
      {
         T top = topNode.getData();
         topNode = topNode.getNextNode();
         numberOfEntries--;
         return top;
      }
      else
      {
         throw new EmptyStackException();
      }
   } // end pop

   public boolean isEmpty()
   {
      return topNode == null;
   } // end isEmpty

   public void clear()
   {
      topNode = null;
      numberOfEntries = 0; // keeps count consistent with pop()
   } // end clear

   public int size() // LegacyLift addition
   {
      return numberOfEntries;
   } // end size

   private class Node
   {
      private T data;    // Entry in stack
      private Node next; // Link to next node

      private Node(T dataPortion)
      {
         this(dataPortion, null);
      } // end constructor

      private Node(T dataPortion, Node nextNode)
      {
         data = dataPortion;
         next = nextNode;
      } // end constructor

      private T getData()
      {
         return data;
      } // end getData

      private void setData(T newData)
      {
         data = newData;
      } // end setData

      private Node getNextNode()
      {
         return next;
      } // end getNextNode

      private void setNextNode(Node nextNode)
      {
         next = nextNode;
      } // end setNextNode
   } // end Node
} // end LinkedStack
