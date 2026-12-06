package legacylift.test;

import java.io.File;
import java.io.IOException;
import java.util.NoSuchElementException;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;
import legacylift.analyze.AnalysisResult;
import legacylift.analyze.CycleFinder;
import legacylift.analyze.Issue;
import legacylift.analyze.ProjectAnalyzer;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;
import legacylift.plan.ImpactAnalyzer;
import legacylift.plan.MigrationPlan;
import legacylift.plan.MigrationPlanner;
import legacylift.plan.MigrationStep;
import legacylift.plan.RankedTask;

/** A demo driver for the planner (ImpactAnalyzer, MigrationPlanner), in the
    style of LinkedBagDemo1. Runs on the legacy-bank sample (found by SampleLocator), checks the impact
    levels, step 0, the safe order, and the ranking, and prints the full
    plan and the top 10 tasks.
    Run from the LegacyLift project folder.
    Original (LegacyLift). */
public class PlannerDemo
{
   private static final String PKG = "com.legacybank.";

   public static void main(String[] args) throws IOException
   {
      File sample = SampleLocator.find();
      AnalysisResult result = ProjectAnalyzer.analyze(sample, new File("rules/rules.csv"));
      testImpact(result.getGraph());
      MigrationPlan plan = MigrationPlanner.plan(result);
      printPlan(plan, sample);
      printTopTasks(plan, 10);
      testPlan(result, plan);
      System.out.println("\nDone.");
   } // end main

   // ---------------------------------------------------------------

   private static void testImpact(GraphInterface<String> graph)
   {
      System.out.println("--- Impact analysis (breadth-first over dependents) ---");
      ImpactAnalyzer impact = new ImpactAnalyzer(graph);
      ListInterface<ListInterface<String>> levels = impact.impactOf(PKG + "DBUtil");
      printLevels("DBUtil", levels);

      String[] expected = {"Account", "Bank", "Customer", "Main", "OldReport",
                           "ReportGenerator", "TransactionLog"};
      ListInterface<String> level1 = levels.getEntry(1);
      boolean sameSet = level1.getLength() == expected.length;
      for (int index = 0; index < expected.length; index++)
         sameSet = sameSet && level1.contains(PKG + expected[index]);
      check("DBUtil level 1 is exactly its 7 dependents", sameSet);
      check("no class appears twice across levels", noDuplicates(levels));
      check("DBUtil level 2 is [SavingsAccount] (uses Account), and there is no level 3",
            levels.getLength() == 2 && levels.getEntry(2).getLength() == 1
            && levels.getEntry(2).getEntry(1).equals(PKG + "SavingsAccount"));
      check("DateUtil and Transaction are not affected by DBUtil",
            !contains(levels, PKG + "DateUtil") && !contains(levels, PKG + "Transaction"));
      check("DBUtil is not listed in its own impact", !contains(levels, PKG + "DBUtil"));

      ListInterface<ListInterface<String>> accountLevels = impact.impactOf(PKG + "Account");
      printLevels("Account", accountLevels);
      check("Account (in a cycle): not listed in its own impact, no duplicates",
            !contains(accountLevels, PKG + "Account") && noDuplicates(accountLevels));
      check("OldReport (nothing uses it): no levels",
            impact.impactOf(PKG + "OldReport").isEmpty());
      check("unknown class throws NoSuchElementException",
            throwsException(() -> impact.impactOf("no.Such"), NoSuchElementException.class));
      check("null throws IllegalArgumentException",
            throwsException(() -> impact.impactOf(null), IllegalArgumentException.class));
   } // end testImpact

