package legacylift.test;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JProgressBar;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.border.TitledBorder;
import javax.swing.text.JTextComponent;
import legacylift.adt.ListInterface;
import legacylift.analyze.AnalysisResult;
import legacylift.analyze.ProjectAnalyzer;
import legacylift.ds.AList;
import legacylift.gui.ProjectPanel;
import legacylift.gui.TransformPanel;
import legacylift.plan.MigrationPlan;
import legacylift.plan.MigrationPlanner;
import legacylift.plan.RankedTask;
import legacylift.transform.TaskStatus;
import legacylift.transform.TransformSession;

/** A demo for the UI polish of the Project and Transform tabs, in the style
    of LinkedBagDemo1. Runs headless on the legacy-bank sample (found by SampleLocator). It checks:
    - the Project tab's right pane is titled "Summary" and its log is 8 lines;
    - the "N tasks need manual review" line (no tasks, one task, all 18);
    - the "File: N lines changed (old -> new)" line;
    - the session's new lookups (rule of a task, applied edit, manual tasks);
    - the Transform tab itself, by clicking its buttons: Apply All Safe
      selects the first applied fix and shows its diff; a CHECK apply shows
      "Compiling working copy..." with a progress bar and disables every
      button; after any Apply the fix stays selected with its diff shown.
    Usage: java legacylift.test.TransformUiDemo   (from the project folder)
    Original (LegacyLift). */
public class TransformUiDemo
{
   private static final String PKG = "com.legacybank.";
   private static final String[] BUTTONS = {"Preview", "Apply", "Apply All Safe", "Undo", "Redo",
                                            "Export Modernized Project..."};

   public static void main(String[] args) throws Exception
   {
      System.setProperty("java.awt.headless", "true");
      File sample = SampleLocator.find();
      File rules = new File("rules/rules.csv");
      AnalysisResult result = ProjectAnalyzer.analyze(sample, rules);
      MigrationPlan plan = MigrationPlanner.plan(result);

      testProjectTab();
      testManualText(plan, rules, sample);
      testChangeText();
      testSessionLookups(plan, sample, rules);
      testTransformTab(plan, sample, rules);
      System.out.println("\nDone.");
   } // end main

   private static void testProjectTab()
   {
      System.out.println("--- Project tab ---");
      ProjectPanel panel = new ProjectPanel(file -> { }, file -> { }, () -> { }, () -> { });
      check("right pane is titled \"Summary\"", hasTitledBorder(panel, "Summary"));
      check("no pane is titled \"Scan Log\" any more", !hasTitledBorder(panel, "Scan Log"));
      ListInterface<JTextArea> areas = findAll(panel, JTextArea.class);
      check("the log is one text area, 8 lines tall",
            areas.getLength() == 1 && areas.getEntry(1).getRows() == 8);
   } // end testProjectTab

   private static void testManualText(MigrationPlan plan, File rules, File sample) throws IOException
   {
      System.out.println("\n--- \"Tasks need manual review\" line ---");
      check("no MANUAL tasks: \"No tasks need manual review.\"",
            TransformPanel.manualReviewText(new AList<>()).equals("No tasks need manual review."));
      TransformSession session = new TransformSession(plan, sample, rules);
      ListInterface<RankedTask> manual = session.getManualTasks();
      ListInterface<RankedTask> one = new AList<>();
      one.add(manual.getEntry(1));
      check("one task: singular \"1 task needs\"", TransformPanel.manualReviewText(one)
            .equals("1 task needs manual review (rules: CALENDAR). See the Migration Plan tab."));
      ListInterface<RankedTask> twoSameRule = new AList<>();
      twoSameRule.add(manual.getEntry(2));   // DateUtil DATE
      twoSameRule.add(manual.getEntry(5));   // SavingsAccount DATE
      check("two tasks of one rule: the rule is named once",
            TransformPanel.manualReviewText(twoSameRule)
            .equals("2 tasks need manual review (rules: DATE). See the Migration Plan tab."));
      check("the sample has 18 MANUAL tasks (27 ranked - 4 SAFE - 5 CHECK)",
            manual.getLength() == 18 && session.getFixableTasks().getLength() == 9);
      String all = TransformPanel.manualReviewText(manual);
      System.out.println("   " + all);
      check("all 18: 11 rules, each once, in ranked order", all.equals(
            "18 tasks need manual review (rules: CALENDAR, DATE, ENUMERATION, FINALLY_CLOSE, "
            + "STACK, RAW_TYPE, DUPLICATE_CODE, DEEP_NESTING, INDEX_FOR, LONG_METHOD, DEAD_CLASS)."
            + " See the Migration Plan tab."));
   } // end testManualText

