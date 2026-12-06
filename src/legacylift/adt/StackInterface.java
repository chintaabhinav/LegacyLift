package legacylift.adt;

/** An interface for the ADT stack.
    Adapted from Carrano & Henry, Listing 5-1. */
public interface StackInterface<T>
{
   /** Adds a new entry to the top of this stack.
       @param newEntry  An object to be added to the stack. */
   public void push(T newEntry);

   /** Removes and returns this stack's top entry.
       @return  The object at the top of the stack.
       @throws  EmptyStackException if the stack is empty before the operation. */
   public T pop();

   /** Retrieves this stack's top entry.
       @return  The object at the top of the stack.
       @throws  EmptyStackException if the stack is empty. */
   public T peek();

   /** Detects whether this stack is empty.
       @return  True if the stack is empty. */
   public boolean isEmpty();

   /** Removes all entries from this stack. */
   public void clear();

   /** Gets the number of entries in this stack.
       @return  The number of entries. */
   public int size(); // LegacyLift addition (used for nesting depth)
} // end StackInterface