   private static void testPlan(AnalysisResult result, MigrationPlan plan)
   {
      System.out.println("\n--- Plan checks ---");
      GraphInterface<String> graph = result.getGraph();

      ListInterface<ListInterface<String>> cycles = plan.getCyclesToBreak();
      check("step 0 has 1 cycle with exactly Account, TransactionLog, Customer",
            cycles.getLength() == 1 && cycles.getEntry(1).getLength() == 3
            && cycles.getEntry(1).contains(PKG + "Account")
            && cycles.getEntry(1).contains(PKG + "TransactionLog")
            && cycles.getEntry(1).contains(PKG + "Customer"));
      check("step 0 lists the 3 CYCLE issues", plan.getCycleIssues().getLength() == 3);

      ListInterface<MigrationStep> steps = plan.getSteps();
      check("11 steps, one per class", steps.getLength() == 11);
      DictionaryInterface<String, Integer> position = new HashedDictionary<>();
      for (int s = 1; s <= steps.getLength(); s++)
         position.add(steps.getEntry(s).getClassKey(), s);
      check("every class appears exactly once", position.getSize() == 11);

      CycleFinder finder = new CycleFinder(graph, result.getClassKeys());
      String violations = "";
      int edgesChecked = 0;
      ListInterface<String> keys = result.getClassKeys();
      for (int k = 1; k <= keys.getLength(); k++)
      {
         String from = keys.getEntry(k);
         ListInterface<String> uses = graph.getNeighbors(from);
         for (int n = 1; n <= uses.getLength(); n++)
         {
            String to = uses.getEntry(n);
            if (finder.isBrokenEdge(from, to))
               continue;
            edgesChecked++;
            if (position.getValue(to) >= position.getValue(from))
               violations = violations + " " + simple(from) + "->" + simple(to);
         } // end for
      } // end for
      check("safe order: every class after every class it uses (" + edgesChecked
            + " edges; the 1 broken edge " + plan.getEdgesToBreak().getEntry(1)
            .replace(PKG, "") + " is excluded)" + violations,
            violations.isEmpty() && edgesChecked == 32);

      boolean dbUtilFirst = true;
      ListInterface<String> dependents = graph.getDependents(PKG + "DBUtil");
      for (int d = 1; d <= dependents.getLength(); d++)
         dbUtilFirst = dbUtilFirst
                       && position.getValue(PKG + "DBUtil") < position.getValue(dependents.getEntry(d));
      check("DBUtil (step " + position.getValue(PKG + "DBUtil") + ") comes before all 7 of its"
            + " dependents", dbUtilFirst && dependents.getLength() == 7);

      int issuesInPlan = plan.getCycleIssues().getLength();
      for (int s = 1; s <= steps.getLength(); s++)
         issuesInPlan = issuesInPlan + steps.getEntry(s).getIssues().getLength();
      check("every issue is in step 0 or a class step (" + issuesInPlan + " of "
            + result.getIssues().getLength() + ")",
            issuesInPlan == result.getIssues().getLength());

      ListInterface<RankedTask> tasks = plan.getRankedTasks();
      int excluded = countRule(result.getIssues(), "HIGH_IMPACT")
                     + countRule(result.getIssues(), "CYCLE");
      int rankedIssues = result.getIssues().getLength() - excluded;

      // Expected tasks: distinct (class, rule) pairs among ranked issues,
      // taken from the plan steps (which hold every non-CYCLE issue by class)
      DictionaryInterface<String, Boolean> pairs = new HashedDictionary<>();
      DictionaryInterface<Issue, String> pairOfIssue = new HashedDictionary<>();
      for (int s = 1; s <= steps.getLength(); s++)
      {
         MigrationStep step = steps.getEntry(s);
         ListInterface<Issue> stepIssues = step.getIssues();
         for (int i = 1; i <= stepIssues.getLength(); i++)
         {
            Issue issue = stepIssues.getEntry(i);
            if (issue.getRuleId().equals("HIGH_IMPACT"))
               continue;
            String pair = step.getClassKey() + "|" + issue.getRuleId();
            pairOfIssue.add(issue, pair);
            if (!pairs.contains(pair))
               pairs.add(pair, Boolean.TRUE);
         } // end for
      } // end for
      check("number of tasks (" + tasks.getLength() + ") = distinct (class, rule) pairs among "
            + rankedIssues + " ranked issues (" + pairs.getSize() + ")",
            tasks.getLength() == pairs.getSize() && pairOfIssue.getSize() == rankedIssues);

      DictionaryInterface<Issue, Boolean> seen = new HashedDictionary<>();
      boolean exactlyOnce = true;
      boolean groupsConsistent = true;
      int issuesInTasks = 0;
      for (int t = 1; t <= tasks.getLength(); t++)
      {
         RankedTask task = tasks.getEntry(t);
         ListInterface<Issue> taskIssues = task.getIssues();
         groupsConsistent = groupsConsistent && (task.getOccurrences() == taskIssues.getLength());
         for (int i = 1; i <= taskIssues.getLength(); i++)
         {
            Issue issue = taskIssues.getEntry(i);
            issuesInTasks++;
            if (seen.contains(issue))
               exactlyOnce = false;
            else
               seen.add(issue, Boolean.TRUE);
            String expectedPair = pairOfIssue.getValue(issue); // null if not a ranked issue
            if ((expectedPair == null)
                || !expectedPair.equals(task.getClassKey() + "|" + task.getRuleId()))
               exactlyOnce = false;
            groupsConsistent = groupsConsistent
                               && issue.getRuleId().equals(task.getRuleId())
                               && issue.getFile().equals(task.getFile())
                               && task.getLineNumbers().contains(issue.getLine());
         } // end for
      } // end for
      check("every ranked issue is in exactly one task, the one for its (class, rule) ("
            + issuesInTasks + " of " + rankedIssues + ")",
            exactlyOnce && issuesInTasks == rankedIssues);
      check("each task's issues share its rule and file; count and line numbers match",
            groupsConsistent);
      check("no task is for HIGH_IMPACT or CYCLE", countTasks(tasks, "HIGH_IMPACT") == 0
            && countTasks(tasks, "CYCLE") == 0);
      check("HIGH_IMPACT issues still appear in the plan steps, CYCLE issues in step 0",
            countInSteps(steps, "HIGH_IMPACT") == countRule(result.getIssues(), "HIGH_IMPACT")
            && plan.getCycleIssues().getLength() == countRule(result.getIssues(), "CYCLE"));

      RankedTask top = tasks.getEntry(1);
      check("top task is a concrete fix in a high-impact class (in-degree "
            + top.getInDegree() + " >= 5): " + describe(top),
            !top.getRuleId().equals("HIGH_IMPACT") && !top.getRuleId().equals("CYCLE")
            && top.getInDegree() >= 5);
      check("order: risk high to low; ties by occurrence count high to low, then by file",
            rankedCorrectly(tasks));
      check("risk = severity weight x (1 + in-degree) for every task", risksCorrect(tasks));
   } // end testPlan

