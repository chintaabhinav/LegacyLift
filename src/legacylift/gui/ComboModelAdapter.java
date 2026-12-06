package legacylift.gui;

import javax.swing.ComboBoxModel;

/** A JComboBox model that reads our ListInterface (through ListModelAdapter)
    and remembers the selected item, so dropdowns do not need Swing's
    DefaultComboBoxModel (which stores entries in a Vector).
    Original (LegacyLift). */
public class ComboModelAdapter<T> extends ListModelAdapter<T> implements ComboBoxModel<T>
{
   private static final long serialVersionUID = 1L;
   private transient Object selectedItem; // Never serialized

   /** Sets the selected item and tells the combo box.
       Precondition: None.
       Postcondition: getSelectedItem() returns item.
       Time complexity: O(1).
       @param item  The item to select (may be null for none). */
   @Override
   public void setSelectedItem(Object item)
   {
      selectedItem = item;
      fireContentsChanged(this, -1, -1);
   } // end setSelectedItem

   /** Gets the selected item.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The selected item, or null if none. */
   @Override
   public Object getSelectedItem()
   {
      return selectedItem;
   } // end getSelectedItem
} // end ComboModelAdapter
