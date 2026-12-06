package legacylift.gui;

import javax.swing.AbstractListModel;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;

/** A JList model that reads our ListInterface, so lists on screen do not
    need Swing's DefaultListModel (which stores entries in a Vector).
    Original (LegacyLift). */
public class ListModelAdapter<T> extends AbstractListModel<T>
{
   private static final long serialVersionUID = 1L;
   private transient ListInterface<T> entries; // Never serialized

   /** Creates an empty model.
       Precondition: None. Postcondition: size is 0. Time complexity: O(1). */
   public ListModelAdapter()
   {
      entries = new AList<>();
   } // end default constructor

   /** Replaces the entries and tells the JList.
       Precondition: newEntries is not null.
       Postcondition: the list shows newEntries.
       Time complexity: O(1).
       @param newEntries  The entries (the model keeps a reference).
       @throws IllegalArgumentException  if newEntries is null. */
   public void setEntries(ListInterface<T> newEntries)
   {
      if (newEntries == null)
         throw new IllegalArgumentException("Entries must not be null.");
      int oldSize = entries.getLength();
      entries = newEntries;
      if (oldSize > 0)
         fireIntervalRemoved(this, 0, oldSize - 1);
      if (entries.getLength() > 0)
         fireIntervalAdded(this, 0, entries.getLength() - 1);
   } // end setEntries

   /** Gets the number of entries.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The size. */
   @Override
   public int getSize()
   {
      return entries.getLength();
   } // end getSize

   /** Gets the entry at a 0-based index (JList's convention).
       Precondition: 0 &lt;= index &lt; getSize(). Postcondition: unchanged.
       Time complexity: O(1).
       @param index  A 0-based index.
       @return  The entry.
       @throws IndexOutOfBoundsException  if index is out of range. */
   @Override
   public T getElementAt(int index)
   {
      return entries.getEntry(index + 1);
   } // end getElementAt
} // end ListModelAdapter
