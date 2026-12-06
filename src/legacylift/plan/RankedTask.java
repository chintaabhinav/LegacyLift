package legacylift.plan;

import legacylift.adt.ListInterface;
import legacylift.analyze.FixMode;
import legacylift.analyze.Issue;
import legacylift.analyze.Severity;
import legacylift.ds.AList;

/** One task in the ranked list: every issue of one rule in one class, such
    as "DateUtil: CALENDAR x9". All issues in a task share the rule, so they
    share severity, fix mode, and risk:
    risk = severity weight x (1 + in-degree of the class).
    Issues are kept in file order. Created and filled by MigrationPlanner.
    Original (LegacyLift). */
public final class RankedTask
{
   private final String classKey;
   private final String ruleId;
   private final Severity severity;
   private final FixMode fixMode;
   private final int inDegree;
   private final int risk;
   private final ListInterface<Issue> issues;
   private final ListInterface<Integer> lineNumbers; // Distinct, ascending

   // Created only by MigrationPlanner, from the task's first issue.
   RankedTask(String classKey, int inDegree, Issue firstIssue)
   {
      this.classKey = classKey;
      this.inDegree = inDegree;
      ruleId = firstIssue.getRuleId();
      severity = firstIssue.getSeverity();
      fixMode = firstIssue.getFixMode();
      risk = severity.getWeight() * (1 + inDegree);
      issues = new AList<>();
      lineNumbers = new AList<>();
      addIssue(firstIssue);
   } // end constructor

   // Adds another issue of the same class and rule (issues arrive in file order).
   void addIssue(Issue issue)
   {
      issues.add(issue);
      int line = issue.getLine();
      if (lineNumbers.isEmpty() || (lineNumbers.getEntry(lineNumbers.getLength()) != line))
         lineNumbers.add(line);
   } // end addIssue

   /** Gets the key of the class this task is in.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The class key, or "" if the issues are in no class. */
   public String getClassKey()
   {
      return classKey;
   } // end getClassKey

   /** Gets the rule shared by every issue in this task.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The rule id. */
   public String getRuleId()
   {
      return ruleId;
   } // end getRuleId

   /** Gets the file containing this task's issues.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The file path. */
   public String getFile()
   {
      return issues.getEntry(1).getFile();
   } // end getFile

   /** Gets the severity shared by every issue in this task.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The severity. */
   public Severity getSeverity()
   {
      return severity;
   } // end getSeverity

   /** Gets the fix mode shared by every issue in this task.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The fix mode. */
   public FixMode getFixMode()
   {
      return fixMode;
   } // end getFixMode

   /** Gets the in-degree of the task's class.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The number of classes that depend on it. */
   public int getInDegree()
   {
      return inDegree;
   } // end getInDegree

   /** Gets the risk score shared by every issue in this task.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  Severity weight x (1 + in-degree). */
   public int getRisk()
   {
      return risk;
   } // end getRisk

   /** Gets how many issues (occurrences) this task contains.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The occurrence count. */
   public int getOccurrences()
   {
      return issues.getLength();
   } // end getOccurrences

   /** Gets the task's issues in file order. The list belongs to the task;
       read it, do not change it.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The issues. */
   public ListInterface<Issue> getIssues()
   {
      return issues;
   } // end getIssues

   /** Gets the distinct line numbers of the task's issues, ascending. A line
       with two occurrences (such as "Vector v = new Vector();") appears once.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The line numbers. */
   public ListInterface<Integer> getLineNumbers()
   {
      return lineNumbers;
   } // end getLineNumbers
} // end RankedTask
