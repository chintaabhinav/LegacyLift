package legacylift.gui;

import legacylift.adt.ListInterface;
import legacylift.analyze.AnalysisResult;
import legacylift.analyze.Issue;
import legacylift.analyze.Severity;
import legacylift.plan.MigrationPlan;

/** The numbers shown on the Project tab's stat cards after an analysis:
    files, classes and dependencies, issues by severity, cycles, ranked
    tasks, and analysis time. Immutable; no Swing, so it can be tested.
    Original (LegacyLift). */
public final class ProjectStats
{
   private final int files;
   private final int classes;
   private final int dependencies;
   private final int issues;
   private final int high;
   private final int medium;
   private final int low;
   private final int cycles;
   private final int tasks;
   private final int scanErrors;
   private final long elapsedMillis;

   /** Computes the stats.
       Precondition: result and plan are not null; fileCount and
       elapsedMillis are not negative.
       Postcondition: all counts are set.
       Time complexity: O(n) for n issues.
       @param fileCount      Number of .java files found.
       @param result         The analysis result.
       @param plan           The migration plan.
       @param elapsedMillis  How long the analysis took.
       @throws IllegalArgumentException  if an argument is null or negative. */
   public ProjectStats(int fileCount, AnalysisResult result, MigrationPlan plan,
                       long elapsedMillis)
   {
      if ((result == null) || (plan == null) || (fileCount < 0) || (elapsedMillis < 0))
         throw new IllegalArgumentException("Invalid stats arguments.");
      files = fileCount;
      classes = result.getGraph().getNumberOfVertices();
      dependencies = result.getGraph().getNumberOfEdges();
      ListInterface<Issue> all = result.getIssues();
      issues = all.getLength();
      int highCount = 0;
      int mediumCount = 0;
      for (int position = 1; position <= all.getLength(); position++)
      {
         Severity severity = all.getEntry(position).getSeverity();
         if (severity == Severity.HIGH)
            highCount++;
         else if (severity == Severity.MEDIUM)
            mediumCount++;
      } // end for
      high = highCount;
      medium = mediumCount;
      low = issues - highCount - mediumCount;
      cycles = plan.getCyclesToBreak().getLength();
      tasks = plan.getRankedTasks().getLength();
      scanErrors = result.getScanErrors().getLength();
      this.elapsedMillis = elapsedMillis;
   } // end constructor

   /** Gets the number of .java files.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The file count. */
   public int getFiles()
   {
      return files;
   } // end getFiles

   /** Gets the number of classes (graph vertices).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The class count. */
   public int getClasses()
   {
      return classes;
   } // end getClasses

   /** Gets the number of dependencies (graph edges).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The dependency count. */
   public int getDependencies()
   {
      return dependencies;
   } // end getDependencies

   /** Gets the total number of issues.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The issue count. */
   public int getIssues()
   {
      return issues;
   } // end getIssues

   /** Gets the number of issues of one severity.
       Precondition: severity is not null. Postcondition: unchanged.
       Time complexity: O(1).
       @param severity  The severity.
       @return  How many issues have it. */
   public int getIssues(Severity severity)
   {
      if (severity == Severity.HIGH)
         return high;
      if (severity == Severity.MEDIUM)
         return medium;
      return low;
   } // end getIssues

   /** Gets the number of cycles to break.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The cycle count. */
   public int getCycles()
   {
      return cycles;
   } // end getCycles

   /** Gets the number of ranked tasks.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The task count. */
   public int getTasks()
   {
      return tasks;
   } // end getTasks

   /** Gets the number of scan errors.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The scan error count. */
   public int getScanErrors()
   {
      return scanErrors;
   } // end getScanErrors

   /** Gets how long the analysis took.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The time in milliseconds. */
   public long getElapsedMillis()
   {
      return elapsedMillis;
   } // end getElapsedMillis
} // end ProjectStats
