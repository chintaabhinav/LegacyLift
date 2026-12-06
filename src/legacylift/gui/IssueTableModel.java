package legacylift.gui;

import java.io.File;
import java.util.Comparator;
import javax.swing.table.AbstractTableModel;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.ListInterface;
import legacylift.analyze.Issue;
import legacylift.analyze.Severity;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;
import legacylift.ds.MergeSort;

/** Table model for the Issues tab. Reads our ListInterface&lt;Issue&gt; directly
    (no java.util list) and shows only the issues that pass the current
    filters: severity, rule, file, and a case-insensitive search of the file
    name, rule, and message. Rows are in file, line, and column order (a copy of
    the issues sorted with our stable MergeSort).
    Original (LegacyLift). */
public class IssueTableModel extends AbstractTableModel
{
   private static final long serialVersionUID = 1L;
   private static final String[] COLUMNS = {"File", "Line", "Rule", "Severity", "Fix mode",
                                            "Message"};
   private static final Comparator<Issue> BY_LOCATION = (first, second) ->
   {
      int byFile = first.getFile().compareTo(second.getFile());
      if (byFile != 0)
         return byFile;
      if (first.getLine() != second.getLine())
         return Integer.compare(first.getLine(), second.getLine());
      return Integer.compare(first.getColumn(), second.getColumn());
   };

   private transient ListInterface<Issue> allIssues;   // Never serialized
   private transient ListInterface<Issue> shownIssues; // Never serialized
   private Severity severityFilter; // null = any severity
   private String ruleFilter;       // null = any rule
   private String searchText;       // "" = no search
   private String fileFilter;       // Normalized path (FileIssueIndex.key); null = any file

   /** Creates an empty model.
       Precondition: None. Postcondition: no rows. Time complexity: O(1). */
   public IssueTableModel()
   {
      allIssues = new AList<>();
      shownIssues = new AList<>();
      severityFilter = null;
      ruleFilter = null;
      searchText = "";
   } // end default constructor

   /** Replaces the issues and reapplies the current filters.
       Precondition: issues is not null.
       Postcondition: the table shows the issues that pass the filters, in
       file, line, and column order; issues itself is unchanged.
       Time complexity: O(n log n) for n issues.
       @param issues  The issues to show.
       @throws IllegalArgumentException  if issues is null. */
   public void setIssues(ListInterface<Issue> issues)
   {
      if (issues == null)
         throw new IllegalArgumentException("Issues must not be null.");
      Issue[] array = new Issue[issues.getLength()];
      for (int index = 0; index < array.length; index++)
         array[index] = issues.getEntry(index + 1);
      MergeSort.sort(array, array.length, BY_LOCATION);
      ListInterface<Issue> sorted = new AList<>();
      for (int index = 0; index < array.length; index++)
         sorted.add(array[index]);
      allIssues = sorted;
      applyFilters();
   } // end setIssues

   /** Sets all three filters at once and refreshes the table.
       Precondition: None.
       Postcondition: only matching issues are shown.
       Time complexity: O(n x m) for n issues and message length m.
       @param severity  Severity to show, or null for any.
       @param ruleId    Rule to show, or null for any.
       @param search    Text to search for (case-insensitive), or null/"" for none. */
   public void setFilters(Severity severity, String ruleId, String search)
   {
      severityFilter = severity;
      ruleFilter = ruleId;
      searchText = (search == null) ? "" : search.trim().toLowerCase();
      applyFilters();
   } // end setFilters

   /** Shows only the issues in one file (combined with the other filters),
       or removes the file filter. Relative and absolute spellings of the
       same path match.
       Precondition: None.
       Postcondition: only issues in that file are shown (or any file).
       Time complexity: O(n x p) for n issues and path length p.
       @param path  The file's path, or null for any file. */
   public void setFileFilter(String path)
   {
      fileFilter = (path == null) ? null : FileIssueIndex.key(path);
      applyFilters();
   } // end setFileFilter

   /** Sees whether a file filter is active.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  True if only one file's issues are shown. */
   public boolean hasFileFilter()
   {
      return fileFilter != null;
   } // end hasFileFilter

   /** Gets the issue shown in a row.
       Precondition: 0 &lt;= row &lt; getRowCount().
       Postcondition: unchanged. Time complexity: O(1).
       @param row  A 0-based table row.
       @return  The issue in that row.
       @throws IndexOutOfBoundsException  if row is out of range. */
   public Issue getIssueAt(int row)
   {
      return shownIssues.getEntry(row + 1);
   } // end getIssueAt