   // ---------------------------------------------------------------

   private static void printPlan(MigrationPlan plan, File sample)
   {
      System.out.println("\n================ MIGRATION PLAN: " + sample.getPath() + " ================");
      System.out.println("Step 0: Break circular dependencies");
      ListInterface<ListInterface<String>> cycles = plan.getCyclesToBreak();
      for (int c = 1; c <= cycles.getLength(); c++)
      {
         ListInterface<String> cycle = cycles.getEntry(c);
         String path = "";
         for (int p = 1; p <= cycle.getLength(); p++)
            path = path + simple(cycle.getEntry(p)) + " -> ";
         System.out.println("   Cycle " + c + ": " + path + simple(cycle.getEntry(1)));
         System.out.println("   Suggested break: " + plan.getEdgesToBreak().getEntry(c)
                            .replace(PKG, ""));
      } // end for
      System.out.println("   CYCLE issues: " + locations(plan.getCycleIssues()));

      ListInterface<MigrationStep> steps = plan.getSteps();
      for (int s = 1; s <= steps.getLength(); s++)
      {
         MigrationStep step = steps.getEntry(s);
         ListInterface<Issue> issues = step.getIssues();
         System.out.printf("Step %d: %-16s used by %d  | %d issue%s%s%n", step.getNumber(),
                           simple(step.getClassKey()), step.getInDegree(), issues.getLength(),
                           (issues.getLength() == 1) ? "" : "s",
                           issues.isEmpty() ? "" : "  (" + ruleCounts(issues) + ")");
         for (int i = 1; i <= issues.getLength(); i++)
         {
            Issue issue = issues.getEntry(i);
            System.out.printf("      line %-3d %-14s %s%n", issue.getLine(), issue.getRuleId(),
                              issue.getMessage());
         } // end for
      } // end for
   } // end printPlan