   private static void testChangeText()
   {
      System.out.println("\n--- \"N lines changed\" line ---");
      check("one line: \"1 line changed\"", TransformPanel.changeSummaryText("DBUtil.java", 1,
            "StringBuffer", "StringBuilder")
            .equals("DBUtil.java: 1 line changed (StringBuffer -> StringBuilder)"));
      check("many lines: \"3 lines changed\"", TransformPanel.changeSummaryText("Customer.java", 3,
            "Vector", "ArrayList").equals("Customer.java: 3 lines changed (Vector -> ArrayList)"));
      check("zero lines: \"0 lines changed\"", TransformPanel.changeSummaryText("A.java", 0, "X", "Y")
            .equals("A.java: 0 lines changed (X -> Y)"));
      check("no rule: the parentheses are left out",
            TransformPanel.changeSummaryText("A.java", 2, "", "").equals("A.java: 2 lines changed"));
   } // end testChangeText

   private static void testSessionLookups(MigrationPlan plan, File sample, File rules)
      throws IOException
   {
      System.out.println("\n--- Session lookups ---");
      TransformSession session = new TransformSession(plan, sample, rules);
      RankedTask safe = find(session, PKG + "DBUtil", "STRINGBUFFER");
      check("getRule: STRINGBUFFER is StringBuffer -> StringBuilder",
            session.getRule(safe).getTrigger().equals("StringBuffer")
            && session.getRule(safe).getReplacement().equals("StringBuilder"));
      check("no applied edit before apply", !session.hasAppliedEdit(safe));
      check("getAppliedEdit with none throws IllegalStateException",
            throwsIllegalState(() -> session.getAppliedEdit(safe)));
      session.apply(safe);
      check("after apply: the edit is remembered, StringBuffer -> StringBuilder",
            session.hasAppliedEdit(safe)
            && session.getAppliedEdit(safe).getOldText().contains("StringBuffer sb")
            && session.getAppliedEdit(safe).getNewText().contains("StringBuilder sb"));
      session.undo();
      check("after undo: no applied edit", !session.hasAppliedEdit(safe));
      session.redo();
      check("after redo: the edit is back", session.hasAppliedEdit(safe));
      RankedTask reverted = find(session, PKG + "Customer", "VECTOR");
      session.apply(reverted);
      check("a reverted CHECK has no applied edit",
            session.getStatus(reverted) == TaskStatus.REVERTED && !session.hasAppliedEdit(reverted));
      check("null task: hasAppliedEdit is false", !session.hasAppliedEdit(null));
   } // end testSessionLookups

