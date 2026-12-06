package legacylift.gui;

import javax.swing.table.AbstractTableModel;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.plan.RankedTask;
import legacylift.transform.TransformSession;

/** Table model for the Transform tab's task list: the SAFE and CHECK tasks
    of a TransformSession with their current status. Columns: Class, Rule,
    Count, Fix mode, Status. Call refresh() after any apply, undo, or redo.
    Original (LegacyLift). */
public class TransformTaskTableModel extends AbstractTableModel
{
   private static final long serialVersionUID = 1L;
   private static final String[] COLUMNS = {"Class", "Rule", "Count", "Fix mode", "Status"};

   private transient TransformSession session;       // Never serialized
   private transient ListInterface<RankedTask> tasks; // Never serialized

   /** Creates an empty model.
       Precondition: None. Postcondition: no rows. Time complexity: O(1). */
   public TransformTaskTableModel()
   {
      tasks = new AList<>();
   } // end default constructor

   /** Shows a session's tasks.
       Precondition: newSession is not null.
       Postcondition: one row per SAFE or CHECK task.
       Time complexity: O(1).
       @param newSession  The session.
       @throws IllegalArgumentException  if newSession is null. */
   public void setSession(TransformSession newSession)
   {
      if (newSession == null)
         throw new IllegalArgumentException("Session must not be null.");
      session = newSession;
      tasks = newSession.getFixableTasks();
      fireTableDataChanged();
   } // end setSession

   /** Repaints every row (statuses may have changed).
       Precondition: None. Postcondition: the table is refreshed.
       Time complexity: O(1). */
   public void refresh()
   {
      fireTableRowsUpdated(0, Math.max(0, tasks.getLength() - 1));
   } // end refresh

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

   /** Finds the row of the task with a given key ("class|rule").
       Precondition: key is not null. Postcondition: unchanged.
       Time complexity: O(n).
       @param key  The task key.
       @return  The 0-based row, or -1 if no task has that key. */
   public int rowOf(String key)
   {
      for (int position = 1; position <= tasks.getLength(); position++)
      {
         RankedTask task = tasks.getEntry(position);
         if ((task.getClassKey() + "|" + task.getRuleId()).equals(key))
            return position - 1;
      } // end for
      return -1;
   } // end rowOf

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

   /** Gets the value in one cell.
       Precondition: row and column are in range. Postcondition: unchanged.
       Time complexity: O(1) average.
       @param row     A 0-based row.
       @param column  A 0-based column.
       @return  The cell value. */
   @Override
   public Object getValueAt(int row, int column)
   {
      RankedTask task = getTaskAt(row);
      switch (column)
      {
         case 0:  return GraphLayout.simpleName(task.getClassKey());
         case 1:  return task.getRuleId();
         case 2:  return task.getOccurrences();
         case 3:  return task.getFixMode().toString();
         default: return session.getStatus(task).getLabel();
      } // end switch
   } // end getValueAt
} // end TransformTaskTableModel