   /** Gets the number of issues before filtering.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The total issue count. */
   public int getTotalCount()
   {
      return allIssues.getLength();
   } // end getTotalCount

   /** Counts the shown (filtered) issues of one severity.
       Precondition: severity is not null.
       Postcondition: unchanged. Time complexity: O(n).
       @param severity  The severity to count.
       @return  How many shown issues have it. */
   public int countShown(Severity severity)
   {
      int count = 0;
      for (int position = 1; position <= shownIssues.getLength(); position++)
      {
         if (shownIssues.getEntry(position).getSeverity() == severity)
            count++;
      } // end for
      return count;
   } // end countShown

   /** Gets the distinct rule ids among all issues, sorted alphabetically
       with our MergeSort (for the rule filter).
       Precondition: None. Postcondition: unchanged.
       Time complexity: O(n + r log r) for r distinct rules.
       @return  A new list of rule ids. */
   public ListInterface<String> getRuleIds()
   {
      DictionaryInterface<String, Boolean> seen = new HashedDictionary<>();
      ListInterface<String> distinct = new AList<>();
      for (int position = 1; position <= allIssues.getLength(); position++)
      {
         String rule = allIssues.getEntry(position).getRuleId();
         if (!seen.contains(rule))
         {
            seen.add(rule, Boolean.TRUE);
            distinct.add(rule);
         } // end if
      } // end for
      String[] rules = new String[distinct.getLength()];
      for (int index = 0; index < rules.length; index++)
         rules[index] = distinct.getEntry(index + 1);
      MergeSort.sort(rules, rules.length, Comparator.naturalOrder());
      ListInterface<String> sorted = new AList<>();
      for (int index = 0; index < rules.length; index++)
         sorted.add(rules[index]);
      return sorted;
   } // end getRuleIds

   /** Gets the number of shown rows.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The row count. */
   @Override
   public int getRowCount()
   {
      return shownIssues.getLength();
   } // end getRowCount

   /** Gets the number of columns (6).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The column count. */
   @Override
   public int getColumnCount()
   {
      return COLUMNS.length;
   } // end getColumnCount

   /** Gets a column's title.
       Precondition: 0 &lt;= column &lt; 6. Postcondition: unchanged.
       Time complexity: O(1).
       @param column  A 0-based column index.
       @return  The title. */
   @Override
   public String getColumnName(int column)
   {
      return COLUMNS[column];
   } // end getColumnName

   /** Gets a column's value type (every column is text; Line is "line:column").
       Precondition: 0 &lt;= column &lt; 6. Postcondition: unchanged.
       Time complexity: O(1).
       @param column  A 0-based column index.
       @return  String.class. */
   @Override
   public Class<?> getColumnClass(int column)
   {
      return String.class;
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
      Issue issue = getIssueAt(row);
      switch (column)
      {
         case 0:  return new File(issue.getFile()).getName();
         case 1:  return issue.getLine() + ":" + issue.getColumn();
         case 2:  return issue.getRuleId();
         case 3:  return issue.getSeverity().toString();
         case 4:  return issue.getFixMode().toString();
         default: return issue.getMessage();
      } // end switch
   } // end getValueAt

   // Rebuilds the shown list from the filters and tells the table.
   private void applyFilters()
   {
      ListInterface<Issue> matches = new AList<>();
      for (int position = 1; position <= allIssues.getLength(); position++)
      {
         Issue issue = allIssues.getEntry(position);
         if (passes(issue))
            matches.add(issue);
      } // end for
      shownIssues = matches;
      fireTableDataChanged();
   } // end applyFilters

   private boolean passes(Issue issue)
   {
      if ((severityFilter != null) && (issue.getSeverity() != severityFilter))
         return false;
      if ((ruleFilter != null) && !issue.getRuleId().equals(ruleFilter))
         return false;
      if ((fileFilter != null) && !FileIssueIndex.key(issue.getFile()).equals(fileFilter))
         return false;
      if (searchText.isEmpty())
         return true;
      return new File(issue.getFile()).getName().toLowerCase().contains(searchText)
             || issue.getRuleId().toLowerCase().contains(searchText)
             || issue.getMessage().toLowerCase().contains(searchText);
   } // end passes
} // end IssueTableModel