   private static void testTransformTab(MigrationPlan plan, File sample, File rules) throws Exception
   {
      System.out.println("\n--- Transform tab (buttons clicked headless) ---");
      TransformSession session = new TransformSession(plan, sample, rules);
      TransformPanel panel = new TransformPanel();
      onEdt(() -> panel.setSession(session));
      JTable table = findAll(panel, JTable.class).getEntry(1);
      JProgressBar progress = findAll(panel, JProgressBar.class).getEntry(1);

      check("the manual review line is shown below the fixes",
            hasText(panel, TransformPanel.manualReviewText(session.getManualTasks())));
      check("no progress bar before any work", !progress.isVisible());

      // Apply All Safe: the first applied fix is selected and its diff shown
      onEdt(() -> button(panel, "Apply All Safe").doClick());
      waitUntilIdle(panel);
      check("Apply All Safe selects the first applied fix (DBUtil STRINGBUFFER)",
            selected(table, session) == find(session, PKG + "DBUtil", "STRINGBUFFER"));
      check("its diff is shown: before has StringBuffer, after has StringBuilder",
            area(panel, 1).getText().contains("StringBuffer sb")
            && area(panel, 2).getText().contains("StringBuilder sb"));
      check("summary line: \"DBUtil.java: 1 line changed (StringBuffer -> StringBuilder)\"",
            hasLabel(panel, " DBUtil.java: 1 line changed (StringBuffer -> StringBuilder)"));
      check("changed line highlighted in both views",
            area(panel, 1).getHighlighter().getHighlights().length == 1
            && area(panel, 2).getHighlighter().getHighlights().length == 1);
      check("status bar: \"Applied 4 SAFE fixes. Showing the first one.\"",
            hasLabel(panel, " Applied 4 SAFE fixes. Showing the first one."));
      check("no progress bar after SAFE fixes (no compile)", !progress.isVisible());

      // A CHECK fix that is kept: compiling state, then still selected
      RankedTask kept = find(session, PKG + "OldReport", "VECTOR");
      selectRow(table, session, kept);
      boolean[] during = new boolean[3];
      onEdt(() ->
      {
         button(panel, "Apply").doClick();
         during[0] = panel.isBusy() && progress.isVisible() && progress.isIndeterminate();
         during[1] = hasLabel(panel, " Compiling working copy...");
         during[2] = allButtonsDisabled(panel);
      });
      check("during the compile: an indeterminate progress bar is shown", during[0]);
      check("during the compile: status \"Compiling working copy...\"", during[1]);
      check("during the compile: all six buttons are disabled", during[2]);
      waitUntilIdle(panel);
      check("after the compile: progress bar hidden, buttons enabled again",
            !progress.isVisible() && button(panel, "Apply All Safe").isEnabled());
      check("the kept CHECK fix stays selected and is Applied",
            selected(table, session) == kept && session.getStatus(kept) == TaskStatus.APPLIED);
      check("summary line: \"OldReport.java: 1 line changed (Vector -> ArrayList)\"",
            hasLabel(panel, " OldReport.java: 1 line changed (Vector -> ArrayList)"));

      // A CHECK fix that is reverted: stays selected, the tried change is shown
      RankedTask reverted = find(session, PKG + "Customer", "VECTOR");
      selectRow(table, session, reverted);
      onEdt(() -> button(panel, "Apply").doClick());
      waitUntilIdle(panel);
      check("the reverted CHECK fix stays selected and is Reverted",
            selected(table, session) == reverted && session.getStatus(reverted) == TaskStatus.REVERTED);
      check("summary line for the tried change: \"Customer.java: 3 lines changed (Vector -> ArrayList)\"",
            hasLabel(panel, " Customer.java: 3 lines changed (Vector -> ArrayList)"));
      check("details show the compiler error", hasTextContaining(panel, "Customer.java:29"));

      // Undo shows the undone change with the same summary line
      onEdt(() -> button(panel, "Undo").doClick());
      waitUntilIdle(panel);
      check("Undo selects the undone fix (OldReport VECTOR) and shows its summary",
            selected(table, session) == kept
            && hasLabel(panel, " OldReport.java: 1 line changed (Vector -> ArrayList)"));
   } // end testTransformTab

   // ----- Helpers -----

   private static RankedTask find(TransformSession session, String classKey, String ruleId)
   {
      ListInterface<RankedTask> tasks = session.getFixableTasks();
      for (int position = 1; position <= tasks.getLength(); position++)
      {
         RankedTask task = tasks.getEntry(position);
         if (task.getClassKey().equals(classKey) && task.getRuleId().equals(ruleId))
            return task;
      } // end for
      throw new IllegalArgumentException("No task " + classKey + " " + ruleId);
   } // end find

   private static RankedTask selected(JTable table, TransformSession session)
   {
      int row = table.getSelectedRow();
      return (row < 0) ? null : session.getFixableTasks().getEntry(row + 1);
   } // end selected

   private static void selectRow(JTable table, TransformSession session, RankedTask task)
      throws Exception
   {
      ListInterface<RankedTask> tasks = session.getFixableTasks();
      for (int position = 1; position <= tasks.getLength(); position++)
      {
         if (tasks.getEntry(position) == task)
         {
            int row = position - 1;
            onEdt(() -> table.setRowSelectionInterval(row, row));
         } // end if
      } // end for
   } // end selectRow

