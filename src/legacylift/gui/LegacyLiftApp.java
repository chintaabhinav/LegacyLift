package legacylift.gui;

import java.io.File;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import legacylift.adt.ListInterface;
import legacylift.analyze.AnalysisConfig;
import legacylift.analyze.AnalysisResult;
import legacylift.analyze.Issue;
import legacylift.analyze.ProjectAnalyzer;
import legacylift.analyze.RuleCatalog;
import legacylift.analyze.RuleLoader;
import legacylift.analyze.Severity;
import legacylift.plan.MigrationPlan;
import legacylift.plan.MigrationPlanner;
import legacylift.scan.FileWalker;
import legacylift.transform.TransformSession;

/** The LegacyLift window: four tabs (Project, Issues, Migration Plan,
    Transform). The GUI is thin: analysis is done by ProjectAnalyzer,
    MigrationPlanner, and ImpactAnalyzer.
    Analysis runs on a background thread with a 256 MB stack (CLAUDE.md), so
    the window stays responsive and the recursive DFS can handle long
    dependency chains. Results are handed to Swing only on the event thread
    (SwingUtilities.invokeLater).
    Run from the LegacyLift project folder (rules/rules.csv is found
    relative to it). Projects are opened with "Open Project...".
    Original (LegacyLift). */
public class LegacyLiftApp
{
   private final JFrame frame;
   private final ProjectPanel projectPanel;
   private final IssuesPanel issuesPanel;
   private final PlanPanel planPanel;
   private final TransformPanel transformPanel;
   private final MainTabs tabs;
   private boolean hasResults; // True once any analysis has succeeded

   /** Starts LegacyLift with the system look and feel.
       Precondition: None. Postcondition: the window is shown.
       Time complexity: O(1).
       @param args  Not used. */
   public static void main(String[] args)
   {
      SwingUtilities.invokeLater(() ->
      {
         try
         {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
         }
         catch (Exception e)
         {
            // Keep the default look and feel
         } // end try
         new LegacyLiftApp().frame.setVisible(true);
      });
   } // end main

   /** Builds the window (call on the event thread).
       Precondition: called on the Swing event thread.
       Postcondition: the window is built but not yet visible.
       Time complexity: O(1). */
   public LegacyLiftApp()
   {
      frame = new JFrame("LegacyLift");
      frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
      issuesPanel = new IssuesPanel();
      planPanel = new PlanPanel();
      transformPanel = new TransformPanel();
      projectPanel = new ProjectPanel(this::analyze, this::showFileIssues, this::showIssuesTab,
                                      this::showPlanTab);
      tabs = new MainTabs(projectPanel, issuesPanel, planPanel, transformPanel);
      hasResults = false;
      frame.setContentPane(tabs);
      frame.getRootPane().setDefaultButton(projectPanel.getDefaultButton()); // Enter = Open Project...
      frame.setSize(1300, 850);
      frame.setLocationRelativeTo(null);
   } // end default constructor

   /** Builds the window title for a project.
       Precondition: projectName is not null. Postcondition: unchanged.
       Time complexity: O(length of projectName).
       @param projectName  The project folder's name.
       @return  "LegacyLift: " followed by the name. */
   public static String titleFor(String projectName)
   {
      return "LegacyLift: " + projectName;
   } // end titleFor

   // A file was clicked in the Project tab's tree.
   private void showFileIssues(File file)
   {
      issuesPanel.showFile(file);
      tabs.setSelectedComponent(issuesPanel);
   } // end showFileIssues

   private void showIssuesTab()
   {
      tabs.setSelectedComponent(issuesPanel);
   } // end showIssuesTab

   private void showPlanTab()
   {
      tabs.setSelectedComponent(planPanel);
   } // end showPlanTab

   // Starts the analysis of a folder on a background thread with a large stack.
   private void analyze(File root)
   {
      projectPanel.clearLog();
      projectPanel.appendLog("Analyzing " + root.getAbsolutePath() + " ...");
      projectPanel.setBusy(true, "Analyzing " + root.getName() + " ...");
      tabs.setProjectLoaded(false); // Until the new results arrive
      long start = System.currentTimeMillis();
      Runnable task = () -> runAnalysis(root, start);
      Thread worker = new Thread(null, task, "scan", 256 * 1024 * 1024);
      worker.start();
   } // end analyze