   private static void printTopTasks(MigrationPlan plan, int howMany)
   {
      ListInterface<RankedTask> tasks = plan.getRankedTasks();
      System.out.println("\n================ TOP " + howMany + " RANKED TASKS (of "
                         + tasks.getLength() + ") ================");
      System.out.println("  #  Risk = Sev x (1+in)  Class            Rule           Count  "
                         + "Severity Fix     Lines");
      for (int t = 1; t <= Math.min(howMany, tasks.getLength()); t++)
      {
         RankedTask task = tasks.getEntry(t);
         System.out.printf("%3d  %4d = %d x (1+%d)      %-16s %-14s %5d  %-8s %-7s %s%n", t,
                           task.getRisk(), task.getSeverity().getWeight(), task.getInDegree(),
                           simple(task.getClassKey()), task.getRuleId(), task.getOccurrences(),
                           task.getSeverity(), task.getFixMode(), lineList(task));
      } // end for
   } // end printTopTasks

   private static void printLevels(String name, ListInterface<ListInterface<String>> levels)
   {
      System.out.println("   impactOf(" + name + "):");
      for (int l = 1; l <= levels.getLength(); l++)
      {
         ListInterface<String> level = levels.getEntry(l);
         String names = "";
         for (int i = 1; i <= level.getLength(); i++)
            names = names + (i > 1 ? ", " : "") + simple(level.getEntry(i));
         System.out.println("      level " + l + ": " + names);
      } // end for
   } // end printLevels

   // Such as "DATE x8, CALENDAR x9, HIGH_IMPACT x1", in first-seen order.
   private static String ruleCounts(ListInterface<Issue> issues)
   {
      DictionaryInterface<String, Integer> counts = new HashedDictionary<>();
      ListInterface<String> order = new AList<>();
      for (int i = 1; i <= issues.getLength(); i++)
      {
         String rule = issues.getEntry(i).getRuleId();
         Integer count = counts.getValue(rule);
         if (count == null)
         {
            order.add(rule);
            counts.add(rule, 1);
         }
         else
         {
            counts.add(rule, count + 1);
         } // end if
      } // end for
      String result = "";
      for (int r = 1; r <= order.getLength(); r++)
         result = result + (r > 1 ? ", " : "") + order.getEntry(r) + " x"
                  + counts.getValue(order.getEntry(r));
      return result;
   } // end ruleCounts

   private static String locations(ListInterface<Issue> issues)
   {
      String result = "";
      for (int i = 1; i <= issues.getLength(); i++)
         result = result + (i > 1 ? ", " : "") + new File(issues.getEntry(i).getFile()).getName()
                  + ":" + issues.getEntry(i).getLine();
      return result;
   } // end locations

   private static int countRule(ListInterface<Issue> issues, String ruleId)
   {
      int count = 0;
      for (int i = 1; i <= issues.getLength(); i++)
      {
         if (issues.getEntry(i).getRuleId().equals(ruleId))
            count++;
      } // end for
      return count;
   } // end countRule

