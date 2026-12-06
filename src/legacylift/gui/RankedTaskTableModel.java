package legacylift.gui;

import javax.swing.table.AbstractTableModel;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.plan.RankedTask;

/** Table model for the ranked tasks on the Migration Plan tab. Reads our
    ListInterface&lt;RankedTask&gt; directly. Columns: risk, class, rule,
    count, fix mode.
    Original (LegacyLift). */
public class RankedTaskTableModel extends AbstractTableModel
{
   private static final long serialVersionUID = 1L;
   private static final String[] COLUMNS = {"Risk", "Class", "Rule", "Count", "Fix mode"};

   private transient ListInterface<RankedTask> tasks; // Never serialized

   /** Creates an empty model.
       Precondition: None. Postcondition: no rows. Time complexity: O(1). */
   public RankedTaskTableModel()
   {
      tasks = new AList<>();
   } // end default constructor

   /** Replaces the tasks.
       Precondition: newTasks is not null.
       Postcondition: one row per task, in the given (ranked) order.
       Time complexity: O(1).
       @param newTasks  The ranked tasks (the model keeps a reference).
       @throws IllegalArgumentException  if newTasks is null. */
   public void setTasks(ListInterface<RankedTask> newTasks)
   {
      if (newTasks == null)
         throw new IllegalArgumentException("Tasks must not be null.");
      tasks = newTasks;
      fireTableDataChanged();
   } // end setTasks

   /** Gets the task in a row.
       Precondition: 0 &lt;= row &lt; getRowCount(). Postcondition: unchanged.
       Time complexity: O(1).
       @param row  A 0-based row.
       @return  The task.
       @throws IndexOutOfBoundsException  if row is out of range. */
   public RankedTask getTaskAt(int row)
   {
      return tasks.getEntry(row + 1);
   } // end getTaskAt

   /** Gets the number of rows.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The row count. */
   @Override
   public int getRowCount()
   {
      return tasks.getLength();
   } // end getRowCount

   /** Gets the number of columns (5).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The column count. */
   @Override
   public int getColumnCount()
   {
      return COLUMNS.length;
   } // end getColumnCount

   /** Gets a column's title.
       Precondition: 0 &lt;= column &lt; 5. Postcondition: unchanged.
       Time complexity: O(1).
       @param column  A 0-based column index.
       @return  The title. */
   @Override
   public String getColumnName(int column)
   {
      return COLUMNS[column];
   } // end getColumnName

   /** Gets a column's value type (Integer for Risk and Count).
       Precondition: 0 &lt;= column &lt; 5. Postcondition: unchanged.
       Time complexity: O(1).
       @param column  A 0-based column index.
       @return  The value class. */
   @Override
   public Class<?> getColumnClass(int column)
   {
      return ((column == 0) || (column == 3)) ? Integer.class : String.class;
   } // end getColumnClass

   /** Gets the value in one cell.
       Precondition: row and column are in range. Postcondition: unchanged.
       Time complexity: O(1).
       @param row     A 0-based row.
       @param column  A 0-based column.
       @return  The cell value. */
   @Override
   public Object getValueAt(int row, int column)
   {
      RankedTask task = getTaskAt(row);
      switch (column)
      {
         case 0:  return task.getRisk();
         case 1:  return GraphLayout.simpleName(task.getClassKey());
         case 2:  return task.getRuleId();
         case 3:  return task.getOccurrences();
         default: return task.getFixMode().toString();
      } // end switch
   } // end getValueAt
} // end RankedTaskTableModel
