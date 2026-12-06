package legacylift.gui;

import legacylift.adt.ListInterface;
import legacylift.analyze.AnalysisResult;
import legacylift.analyze.FixMode;
import legacylift.analyze.Issue;
import legacylift.analyze.Rule;
import legacylift.analyze.RuleCatalog;
import legacylift.ds.AList;
import legacylift.plan.MigrationPlan;
import legacylift.plan.RankedTask;
import legacylift.scan.FileSummary;

/** Builds the content of the Issues tab's "Why this matters" panel for one
    issue: a title, why it is a problem (RuleCatalog), the suggested change
    (for rules.csv rules with a replacement), and what its fix mode means.
    For a CYCLE issue it also lists the old-code tasks blocked by the cycle
    and the suggested edge to remove; for a HIGH_IMPACT issue it lists the
    class's dependents and says why changes there are risky. No Swing, so it
    can be tested without a screen.
    Original (LegacyLift). */
public final class IssueExplainer
{
   private final RuleCatalog catalog;
   private final AnalysisResult result;
   private final MigrationPlan plan;

   /** Creates an explainer for one analysis.
       Precondition: no argument is null. Postcondition: ready.
       Time complexity: O(1).
       @param ruleCatalog  The rule explanations.
       @param analysis     The analysis result (graph and file summaries).
       @param migration    The migration plan (cycles, edges, ranked tasks).
       @throws IllegalArgumentException  if an argument is null. */
   public IssueExplainer(RuleCatalog ruleCatalog, AnalysisResult analysis, MigrationPlan migration)
   {
      if ((ruleCatalog == null) || (analysis == null) || (migration == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      catalog = ruleCatalog;
      result = analysis;
      plan = migration;
   } // end constructor

   /** Explains one issue.
       Precondition: issue is not null.
       Postcondition: unchanged.
       Time complexity: O(c + t + s) for c cycle classes, t ranked tasks, and
       s file summaries.
       @param issue  The issue.
       @return  The explanation.
       @throws IllegalArgumentException  if issue is null. */
   public Explanation explain(Issue issue)
   {
      if (issue == null)
         throw new IllegalArgumentException("Issue must not be null.");
      String ruleId = issue.getRuleId();
      Explanation explanation = new Explanation();
      boolean known = catalog.contains(ruleId);
      explanation.title = ruleId + ": " + (known ? catalog.getShortName(ruleId) : "issue");
      explanation.problem = known ? catalog.getDescription(ruleId) : issue.getMessage();
      if (catalog.isCsvRule(ruleId))
      {
         Rule rule = catalog.getCsvRule(ruleId);
         if (!rule.getReplacement().isEmpty())
            explanation.suggestedChange = rule.getTrigger() + " -> " + rule.getReplacement();
         if (!rule.getRequiredImport().isEmpty())
            explanation.requiredImport = "import " + rule.getRequiredImport() + ";";
      } // end if
      explanation.fixModeText = describeFixMode(issue.getFixMode());

      String classKey = classKeyOf(issue);
      if (ruleId.equals("CYCLE") && (classKey != null))
         explainCycle(classKey, explanation);
      else if (ruleId.equals("HIGH_IMPACT") && (classKey != null))
         explainHighImpact(classKey, explanation);
      return explanation;
   } // end explain

   /** Gets one sentence explaining a fix mode.
       Precondition: fixMode is not null. Postcondition: unchanged.
       Time complexity: O(1).
       @param fixMode  SAFE, CHECK, or MANUAL.
       @return  The sentence. */
   public static String describeFixMode(FixMode fixMode)
   {
      if (fixMode == FixMode.SAFE)
         return "SAFE: the replacement behaves the same, so the Transform tab applies it"
                + " directly.";
      if (fixMode == FixMode.CHECK)
         return "CHECK: the Transform tab applies it, then compiles the whole project, and"
                + " undoes it if the code no longer compiles.";
      return "MANUAL: never applied automatically, because a person has to decide how to"
             + " change the code.";
   } // end describeFixMode

   // CYCLE: the loop path, the old-code tasks of each class in the loop
   // (grouped by class in cycle order), and the edge to remove with how.
   private void explainCycle(String classKey, Explanation explanation)
   {
      explanation.designLabel = "Design problem, not old code";
      ListInterface<ListInterface<String>> cycles = plan.getCyclesToBreak();
      for (int c = 1; c <= cycles.getLength(); c++)
      {
         ListInterface<String> cycle = cycles.getEntry(c);
         if (!cycle.contains(classKey))
            continue;
         StringBuilder path = new StringBuilder();
         for (int position = 1; position <= cycle.getLength(); position++)
            path.append(GraphLayout.simpleName(cycle.getEntry(position))).append(" -> ");
         explanation.cyclePath = path.append(GraphLayout.simpleName(cycle.getEntry(1))).toString();

         // The ranked list is in descending risk order (the planner's last
         // stable pass), so one walk per class lists that class's tasks by risk
         ListInterface<RankedTask> tasks = plan.getRankedTasks();
         for (int position = 1; position <= cycle.getLength(); position++)
         {
            String member = cycle.getEntry(position);
            String name = GraphLayout.simpleName(member);
            ListInterface<String> group = new AList<>();
            for (int t = 1; t <= tasks.getLength(); t++)
            {
               RankedTask task = tasks.getEntry(t);
               String rule = task.getRuleId();
               if (!task.getClassKey().equals(member) || rule.equals("CYCLE")
                   || rule.equals("HIGH_IMPACT"))
                  continue;
               group.add(rule + " x" + task.getOccurrences() + " (" + task.getFixMode()
                         + ", risk " + task.getRisk() + ")");
               explanation.blockedTasks.add(name + ": " + rule + " x" + task.getOccurrences()
                                            + " (" + task.getFixMode() + ")");
            } // end for
            explanation.cycleClasses.add(name);
            explanation.blockedByClass.add(group);
         } // end for

         if (c <= plan.getEdgesToBreak().getLength())
         {
            String edge = plan.getEdgesToBreak().getEntry(c);
            int arrow = edge.indexOf(" -> ");
            if (arrow >= 0)
            {
               String from = GraphLayout.simpleName(edge.substring(0, arrow));
               String to = GraphLayout.simpleName(edge.substring(arrow + 4));
               explanation.edgeToRemove = from + " -> " + to;
               explanation.howText = howToRemove(from, to);
            } // end if
         } // end if
         return;
      } // end for
   } // end explainCycle

   /** Builds the advice for removing a dependency from -&gt; to, such as
       "How: change Customer so it no longer refers to Account directly, for
       example store account IDs instead of Account objects, pass the needed
       data in as parameters, or depend on an interface."
       Precondition: arguments are not null or empty. Postcondition: unchanged.
       Time complexity: O(length of the names).
       @param from  The class that should stop using the other (simple name).
       @param to    The class it uses (simple name).
       @return  The sentence. */
   public static String howToRemove(String from, String to)
   {
      return "How: change " + from + " so it no longer refers to " + to + " directly, for"
             + " example store " + words(to) + " IDs instead of " + to + " objects, pass the"
             + " needed data in as parameters, or depend on an interface.";
   } // end howToRemove

   // "TransactionLog" becomes "transaction log".
   private static String words(String camelCase)
   {
      StringBuilder text = new StringBuilder();
      for (int index = 0; index < camelCase.length(); index++)
      {
         char letter = camelCase.charAt(index);
         if (Character.isUpperCase(letter) && (index > 0))
            text.append(' ');
         text.append(Character.toLowerCase(letter));
      } // end for
      return text.toString();
   } // end words

   // HIGH_IMPACT: the dependents and why changes here are risky.
   private void explainHighImpact(String classKey, Explanation explanation)
   {
      ListInterface<String> dependents = result.getGraph().getDependents(classKey);
      for (int position = 1; position <= dependents.getLength(); position++)
         explanation.dependents.add(GraphLayout.simpleName(dependents.getEntry(position)));
      String name = GraphLayout.simpleName(classKey);
      explanation.riskText = PlanPanel.plural(dependents.getLength(), "class")
                             + ((dependents.getLength() == 1) ? " uses " : " use ") + name
                             + " directly. Changing its methods or behavior can break any of"
                             + " them, so change " + name + " in small steps and re-test every"
                             + " class listed above.";
   } // end explainHighImpact

   // The class an issue was reported on (class issues are reported at the
   // class's start line), or null if no class starts there.
   private String classKeyOf(Issue issue)
   {
      ListInterface<FileSummary> summaries = result.getSummaries();
      for (int s = 1; s <= summaries.getLength(); s++)
      {
         FileSummary summary = summaries.getEntry(s);
         if (!summary.getFileName().equals(issue.getFile()))
            continue;
         ListInterface<FileSummary.ClassInfo> classes = summary.getClasses();
         for (int c = 1; c <= classes.getLength(); c++)
         {
            FileSummary.ClassInfo info = classes.getEntry(c);
            if (info.getStartLine() == issue.getLine())
               return summary.getPackageName().isEmpty() ? info.getName()
                      : summary.getPackageName() + "." + info.getName();
         } // end for
      } // end for
      return null;
   } // end classKeyOf

   /** The content of the panel for one issue. Text parts that do not apply
       are empty strings, and lists that do not apply are empty.
       Original (LegacyLift). */
   public static final class Explanation
   {
      private String title = "";
      private String problem = "";
      private String suggestedChange = "";
      private String requiredImport = "";
      private String fixModeText = "";
      private String designLabel = "";
      private String cyclePath = "";
      private final ListInterface<String> cycleClasses = new AList<>();
      private final ListInterface<ListInterface<String>> blockedByClass = new AList<>();
      private String howText = "";
      private final ListInterface<String> blockedTasks = new AList<>();
      private String edgeToRemove = "";
      private final ListInterface<String> dependents = new AList<>();
      private String riskText = "";

      private Explanation()
      {
      } // end private constructor (made by IssueExplainer)

      /** Gets the title, such as "VECTOR: legacy collection".
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The title. */
      public String getTitle()
      {
         return title;
      } // end getTitle

      /** Gets why the issue is a problem.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The description. */
      public String getProblem()
      {
         return problem;
      } // end getProblem

      /** Gets the suggested change, such as "Vector -> ArrayList".
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The change, or "" if the rule has no replacement. */
      public String getSuggestedChange()
      {
         return suggestedChange;
      } // end getSuggestedChange

      /** Gets the import the change needs, such as "import java.util.ArrayList;".
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The import line, or "" if none is needed. */
      public String getRequiredImport()
      {
         return requiredImport;
      } // end getRequiredImport

      /** Gets one sentence explaining the fix mode.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The sentence. */
      public String getFixModeText()
      {
         return fixModeText;
      } // end getFixModeText

      /** Gets "Design problem, not old code" for a CYCLE issue.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The label, or "" for other rules. */
      public String getDesignLabel()
      {
         return designLabel;
      } // end getDesignLabel

      /** Gets the loop, such as "Account -&gt; TransactionLog -&gt; Customer
          -&gt; Account" (CYCLE only).
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The path, or "" for other rules. */
      public String getCyclePath()
      {
         return cyclePath;
      } // end getCyclePath

      /** Gets the cycle's classes in cycle order (CYCLE only); entry i goes
          with getBlockedByClass() entry i.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The simple class names (read-only); empty for other rules. */
      public ListInterface<String> getCycleClasses()
      {
         return cycleClasses;
      } // end getCycleClasses

      /** Gets each cycle class's old-code tasks by descending risk, such as
          "VECTOR x4 (CHECK, risk 8)"; a class with none has an empty list
          (CYCLE only).
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  One list per class of getCycleClasses() (read-only). */
      public ListInterface<ListInterface<String>> getBlockedByClass()
      {
         return blockedByClass;
      } // end getBlockedByClass

      /** Gets how to remove the suggested edge (CYCLE only).
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The "How: ..." sentence, or "" for other rules. */
      public String getHowText()
      {
         return howText;
      } // end getHowText

      /** Gets the old-code tasks in the cycle's classes, such as
          "Customer: VECTOR x4 (CHECK)", in the grouped order (CYCLE only).
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The tasks (read-only); empty for other rules. */
      public ListInterface<String> getBlockedTasks()
      {
         return blockedTasks;
      } // end getBlockedTasks

      /** Gets the suggested dependency to remove, such as "Customer -> Account"
          (CYCLE only).
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The edge, or "" for other rules. */
      public String getEdgeToRemove()
      {
         return edgeToRemove;
      } // end getEdgeToRemove

      /** Gets the classes that use this class directly (HIGH_IMPACT only).
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The simple class names (read-only); empty for other rules. */
      public ListInterface<String> getDependents()
      {
         return dependents;
      } // end getDependents

      /** Gets why changes to this class are risky (HIGH_IMPACT only).
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The sentence, or "" for other rules. */
      public String getRiskText()
      {
         return riskText;
      } // end getRiskText
   } // end Explanation
} // end IssueExplainer