   private static void waitUntilIdle(TransformPanel panel) throws Exception
   {
      boolean[] busy = {true};
      long deadline = System.currentTimeMillis() + 60_000;
      while (busy[0] && (System.currentTimeMillis() < deadline))
      {
         Thread.sleep(50);
         onEdt(() -> busy[0] = panel.isBusy());
      } // end while
      onEdt(() -> { }); // Let the "done" step finish
   } // end waitUntilIdle

   private static void onEdt(Runnable action) throws InterruptedException, InvocationTargetException
   {
      SwingUtilities.invokeAndWait(action);
   } // end onEdt

   private static boolean allButtonsDisabled(Container root)
   {
      for (String text : BUTTONS)
      {
         if (button(root, text).isEnabled())
            return false;
      } // end for
      return true;
   } // end allButtonsDisabled

   private static JButton button(Container root, String text)
   {
      ListInterface<JButton> buttons = findAll(root, JButton.class);
      for (int position = 1; position <= buttons.getLength(); position++)
      {
         if (buttons.getEntry(position).getText().equals(text))
            return buttons.getEntry(position);
      } // end for
      throw new IllegalArgumentException("No button " + text);
   } // end button

   // The n-th monospaced text area: 1 = Before, 2 = After
   private static JTextArea area(Container root, int n)
   {
      ListInterface<JTextArea> areas = findAll(root, JTextArea.class);
      int found = 0;
      for (int position = 1; position <= areas.getLength(); position++)
      {
         JTextArea candidate = areas.getEntry(position);
         if (candidate.getFont().getFamily().equals(java.awt.Font.MONOSPACED)
             || candidate.getFont().getName().equals(java.awt.Font.MONOSPACED))
         {
            found++;
            if (found == n)
               return candidate;
         } // end if
      } // end for
      throw new IllegalArgumentException("No code area " + n);
   } // end area

   private static boolean hasLabel(Container root, String text)
   {
      ListInterface<JLabel> labels = findAll(root, JLabel.class);
      for (int position = 1; position <= labels.getLength(); position++)
      {
         if (text.equals(labels.getEntry(position).getText()))
            return true;
      } // end for
      return false;
   } // end hasLabel

   private static boolean hasText(Container root, String text)
   {
      ListInterface<JTextComponent> parts = findAll(root, JTextComponent.class);
      for (int position = 1; position <= parts.getLength(); position++)
      {
         if (text.equals(parts.getEntry(position).getText()))
            return true;
      } // end for
      return false;
   } // end hasText

   private static boolean hasTextContaining(Container root, String part)
   {
      ListInterface<JTextComponent> parts = findAll(root, JTextComponent.class);
      for (int position = 1; position <= parts.getLength(); position++)
      {
         if (parts.getEntry(position).getText().contains(part))
            return true;
      } // end for
      return false;
   } // end hasTextContaining

   private static boolean hasTitledBorder(Component component, String title)
   {
      if ((component instanceof javax.swing.JComponent)
          && (((javax.swing.JComponent) component).getBorder() instanceof TitledBorder)
          && ((TitledBorder) ((javax.swing.JComponent) component).getBorder()).getTitle().equals(title))
         return true;
      if (component instanceof Container)
      {
         for (Component child : ((Container) component).getComponents())
         {
            if (hasTitledBorder(child, title))
               return true;
         } // end for
      } // end if
      return false;
   } // end hasTitledBorder

   private static <C> ListInterface<C> findAll(Component root, Class<C> type)
   {
      ListInterface<C> found = new AList<>();
      collect(root, type, found);
      return found;
   } // end findAll

   private static <C> void collect(Component component, Class<C> type, ListInterface<C> found)
   {
      if (type.isInstance(component))
         found.add(type.cast(component));
      if (component instanceof Container)
      {
         for (Component child : ((Container) component).getComponents())
            collect(child, type, found);
      } // end if
   } // end collect

   private static boolean throwsIllegalState(Runnable action)
   {
      try
      {
         action.run();
         return false;
      }
      catch (IllegalStateException e)
      {
         return true;
      } // end try
   } // end throwsIllegalState

   private static void check(String description, boolean passed)
   {
      System.out.println((passed ? "OK    " : "ERROR ") + description);
   } // end check
} // end TransformUiDemo