   private static int countInSteps(ListInterface<MigrationStep> steps, String ruleId)
   {
      int count = 0;
      for (int s = 1; s <= steps.getLength(); s++)
         count = count + countRule(steps.getEntry(s).getIssues(), ruleId);
      return count;
   } // end countInSteps

   private static boolean rankedCorrectly(ListInterface<RankedTask> tasks)
   {
      for (int t = 2; t <= tasks.getLength(); t++)
      {
         RankedTask before = tasks.getEntry(t - 1);
         RankedTask after = tasks.getEntry(t);
         if (before.getRisk() < after.getRisk())
            return false;
         if (before.getRisk() > after.getRisk())
            continue;
         if (before.getOccurrences() < after.getOccurrences())
            return false;
         if ((before.getOccurrences() == after.getOccurrences())
             && (before.getFile().compareTo(after.getFile()) > 0))
            return false;
      } // end for
      return true;
   } // end rankedCorrectly

   // Every task's risk matches the formula, and so does every issue in it.
   private static boolean risksCorrect(ListInterface<RankedTask> tasks)
   {
      for (int t = 1; t <= tasks.getLength(); t++)
      {
         RankedTask task = tasks.getEntry(t);
         int expected = task.getSeverity().getWeight() * (1 + task.getInDegree());
         if (task.getRisk() != expected)
            return false;
         ListInterface<Issue> issues = task.getIssues();
         for (int i = 1; i <= issues.getLength(); i++)
         {
            if (issues.getEntry(i).getSeverity().getWeight() * (1 + task.getInDegree()) != expected)
               return false;
         } // end for
      } // end for
      return true;
   } // end risksCorrect

   private static int countTasks(ListInterface<RankedTask> tasks, String ruleId)
   {
      int count = 0;
      for (int t = 1; t <= tasks.getLength(); t++)
      {
         if (tasks.getEntry(t).getRuleId().equals(ruleId))
            count++;
      } // end for
      return count;
   } // end countTasks

   // Such as "16, 18, 28, 30".
   private static String lineList(RankedTask task)
   {
      ListInterface<Integer> lines = task.getLineNumbers();
      String result = "";
      for (int l = 1; l <= lines.getLength(); l++)
         result = result + (l > 1 ? ", " : "") + lines.getEntry(l);
      return result;
   } // end lineList

   private static boolean noDuplicates(ListInterface<ListInterface<String>> levels)
   {
      DictionaryInterface<String, Boolean> seen = new HashedDictionary<>();
      for (int l = 1; l <= levels.getLength(); l++)
      {
         ListInterface<String> level = levels.getEntry(l);
         for (int i = 1; i <= level.getLength(); i++)
         {
            if (seen.contains(level.getEntry(i)))
               return false;
            seen.add(level.getEntry(i), Boolean.TRUE);
         } // end for
      } // end for
      return true;
   } // end noDuplicates

   private static boolean contains(ListInterface<ListInterface<String>> levels, String key)
   {
      for (int l = 1; l <= levels.getLength(); l++)
      {
         if (levels.getEntry(l).contains(key))
            return true;
      } // end for
      return false;
   } // end contains

   private static String describe(RankedTask task)
   {
      return simple(task.getClassKey()) + ": " + task.getRuleId() + " x" + task.getOccurrences()
             + ", risk " + task.getRisk();
   } // end describe

   private static String simple(String key)
   {
      return key.substring(key.lastIndexOf('.') + 1);
   } // end simple

   // Prints OK or ERROR for one check.
   private static void check(String description, boolean passed)
   {
      if (passed)
         System.out.println("OK    " + description);
      else
         System.out.println("ERROR " + description);
   } // end check

   // Returns true if running action throws an exception of the given type.
   private static boolean throwsException(Runnable action,
                                          Class<? extends RuntimeException> type)
   {
      try
      {
         action.run();
         return false;
      }
      catch (RuntimeException e)
      {
         return type.isInstance(e);
      } // end try
   } // end throwsException
} // end PlannerDemo
