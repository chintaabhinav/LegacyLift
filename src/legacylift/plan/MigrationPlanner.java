package legacylift.plan;

import java.util.Comparator;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;
import legacylift.analyze.AnalysisResult;
import legacylift.analyze.CycleFinder;
import legacylift.analyze.Issue;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;
import legacylift.ds.MergeSort;
import legacylift.scan.FileSummary;

/** Builds a MigrationPlan from an AnalysisResult.
    Step 0: the cycles found by CycleFinder (the same search StructuralAnalyzer
    uses) and their CYCLE issues.
    Steps 1..n: getMigrationOrder() on CycleFinder's acyclic copy of the
    graph (the original graph without each cycle's closing edge), so every
    class comes after the classes it depends on.
    Ranked tasks: concrete fixes are grouped into one task per (class, rule)
    with a HashedDictionary, so "DateUtil: CALENDAR x9" is one task. A task's
    risk = severity weight x (1 + in-degree of its class). HIGH_IMPACT and
    CYCLE issues are not ranked: HIGH_IMPACT is context (the in-degree is
    already in the risk formula) and cycles are handled by step 0; both still
    appear in the steps and step 0. Individual issues are unchanged.
    Tasks are sorted with our stable MergeSort in three passes: by file and
    first line; then by occurrence count, highest first; then by risk,
    highest first. Because each pass is stable, the final order is risk,
    then occurrence count, then file.
    An issue belongs to the top-level class whose line range contains it;
    an issue outside every class (such as an import line) belongs to the
    file's first top-level class.
    Original (LegacyLift). */
public final class MigrationPlanner
{
   private static final Comparator<LocatedIssue> BY_LOCATION = (first, second) ->
   {
      Issue a = first.issue;
      Issue b = second.issue;
      int byFile = a.getFile().compareTo(b.getFile());
      if (byFile != 0)
         return byFile;
      if (a.getLine() != b.getLine())
         return Integer.compare(a.getLine(), b.getLine());
      return Integer.compare(a.getColumn(), b.getColumn());
   };
   private static final Comparator<RankedTask> TASK_BY_FILE = (first, second) ->
   {
      int byFile = first.getFile().compareTo(second.getFile());
      if (byFile != 0)
         return byFile;
      return Integer.compare(first.getLineNumbers().getEntry(1),
                             second.getLineNumbers().getEntry(1));
   };
   private static final Comparator<RankedTask> TASK_BY_COUNT_DESCENDING =
      (first, second) -> Integer.compare(second.getOccurrences(), first.getOccurrences());
   private static final Comparator<RankedTask> TASK_BY_RISK_DESCENDING =
      (first, second) -> Integer.compare(second.getRisk(), first.getRisk());

   private MigrationPlanner()
   {
   } // end private constructor (no objects; static methods only)

   /** Builds a migration plan.
       Precondition: result is not null.
       Postcondition: result is unchanged.
       Time complexity: O(K x (V + E)) to find K cycles, O(V + E) for the
       order, O(I log I) to sort I issues, and O(T log T) to rank T tasks.
       @param result  The output of ProjectAnalyzer.
       @return  A new plan.
       @throws IllegalArgumentException  if result is null. */
   public static MigrationPlan plan(AnalysisResult result)
   {
      if (result == null)
         throw new IllegalArgumentException("Result must not be null.");
      GraphInterface<String> graph = result.getGraph();
      ListInterface<String> classKeys = result.getClassKeys();

      // Step 0 and the safe order
      CycleFinder finder = new CycleFinder(graph, classKeys);
      ListInterface<String> order = finder.getAcyclicGraph().getMigrationOrder();

      // Assign every issue to a class, then put the issues in file order
      DictionaryInterface<String, ListInterface<ClassRange>> rangesByFile =
         indexClassRanges(result.getSummaries(), classKeys);
      ListInterface<Issue> issues = result.getIssues();
      LocatedIssue[] located = new LocatedIssue[issues.getLength()];
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         located[position - 1] = new LocatedIssue(issue, classOf(issue, rangesByFile));
      } // end for
      MergeSort.sort(located, located.length, BY_LOCATION);

      // Group issues by class for the steps (CYCLE issues go to step 0)
      DictionaryInterface<String, ListInterface<Issue>> issuesByClass = new HashedDictionary<>();
      ListInterface<Issue> cycleIssues = new AList<>();
      for (int index = 0; index < located.length; index++)
      {
         Issue issue = located[index].issue;
         String classKey = located[index].classKey;
         if (issue.getRuleId().equals("CYCLE"))
         {
            cycleIssues.add(issue);
         }
         else if (!classKey.isEmpty())
         {
            ListInterface<Issue> classIssues = issuesByClass.getValue(classKey);
            if (classIssues == null)
            {
               classIssues = new AList<>();
               issuesByClass.add(classKey, classIssues);
            } // end if
            classIssues.add(issue);
         } // end if
      } // end for

