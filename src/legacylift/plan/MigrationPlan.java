package legacylift.plan;

import legacylift.adt.ListInterface;
import legacylift.analyze.Issue;

/** A complete migration plan:
    step 0, the cycles to break (with a suggested edge for each and the
    CYCLE issues); then the classes in safe order, each with its issues;
    and the concrete fixes grouped into ranked tasks (one per class and
    rule), riskiest first.
    The lists belong to the plan; read them, do not change them.
    Original (LegacyLift). */
public class MigrationPlan
{
   private final ListInterface<ListInterface<String>> cycles;
   private final ListInterface<String> edgesToBreak;
   private final ListInterface<Issue> cycleIssues;
   private final ListInterface<MigrationStep> steps;
   private final ListInterface<RankedTask> rankedTasks;

   // Created only by MigrationPlanner.
   MigrationPlan(ListInterface<ListInterface<String>> cycles, ListInterface<String> edgesToBreak,
                 ListInterface<Issue> cycleIssues, ListInterface<MigrationStep> steps,
                 ListInterface<RankedTask> rankedTasks)
   {
      this.cycles = cycles;
      this.edgesToBreak = edgesToBreak;
      this.cycleIssues = cycleIssues;
      this.steps = steps;
      this.rankedTasks = rankedTasks;
   } // end constructor

   /** Gets the cycles to break in step 0. In each, every class depends on
       the next and the last depends on the first.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The cycles; empty if the project has none. */
   public ListInterface<ListInterface<String>> getCyclesToBreak()
   {
      return cycles;
   } // end getCyclesToBreak

   /** Gets a suggested dependency to break for each cycle, as
       "from -&gt; to", in the same order as getCyclesToBreak().
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The edges to break. */
   public ListInterface<String> getEdgesToBreak()
   {
      return edgesToBreak;
   } // end getEdgesToBreak

   /** Gets the CYCLE issues (one per class in each cycle).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The CYCLE issues. */
   public ListInterface<Issue> getCycleIssues()
   {
      return cycleIssues;
   } // end getCycleIssues

   /** Gets the safe migration order: every class comes after every class
       it depends on (ignoring the edges to break).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The steps, numbered from 1. */
   public ListInterface<MigrationStep> getSteps()
   {
      return steps;
   } // end getSteps

   /** Gets the ranked tasks: one per (class, rule) among concrete fixes,
       highest risk first; equal risks by occurrence count (highest first),
       then by file. HIGH_IMPACT and CYCLE issues are not in any task (they
       are in the steps and step 0).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The ranked tasks. */
   public ListInterface<RankedTask> getRankedTasks()
   {
      return rankedTasks;
   } // end getRankedTasks
} // end MigrationPlan