   // Runs on the "scan" thread: never touches Swing directly.
   private void runAnalysis(File root, long start)
   {
      try
      {
         ListInterface<File> files = FileWalker.findJavaFiles(root);
         FileTreeModel treeModel = new FileTreeModel(root, files);
         AnalysisResult result = ProjectAnalyzer.analyze(root);
         MigrationPlan plan = MigrationPlanner.plan(result);
         GraphLayout layout = new GraphLayout(result.getGraph(), result.getClassKeys());
         FileIssueIndex issueIndex = new FileIssueIndex(result.getIssues());
         long elapsed = System.currentTimeMillis() - start;
         ProjectStats stats = new ProjectStats(files.getLength(), result, plan, elapsed);
         TransformSession session = new TransformSession(plan, root,
                                                         new File(AnalysisConfig.RULES_FILE));
         RuleCatalog catalog = new RuleCatalog(RuleLoader.load(new File(AnalysisConfig.RULES_FILE)));
         SwingUtilities.invokeLater(() ->
            showResults(root, stats, treeModel, issueIndex, result, plan, layout, session, catalog));
      }
      catch (Exception | StackOverflowError e)
      {
         SwingUtilities.invokeLater(() -> showError(e));
      } // end try
   } // end runAnalysis

   // Runs on the event thread.
   private void showResults(File root, ProjectStats stats, FileTreeModel treeModel,
                            FileIssueIndex issueIndex, AnalysisResult result, MigrationPlan plan,
                            GraphLayout layout, TransformSession session, RuleCatalog catalog)
   {
      projectPanel.setTree(treeModel, issueIndex);
      projectPanel.showStats(stats);
      ListInterface<Issue> issues = result.getIssues();
      ListInterface<String> errors = result.getScanErrors();
      projectPanel.appendLog("Files:        " + stats.getFiles());
      projectPanel.appendLog("Classes:      " + stats.getClasses() + "  ("
                             + stats.getDependencies() + " dependencies)");
      projectPanel.appendLog("Issues:       " + stats.getIssues() + "  (HIGH "
                             + stats.getIssues(Severity.HIGH) + ", MEDIUM "
                             + stats.getIssues(Severity.MEDIUM) + ", LOW "
                             + stats.getIssues(Severity.LOW) + ")");
      projectPanel.appendLog("Cycles:       " + stats.getCycles());
      projectPanel.appendLog("Tasks:        " + stats.getTasks());
      projectPanel.appendLog("Scan errors:  " + errors.getLength());
      for (int position = 1; position <= errors.getLength(); position++)
         projectPanel.appendLog("   " + errors.getEntry(position));
      projectPanel.appendLog("Done in " + stats.getElapsedMillis() + " ms.");
      projectPanel.appendLog("Click a file in the tree to see its issues.");

      issuesPanel.setResult(result, plan, catalog, root.getName());
      planPanel.setPlan(result, plan, layout);
      transformPanel.setSession(session);
      frame.setTitle(titleFor(root.getName()));
      hasResults = true;
      tabs.setProjectLoaded(true);
      projectPanel.setBusy(false, "Analyzed " + root.getName() + ": " + issues.getLength()
                                  + " issues. See the Issues and Migration Plan tabs.");
   } // end showResults

   // Runs on the event thread.
   private void showError(Throwable error)
   {
      String message = (error instanceof StackOverflowError)
                       ? "The dependency chain is too deep to analyze."
                       : String.valueOf(error.getMessage());
      projectPanel.appendLog("ERROR: " + message);
      projectPanel.setBusy(false, "Analysis failed.");
      tabs.setProjectLoaded(hasResults); // Earlier results, if any, stay usable
      JOptionPane.showMessageDialog(frame, "Analysis failed:\n" + message
                                    + "\n\n(LegacyLift must run from its project folder so it"
                                    + " can find rules/rules.csv.)", "LegacyLift",
                                    JOptionPane.ERROR_MESSAGE);
   } // end showError
} // end LegacyLiftApp