      // Steps 1..n in safe order
      ListInterface<MigrationStep> steps = new AList<>();
      for (int position = 1; position <= order.getLength(); position++)
      {
         String classKey = order.getEntry(position);
         ListInterface<Issue> classIssues = issuesByClass.getValue(classKey);
         if (classIssues == null)
            classIssues = new AList<>();
         steps.add(new MigrationStep(position, classKey, graph.getInDegree(classKey),
                                     classIssues));
      } // end for

      // Group concrete fixes into one task per (class, rule), in file order
      DictionaryInterface<String, RankedTask> taskOf = new HashedDictionary<>();
      ListInterface<RankedTask> taskList = new AList<>();
      for (int index = 0; index < located.length; index++)
      {
         Issue issue = located[index].issue;
         if (!isRanked(issue))
            continue;
         String classKey = located[index].classKey;
         String groupKey = classKey + "|" + issue.getRuleId();
         RankedTask task = taskOf.getValue(groupKey);
         if (task == null)
         {
            int inDegree = classKey.isEmpty() ? 0 : graph.getInDegree(classKey);
            task = new RankedTask(classKey, inDegree, issue);
            taskOf.add(groupKey, task);
            taskList.add(task);
         }
         else
         {
            task.addIssue(issue);
         } // end if
      } // end for

      // Three stable passes: file, then count (high first), then risk (high first)
      RankedTask[] tasks = new RankedTask[taskList.getLength()];
      for (int index = 0; index < tasks.length; index++)
         tasks[index] = taskList.getEntry(index + 1);
      MergeSort.sort(tasks, tasks.length, TASK_BY_FILE);
      MergeSort.sort(tasks, tasks.length, TASK_BY_COUNT_DESCENDING);
      MergeSort.sort(tasks, tasks.length, TASK_BY_RISK_DESCENDING);
      ListInterface<RankedTask> ranked = new AList<>();
      for (int index = 0; index < tasks.length; index++)
         ranked.add(tasks[index]);

      return new MigrationPlan(finder.getCycles(), finder.getEdgesToBreak(), cycleIssues,
                               steps, ranked);
   } // end plan

   // True for issues that are concrete fixes. HIGH_IMPACT is context (the
   // in-degree is already in the risk formula) and CYCLE is handled by step 0.
   private static boolean isRanked(Issue issue)
   {
      String rule = issue.getRuleId();
      return !rule.equals("HIGH_IMPACT") && !rule.equals("CYCLE");
   } // end isRanked

   // Maps each file path to the line ranges of its top-level classes.
   private static DictionaryInterface<String, ListInterface<ClassRange>> indexClassRanges(
                       ListInterface<FileSummary> summaries, ListInterface<String> classKeys)
   {
      DictionaryInterface<String, Boolean> topLevel = new HashedDictionary<>();
      for (int position = 1; position <= classKeys.getLength(); position++)
         topLevel.add(classKeys.getEntry(position), Boolean.TRUE);

      DictionaryInterface<String, ListInterface<ClassRange>> byFile = new HashedDictionary<>();
      for (int s = 1; s <= summaries.getLength(); s++)
      {
         FileSummary summary = summaries.getEntry(s);
         ListInterface<ClassRange> ranges = new AList<>();
         ListInterface<FileSummary.ClassInfo> classes = summary.getClasses();
         for (int c = 1; c <= classes.getLength(); c++)
         {
            FileSummary.ClassInfo info = classes.getEntry(c);
            String key = summary.getPackageName().isEmpty() ? info.getName()
                         : summary.getPackageName() + "." + info.getName();
            if (topLevel.contains(key))
               ranges.add(new ClassRange(key, info.getStartLine(), info.getEndLine()));
         } // end for
         if (!byFile.contains(summary.getFileName()))
            byFile.add(summary.getFileName(), ranges);
      } // end for
      return byFile;
   } // end indexClassRanges

   // Returns the key of the class containing the issue, or "" if none.
   private static String classOf(Issue issue,
                                 DictionaryInterface<String, ListInterface<ClassRange>> byFile)
   {
      ListInterface<ClassRange> ranges = byFile.getValue(issue.getFile());
      if ((ranges == null) || ranges.isEmpty())
         return "";
      for (int position = 1; position <= ranges.getLength(); position++)
      {
         ClassRange range = ranges.getEntry(position);
         if ((issue.getLine() >= range.start)
             && ((range.end == 0) || (issue.getLine() <= range.end)))
            return range.key;
      } // end for
      return ranges.getEntry(1).key; // Outside every class, such as an import line
   } // end classOf

   // An issue together with the key of the class it belongs to.
   private static class LocatedIssue
   {
      private final Issue issue;
      private final String classKey; // "" if in no class

      private LocatedIssue(Issue anIssue, String aClassKey)
      {
         issue = anIssue;
         classKey = aClassKey;
      } // end constructor
   } // end LocatedIssue

   // A top-level class and its line range.
   private static class ClassRange
   {
      private final String key;
      private final int start;
      private final int end; // 0 if never closed

      private ClassRange(String classKey, int startLine, int endLine)
      {
         key = classKey;
         start = startLine;
         end = endLine;
      } // end constructor
   } // end ClassRange
} // end MigrationPlanner
