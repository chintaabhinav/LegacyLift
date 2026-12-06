package legacylift.test;

import java.awt.Color;
import java.awt.Component;
import java.awt.event.MouseEvent;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import javax.swing.border.TitledBorder;
import javax.swing.event.ListDataEvent;
import javax.swing.event.ListDataListener;
import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;
import legacylift.analyze.AnalysisResult;
import legacylift.analyze.Issue;
import legacylift.analyze.FixMode;
import legacylift.analyze.ProjectAnalyzer;
import legacylift.analyze.RuleCatalog;
import legacylift.analyze.RuleLoader;
import legacylift.analyze.Severity;
import legacylift.ds.AList;
import legacylift.ds.DirectedGraph;
import legacylift.gui.ComboModelAdapter;
import legacylift.gui.FileIssueIndex;
import legacylift.gui.FileTreeModel;
import legacylift.gui.GraphLayout;
import legacylift.gui.GraphPanel;
import legacylift.gui.IssueExplainer;
import legacylift.gui.IssueTableModel;
import legacylift.gui.IssuesPanel;
import legacylift.gui.LegacyLiftApp;
import legacylift.gui.LegendPanel;
import legacylift.gui.ListModelAdapter;
import legacylift.gui.MainTabs;
import legacylift.gui.PlanPanel;
import legacylift.gui.ProjectPanel;
import legacylift.gui.ProjectStats;
import legacylift.gui.RankedTaskTableModel;
import legacylift.gui.SourceGutter;
import legacylift.gui.SourceStyler;
import legacylift.gui.UiColors;
import legacylift.gui.WhyPanel;
import legacylift.plan.ImpactAnalyzer;
import legacylift.plan.MigrationPlan;
import legacylift.plan.MigrationPlanner;
import legacylift.scan.FileWalker;
import legacylift.transform.ReportExporter;

/** A non-GUI demo for the GUI's models, in the style of LinkedBagDemo1.
    Runs headless (no window) on the legacy-bank sample (found by SampleLocator) and checks the issue
    table model and filters, the ranked-task model, the list, combo, and
    tree models, the graph layout (no overlapping boxes, layers respect
    dependencies), and the report sort order. It also paints the graph
    panel and the Issues tab into PNG files, to check the drawing without
    a screen.
    Usage: java legacylift.test.GuiModelDemo [image-folder]
    Run from the LegacyLift project folder.
    Original (LegacyLift). */
public class GuiModelDemo
{
   private static final String PKG = "com.legacybank.";
   private static RuleCatalog catalog; // Loaded once in main from rules/rules.csv
   private static File sample; // Set in main by SampleLocator.find()

   public static void main(String[] args) throws IOException
   {
      System.setProperty("java.awt.headless", "true");
      File imageFolder = (args.length > 0) ? new File(args[0])
                         : new File(System.getProperty("java.io.tmpdir"), "legacylift-gui-test");
      imageFolder.mkdirs();

      sample = SampleLocator.find();
      AnalysisResult result = ProjectAnalyzer.analyze(sample, new File("rules/rules.csv"));
      MigrationPlan plan = MigrationPlanner.plan(result);
      catalog = new RuleCatalog(RuleLoader.load(new File("rules/rules.csv")));

      testIssueTableModel(result.getIssues());
      testFileFilter(result.getIssues());
      testFileIssueIndex(result.getIssues());
      testProjectStats(result, plan);
      testRankedTaskModel(plan);
      testListModels();
      testFileTree();
      GraphLayout layout = testGraphLayout(result);
      testReport(result);
      testProjectPolish(result, plan);
      testColorsAndRenderers(result, plan, layout);
      testSourceView(result, plan);
      testImpactPolish(result, plan, layout);
      testWhyThisMatters(result, plan);
      renderImages(result, plan, layout, imageFolder);
      System.out.println("\nDone.");
   } // end main

   // ---------------------------------------------------------------

   private static void testIssueTableModel(ListInterface<Issue> issues)
   {
      System.out.println("--- IssueTableModel ---");
      IssueTableModel model = new IssueTableModel();
      check("empty model: 0 rows, 6 columns", model.getRowCount() == 0
            && model.getColumnCount() == 6);
      int[] events = {0};
      model.addTableModelListener(event -> events[0]++);
      model.setIssues(issues);
      check("77 rows after setIssues", model.getRowCount() == 77 && model.getTotalCount() == 77);
      check("columns: File, Line, Rule, Severity, Fix mode, Message",
            model.getColumnName(0).equals("File") && model.getColumnName(1).equals("Line")
            && model.getColumnName(2).equals("Rule") && model.getColumnName(3).equals("Severity")
            && model.getColumnName(4).equals("Fix mode")
            && model.getColumnName(5).equals("Message"));
      Issue first = model.getIssueAt(0);
      check("row 0 shows its issue's fields (Account.java line 6)",
            model.getValueAt(0, 0).equals(new File(first.getFile()).getName())
            && model.getValueAt(0, 1).equals(first.getLine() + ":" + first.getColumn())
            && model.getValueAt(0, 2).equals(first.getRuleId())
            && model.getValueAt(0, 5).equals(first.getMessage())
            && model.getValueAt(0, 0).equals("Account.java") && first.getLine() == 6);
      boolean inOrder = true;
      for (int row = 1; row < model.getRowCount(); row++)
      {
         Issue a = model.getIssueAt(row - 1);
         Issue b = model.getIssueAt(row);
         int byFile = a.getFile().compareTo(b.getFile());
         if ((byFile > 0) || ((byFile == 0) && (a.getLine() > b.getLine())))
            inOrder = false;
      } // end for
      check("rows are in file, then line order (Bank.java:67 before :71)", inOrder);
      boolean found1213 = false;
      for (int row = 0; row < model.getRowCount(); row++)
      {
         if (model.getValueAt(row, 0).equals("Bank.java") && model.getValueAt(row, 1).equals("12:13"))
            found1213 = true;
      } // end for
      check("Line column shows line:column (Bank.java \"12:13\", the first Vector on line 12)",
            found1213 && model.getColumnClass(1) == String.class);

      model.setFilters(Severity.HIGH, null, "");
      check("severity HIGH: " + model.getRowCount() + " rows, all HIGH",
            model.getRowCount() == count(issues, Severity.HIGH, null) && allShown(model, Severity.HIGH));
      model.setFilters(null, "VECTOR", null);
      check("rule VECTOR: 14 rows", model.getRowCount() == 14);
      model.setFilters(null, null, "FORMATamount");
      check("search \"FORMATamount\" (case-insensitive): 2 DUPLICATE_CODE rows",
            model.getRowCount() == 2 && model.getIssueAt(0).getRuleId().equals("DUPLICATE_CODE"));
      model.setFilters(Severity.HIGH, "DATE", "");
      check("HIGH + DATE: 16 rows", model.getRowCount() == 16);
      model.setFilters(Severity.HIGH, "VECTOR", "");
      check("HIGH + VECTOR: 0 rows (VECTOR is MEDIUM)", model.getRowCount() == 0);
      model.setFilters(null, null, "transactionlog.java");
      check("search \"transactionlog.java\": 9 rows = 8 in that file + ReportGenerator's"
            + " DUPLICATE_CODE whose message names it (got " + model.getRowCount() + ")",
            model.getRowCount() == 9);
      model.setFilters(Severity.MEDIUM, null, null);
      check("summary counts: MEDIUM shown = " + model.countShown(Severity.MEDIUM)
            + ", HIGH and LOW shown = 0", model.countShown(Severity.MEDIUM) == model.getRowCount()
            && model.countShown(Severity.HIGH) == 0 && model.countShown(Severity.LOW) == 0);
      model.setFilters(null, null, "");
      check("clearing filters shows all 77 again; counts add up to 77", model.getRowCount() == 77
            && model.countShown(Severity.HIGH) + model.countShown(Severity.MEDIUM)
               + model.countShown(Severity.LOW) == 77);
      check("every setIssues/setFilters notified the table (" + events[0] + " events)",
            events[0] == 9);

      ListInterface<String> rules = model.getRuleIds();
      boolean sorted = true;
      for (int r = 2; r <= rules.getLength(); r++)
         sorted = sorted && (rules.getEntry(r - 1).compareTo(rules.getEntry(r)) < 0);
      check("rule filter choices: 16 distinct rules, sorted (" + rules.getEntry(1) + " ... "
            + rules.getEntry(rules.getLength()) + ")", rules.getLength() == 16 && sorted);
      check("getIssueAt(-1) throws IndexOutOfBoundsException",
            throwsException(() -> model.getIssueAt(-1), IndexOutOfBoundsException.class));
   } // end testIssueTableModel

   private static void testFileFilter(ListInterface<Issue> issues)
   {
      System.out.println("\n--- IssueTableModel file filter (tree click) ---");
      IssueTableModel model = new IssueTableModel();
      model.setIssues(issues);
      String relative = new File(sample, "src/com/legacybank/DBUtil.java").getPath();
      model.setFileFilter(relative);
      boolean allDBUtil = true;
      for (int row = 0; row < model.getRowCount(); row++)
         allDBUtil = allDBUtil && model.getValueAt(row, 0).equals("DBUtil.java");
      check("file filter DBUtil.java: 10 rows, all in DBUtil.java", model.getRowCount() == 10
            && allDBUtil && model.hasFileFilter());
      model.setFileFilter(new File(relative).getAbsolutePath());
      check("the absolute path of the same file also gives 10 rows", model.getRowCount() == 10);
      model.setFilters(Severity.MEDIUM, null, "");
      check("file + severity MEDIUM: 7 rows (HASHTABLE 3, ENUMERATION 2, FINALLY_CLOSE 2)",
            model.getRowCount() == 7);
      model.setFilters(null, null, "close");
      check("file + search \"close\": 2 rows", model.getRowCount() == 2);
      model.setFilters(null, null, "");
      model.setFileFilter(new File(sample, "src/com/legacybank/Main.java").getPath());
      check("file filter Main.java: 0 rows (no issues)", model.getRowCount() == 0);
      model.setFileFilter(null);
      check("clearing the file filter shows all 77 again", model.getRowCount() == 77
            && !model.hasFileFilter());
   } // end testFileFilter

   private static void testFileIssueIndex(ListInterface<Issue> issues)
   {
      System.out.println("\n--- FileIssueIndex (tree badges) ---");
      FileIssueIndex index = new FileIssueIndex(issues);
      File folder = new File(sample, "src/com/legacybank");
      File dbUtil = new File(folder, "DBUtil.java");
      check("DBUtil.java: 10 issues, highest HIGH, label \"DBUtil.java (10)\"",
            index.getCount(dbUtil) == 10 && index.getHighestSeverity(dbUtil) == Severity.HIGH
            && index.labelFor(dbUtil).equals("DBUtil.java (10)"));
      File main = new File(folder, "Main.java");
      check("Main.java: 0 issues, no badge (label is just the name)",
            index.getCount(main) == 0 && index.labelFor(main).equals("Main.java"));
      check("Main.java: getHighestSeverity throws NoSuchElementException",
            throwsException(() -> index.getHighestSeverity(main),
                            java.util.NoSuchElementException.class));
      File oldReport = new File(folder, "OldReport.java");
      check("OldReport.java: 5 issues, highest MEDIUM (orange dot: its java.util.Vector)",
            index.getCount(oldReport) == 5 && index.getHighestSeverity(oldReport) == Severity.MEDIUM);
      File customer = new File(folder, "Customer.java");
      check("Customer.java: 6 issues, highest HIGH (its CYCLE issue)",
            index.getCount(customer) == 6 && index.getHighestSeverity(customer) == Severity.HIGH);
      check("DBUtil.java by absolute path gives the same count",
            index.getCount(dbUtil.getAbsoluteFile()) == 10);

      ListInterface<File> files = FileWalker.findJavaFiles(sample);
      int total = 0;
      boolean eachMatches = true;
      for (int f = 1; f <= files.getLength(); f++)
      {
         File file = files.getEntry(f);
         int expected = 0;
         for (int i = 1; i <= issues.getLength(); i++)
         {
            if (new File(issues.getEntry(i).getFile()).getName().equals(file.getName()))
               expected++;
         } // end for
         eachMatches = eachMatches && (index.getCount(file) == expected);
         total = total + index.getCount(file);
      } // end for
      check("every file's count matches its issues; counts add up to 77",
            eachMatches && total == 77);
   } // end testFileIssueIndex

   private static void testProjectStats(AnalysisResult result, MigrationPlan plan)
   {
      System.out.println("\n--- ProjectStats (stat cards) ---");
      ProjectStats stats = new ProjectStats(11, result, plan, 123);
      check("files 11, classes 11, dependencies 33", stats.getFiles() == 11
            && stats.getClasses() == 11 && stats.getDependencies() == 33);
      check("issues 77 = HIGH 31 + MEDIUM 30 + LOW 16", stats.getIssues() == 77
            && stats.getIssues(Severity.HIGH) == 31 && stats.getIssues(Severity.MEDIUM) == 30
            && stats.getIssues(Severity.LOW) == 16);
      check("cycles 1, tasks 27, scan errors 0, time 123 ms", stats.getCycles() == 1
            && stats.getTasks() == 27 && stats.getScanErrors() == 0
            && stats.getElapsedMillis() == 123);
   } // end testProjectStats

   private static void testRankedTaskModel(MigrationPlan plan)
   {
      System.out.println("\n--- RankedTaskTableModel ---");
      RankedTaskTableModel model = new RankedTaskTableModel();
      model.setTasks(plan.getRankedTasks());
      check("27 rows, 5 columns", model.getRowCount() == 27 && model.getColumnCount() == 5);
      check("row 0: 18, DateUtil, CALENDAR, 9, MANUAL",
            model.getValueAt(0, 0).equals(18) && model.getValueAt(0, 1).equals("DateUtil")
            && model.getValueAt(0, 2).equals("CALENDAR") && model.getValueAt(0, 3).equals(9)
            && model.getValueAt(0, 4).equals("MANUAL"));
   } // end testRankedTaskModel

   private static void testListModels()
   {
      System.out.println("\n--- ListModelAdapter and ComboModelAdapter ---");
      ListModelAdapter<String> listModel = new ListModelAdapter<>();
      int[] changes = {0};
      listModel.addListDataListener(new ListDataListener()
      {
         public void intervalAdded(ListDataEvent event)
         {
            changes[0]++;
         } // end intervalAdded

         public void intervalRemoved(ListDataEvent event)
         {
            changes[0]++;
         } // end intervalRemoved

         public void contentsChanged(ListDataEvent event)
         {
            changes[0]++;
         } // end contentsChanged
      });
      ListInterface<String> entries = new AList<>();
      entries.add("a");
      entries.add("b");
      entries.add("c");
      listModel.setEntries(entries);
      check("size 3, index 0 is \"a\" (JList is 0-based, our list is 1-based)",
            listModel.getSize() == 3 && listModel.getElementAt(0).equals("a")
            && listModel.getElementAt(2).equals("c"));
      listModel.setEntries(new AList<>());
      check("replacing with an empty list: size 0; listeners told each time (" + changes[0] + ")",
            listModel.getSize() == 0 && changes[0] == 2);
      ComboModelAdapter<String> combo = new ComboModelAdapter<>();
      combo.setEntries(entries);
      combo.setSelectedItem("b");
      check("combo model remembers the selected item", "b".equals(combo.getSelectedItem()));
   } // end testListModels

   private static void testFileTree()
   {
      System.out.println("\n--- FileTreeModel ---");
      FileTreeModel tree = new FileTreeModel(sample, FileWalker.findJavaFiles(sample));
      Object root = tree.getRoot();
      check("root is \"legacy-bank\" with one child \"src\"", root.toString().equals("legacy-bank")
            && tree.getChildCount(root) == 1 && tree.getChild(root, 0).toString().equals("src"));
      Object pkg = tree.getChild(tree.getChild(tree.getChild(root, 0), 0), 0);
      check("folders src/com/legacybank", pkg.toString().equals("legacybank")
            && !tree.isLeaf(pkg));
      check("11 files (leaves), first Account.java, last TransactionLog.java",
            countLeaves(tree, root) == 11 && tree.getChild(pkg, 0).toString().equals("Account.java")
            && tree.getChild(pkg, 10).toString().equals("TransactionLog.java"));
      check("getIndexOfChild matches getChild for every node", indexesConsistent(tree, root));
      check("getIndexOfChild of a non-child is -1", tree.getIndexOfChild(root, pkg) == -1);
   } // end testFileTree

   private static GraphLayout testGraphLayout(AnalysisResult result)
   {
      System.out.println("\n--- GraphLayout ---");
      GraphInterface<String> graph = result.getGraph();
      ListInterface<String> keys = result.getClassKeys();
      GraphLayout layout = new GraphLayout(graph, keys);

      boolean noOverlap = true;
      boolean inside = true;
      for (int a = 1; a <= keys.getLength(); a++)
      {
         Rectangle boxA = layout.getBox(keys.getEntry(a));
         inside = inside && (boxA.x >= 0) && (boxA.y >= 0)
                  && (boxA.x + boxA.width <= layout.getWidth())
                  && (boxA.y + boxA.height <= layout.getHeight());
         for (int b = a + 1; b <= keys.getLength(); b++)
         {
            Rectangle boxB = layout.getBox(keys.getEntry(b));
            Rectangle grown = new Rectangle(boxA.x - GraphLayout.H_GAP / 2, boxA.y,
                                            boxA.width + GraphLayout.H_GAP, boxA.height);
            if (grown.intersects(boxB))
               noOverlap = false;
         } // end for
      } // end for
      check("11 boxes, none overlapping (with at least the gap between them)",
            keys.getLength() == 11 && noOverlap);
      check("all boxes inside the drawing (" + layout.getWidth() + " x " + layout.getHeight() + ")",
            inside);

      String bad = "";
      int checked = 0;
      for (int k = 1; k <= keys.getLength(); k++)
      {
         String from = keys.getEntry(k);
         ListInterface<String> uses = graph.getNeighbors(from);
         for (int n = 1; n <= uses.getLength(); n++)
         {
            String to = uses.getEntry(n);
            if (layout.isBrokenEdge(from, to))
               continue;
            checked++;
            if ((layout.getLayer(from) <= layout.getLayer(to))
                || (layout.getBox(from).y >= layout.getBox(to).y))
               bad = bad + " " + GraphLayout.simpleName(from) + "->" + GraphLayout.simpleName(to);
         } // end for
      } // end for
      check("layers respect dependencies: all " + checked + " non-broken edges point down"
            + bad, bad.isEmpty() && checked == 32);

      int bottom = layout.getBox(PKG + "DBUtil").y;
      check("DBUtil and DateUtil (no project dependencies) are layer 0, on the bottom row",
            layout.getLayer(PKG + "DBUtil") == 0 && layout.getLayer(PKG + "DateUtil") == 0
            && layout.getBox(PKG + "DateUtil").y == bottom && isLowest(layout, keys, bottom));
      check("Main is on the top layer (" + layout.getLayer(PKG + "Main") + " of "
            + layout.getLayerCount() + ")",
            layout.getLayer(PKG + "Main") == layout.getLayerCount() - 1);
      check("cycle edges: Account->TransactionLog, TransactionLog->Customer, Customer->Account",
            layout.isCycleEdge(PKG + "Account", PKG + "TransactionLog")
            && layout.isCycleEdge(PKG + "TransactionLog", PKG + "Customer")
            && layout.isCycleEdge(PKG + "Customer", PKG + "Account")
            && !layout.isCycleEdge(PKG + "Account", PKG + "DBUtil"));
      check("broken (dashed) edge is Customer->Account",
            layout.isBrokenEdge(PKG + "Customer", PKG + "Account"));
      check("high impact outlined: Account, DBUtil, DateUtil only", countHighImpact(layout, keys) == 3
            && layout.isHighImpact(PKG + "DBUtil") && layout.isHighImpact(PKG + "Account")
            && layout.isHighImpact(PKG + "DateUtil"));
      Rectangle dbBox = layout.getBox(PKG + "DBUtil");
      check("clicking the middle of DBUtil's box selects DBUtil; empty space selects nothing",
            layout.classAt((int) dbBox.getCenterX(), (int) dbBox.getCenterY()).equals(PKG + "DBUtil")
            && layout.classAt(0, 0).isEmpty());

      GraphLayout empty = new GraphLayout(new DirectedGraph<>(), new AList<>());
      check("empty graph: 0 layers, no exception", empty.getLayerCount() == 0);
      return layout;
   } // end testGraphLayout

   private static void testReport(AnalysisResult result)
   {
      System.out.println("\n--- Report export order ---");
      ListInterface<Issue> sorted = ReportExporter.sortForReport(result.getIssues());
      boolean ordered = true;
      for (int i = 2; i <= sorted.getLength(); i++)
      {
         Issue a = sorted.getEntry(i - 1);
         Issue b = sorted.getEntry(i);
         int byFile = a.getFile().compareTo(b.getFile());
         if (byFile > 0)
            ordered = false;
         else if ((byFile == 0) && (a.getSeverity().getWeight() < b.getSeverity().getWeight()))
            ordered = false;
         else if ((byFile == 0) && (a.getSeverity() == b.getSeverity())
                  && (a.getLine() > b.getLine()))
            ordered = false;
      } // end for
      check("sorted by file, then severity (HIGH first), then line; 77 issues",
            ordered && sorted.getLength() == 77);
      String markdown = ReportExporter.toMarkdown("legacy-bank", result.getIssues(),
                                                  result.getScanErrors());
      check("report has a title, a total of 77, and one section per file with issues (10)",
            markdown.startsWith("# LegacyLift report: legacy-bank")
            && markdown.contains("| **Total** | **77** |") && countOccurrences(markdown, "\n## ") == 10);
      check("\"<String>\" in messages is escaped so Markdown does not hide it",
            markdown.contains("List&lt;String&gt;") && !markdown.contains("List<String>"));
   } // end testReport

   private static void testProjectPolish(AnalysisResult result, MigrationPlan plan)
   {
      System.out.println("\n--- Project tab polish ---");
      ProjectPanel panel = new ProjectPanel(file -> { }, file -> { }, () -> { }, () -> { });
      check("before analysis the right pane shows the empty state", !panel.isShowingResults());
      check("titled borders \"Files\" and \"Summary\"", hasTitledBorder(panel, "Files")
            && hasTitledBorder(panel, "Summary"));
      check("empty state text: pipeline line and Open Project... hint",
            hasLabel(panel, "Scan \u2192 Detect \u2192 Map dependencies \u2192 Plan \u2192 Transform")
            && hasLabel(panel, "No project loaded. Click Open Project... and choose a legacy"
                               + " Java project folder."));
      check("default button is \"Open Project...\"",
            panel.getDefaultButton().getText().equals("Open Project..."));
      panel.showStats(new ProjectStats(11, result, plan, 50));
      check("after analysis the right pane shows the results", panel.isShowingResults());

      MainTabs tabs = new MainTabs(new JPanel(), new JPanel(), new JPanel(), new JPanel());
      check("before analysis only the Project tab is enabled", tabs.isEnabledAt(0)
            && !tabs.isEnabledAt(1) && !tabs.isEnabledAt(2) && !tabs.isEnabledAt(3));
      tabs.setProjectLoaded(true);
      check("after analysis Issues, Migration Plan, and Transform are enabled",
            tabs.isEnabledAt(1) && tabs.isEnabledAt(2) && tabs.isEnabledAt(3));
      check("window title is \"LegacyLift: legacy-bank\"",
            LegacyLiftApp.titleFor("legacy-bank").equals("LegacyLift: legacy-bank"));
   } // end testProjectPolish

   private static void testColorsAndRenderers(AnalysisResult result, MigrationPlan plan,
                                              GraphLayout layout)
   {
      System.out.println("\n--- Colors, renderers, and edge styles ---");
      check("label colors: HIGH red, MEDIUM orange, LOW gray, SAFE green, CHECK blue, MANUAL gray",
            UiColors.forLabel("HIGH").equals(UiColors.HIGH)
            && UiColors.forLabel("MEDIUM").equals(UiColors.MEDIUM)
            && UiColors.forLabel("LOW").equals(UiColors.LOW)
            && UiColors.forLabel("SAFE").equals(UiColors.SAFE)
            && UiColors.forLabel("CHECK").equals(UiColors.CHECK)
            && UiColors.forLabel("MANUAL").equals(UiColors.MANUAL)
            && UiColors.forLabel("other").equals(Color.BLACK));
      Color tint = UiColors.tint(UiColors.HIGH);
      check("cell background is a light tint (much lighter than the text color)",
            tint.getRed() > 240 && tint.getGreen() > 220 && tint.getBlue() > 220);

      IssuesPanel issuesPanel = new IssuesPanel();
      issuesPanel.setResult(result, plan, catalog, "legacy-bank");
      JTable table = findAll(issuesPanel, JTable.class).getEntry(1);
      int[] expected = {170, 70, 150, 90, 90};
      boolean widths = true;
      for (int c = 0; c < expected.length; c++)
         widths = widths && (table.getColumnModel().getColumn(c).getPreferredWidth() == expected[c]);
      check("Issues column widths 170/70/150/90/90; Message takes the rest", widths
            && table.getAutoResizeMode() == JTable.AUTO_RESIZE_LAST_COLUMN);
      int highRow = rowWith(table, 3, "HIGH");
      JLabel severityCell = (JLabel) table.prepareRenderer(table.getCellRenderer(highRow, 3),
                                                             highRow, 3);
      check("HIGH cell: bold red text on a light red tint, centered",
            severityCell.getForeground().equals(UiColors.HIGH)
            && severityCell.getBackground().equals(UiColors.tint(UiColors.HIGH))
            && severityCell.getFont().isBold()
            && severityCell.getHorizontalAlignment() == SwingConstants.CENTER);
      int safeRow = rowWith(table, 4, "SAFE");
      JLabel fixCell = (JLabel) table.prepareRenderer(table.getCellRenderer(safeRow, 4), safeRow, 4);
      check("SAFE fix-mode cell: bold green", fixCell.getForeground().equals(UiColors.SAFE)
            && fixCell.getFont().isBold());
      JLabel lineCell = (JLabel) table.prepareRenderer(table.getCellRenderer(0, 1), 0, 1);
      check("Line cell is centered", lineCell.getHorizontalAlignment() == SwingConstants.CENTER);
      JLabel messageCell = (JLabel) table.prepareRenderer(table.getCellRenderer(0, 5), 0, 5);
      check("Message tooltip shows the full message",
            messageCell.getToolTipText().equals(table.getValueAt(0, 5)));
      check("status bar colors HIGH/MEDIUM/LOW counts", hasLabelContaining(issuesPanel,
            UiColors.hex(UiColors.HIGH) + "'><b>HIGH 31")
            && hasLabelContaining(issuesPanel, UiColors.hex(UiColors.MEDIUM) + "'><b>MEDIUM 30")
            && hasLabelContaining(issuesPanel, UiColors.hex(UiColors.LOW) + "'><b>LOW 16"));

      PlanPanel planPanel = new PlanPanel();
      planPanel.setPlan(result, plan, layout);
      JTable tasks = findAll(planPanel, JTable.class).getEntry(1);
      JLabel risk = (JLabel) tasks.prepareRenderer(tasks.getCellRenderer(0, 0), 0, 0);
      JLabel count = (JLabel) tasks.prepareRenderer(tasks.getCellRenderer(0, 3), 0, 3);
      JLabel fix = (JLabel) tasks.prepareRenderer(tasks.getCellRenderer(0, 4), 0, 4);
      check("ranked tasks: Risk and Count centered, Fix mode colored (MANUAL gray, bold)",
            risk.getHorizontalAlignment() == SwingConstants.CENTER
            && count.getHorizontalAlignment() == SwingConstants.CENTER
            && fix.getForeground().equals(UiColors.MANUAL) && fix.getFont().isBold());
      check("ranked tasks: Rule column at least 140 px (DUPLICATE_CODE fits)",
            tasks.getColumnModel().getColumn(2).getMinWidth() >= 140);
      tasks.setRowSelectionInterval(2, 2); // DBUtil HASHTABLE
      check("clicking a ranked task selects its class in the graph (row 3 -> DBUtil)",
            planPanel.getSelectedClass().equals(PKG + "DBUtil"));

      check("legend is a separate bar: the top row of boxes starts at the margin ("
            + GraphLayout.MARGIN + " px)", topBoxY(layout) == GraphLayout.MARGIN
            && findAll(planPanel, LegendPanel.class).getLength() == 1);

      GraphPanel graphPanel = new GraphPanel();
      graphPanel.setGraphLayout(layout);
      check("no selection: Main -> Bank is NORMAL",
            graphPanel.edgeStyle(PKG + "Main", PKG + "Bank") == GraphPanel.EdgeStyle.NORMAL);
      graphPanel.setSelectedClass(PKG + "DBUtil");
      check("DBUtil selected: Account -> DBUtil HIGHLIGHTED, Main -> Bank FADED",
            graphPanel.edgeStyle(PKG + "Account", PKG + "DBUtil") == GraphPanel.EdgeStyle.HIGHLIGHTED
            && graphPanel.edgeStyle(PKG + "Main", PKG + "Bank") == GraphPanel.EdgeStyle.FADED);
      check("cycle edges stay red with any selection (Account -> TransactionLog CYCLE, "
            + "Customer -> Account BROKEN)",
            graphPanel.edgeStyle(PKG + "Account", PKG + "TransactionLog") == GraphPanel.EdgeStyle.CYCLE
            && graphPanel.edgeStyle(PKG + "Customer", PKG + "Account") == GraphPanel.EdgeStyle.BROKEN);
   } // end testColorsAndRenderers

   private static void testSourceView(AnalysisResult result, MigrationPlan plan)
   {
      System.out.println("\n--- Source view ---");
      String code = "public class A {\n    String s = \"if while\"; char c = 'x'; // while\n"
                    + "    int n;\n}\n";
      ListInterface<SourceStyler.Span> spans = SourceStyler.spans(code);
      String found = "";
      for (int s = 1; s <= spans.getLength(); s++)
      {
         SourceStyler.Span span = spans.getEntry(s);
         found = found + ((s > 1) ? " " : "") + ((span.getKind() == SourceStyler.KEYWORD) ? "K:" : "L:")
                 + code.substring(span.getOffset(), span.getOffset() + span.getLength());
      } // end for
      check("syntax spans from our Tokenizer: " + found,
            found.equals("K:public K:class L:\"if while\" K:char L:'x' K:int"));
      check("\"if\"/\"while\" inside a string or comment are not keywords",
            !found.contains("K:if") && !found.contains("K:while"));
      check("offset of line 2, column 2 in \"ab\\ncd\" is 4",
            SourceStyler.offsetOf("ab\ncd", 2, 2) == 4);
      int[] extent = SourceStyler.tokenExtent("x\n  foo(1);", 2);
      check("token to underline: skips leading spaces, covers \"foo\"",
            extent[0] == 4 && extent[1] == 7);
      check("scroll target puts the line one third down: line at 600, view 300 -> 500",
            SourceStyler.scrollTarget(600, 300, 2000) == 500);
      check("scroll target is clamped at the top (0) and bottom (content - view)",
            SourceStyler.scrollTarget(50, 300, 2000) == 0
            && SourceStyler.scrollTarget(1950, 300, 2000) == 1700);

      IssuesPanel panel = new IssuesPanel();
      panel.setResult(result, plan, catalog, "legacy-bank");
      JTable table = findAll(panel, JTable.class).getEntry(1);
      int bank52 = rowWithLocation(table, "Bank.java", "52:9");
      table.setRowSelectionInterval(bank52, bank52);
      check("clicking the gutter dot on line 67 selects Bank.java's issue on line 67",
            panel.selectIssueOnLine(67)
            && table.getValueAt(table.getSelectedRow(), 1).toString().startsWith("67:"));
      check("a line with no issue (line 1) selects nothing", !panel.selectIssueOnLine(1));
      SourceGutter gutter = findAll(panel, SourceGutter.class).getEntry(1);
      check("gutter line positions are consistent: lineAt(lineTop(10)) is 10",
            gutter.lineAt(gutter.lineTop(10)) == 10);
   } // end testSourceView

   private static void testImpactPolish(AnalysisResult result, MigrationPlan plan,
                                        GraphLayout layout)
   {
      System.out.println("\n--- Impact polish ---");
      check("impact colors: level 1 strongest, 2 lighter, 3+ lighter still (and 5 = 3)",
            brightness(UiColors.impactLevel(1)) < brightness(UiColors.impactLevel(2))
            && brightness(UiColors.impactLevel(2)) < brightness(UiColors.impactLevel(3))
            && UiColors.impactLevel(5).equals(UiColors.impactLevel(3)));
      ImpactAnalyzer impact = new ImpactAnalyzer(result.getGraph());
      String dbUtil = PlanPanel.describeImpact(PKG + "DBUtil", impact.impactOf(PKG + "DBUtil"));
      check("status for DBUtil: " + dbUtil, dbUtil.equals("Changing DBUtil affects 8 classes in 2 "
            + "levels. Level 1: Account, Bank, Customer, Main, OldReport, ReportGenerator, "
            + "TransactionLog. Level 2: SavingsAccount."));
      String report = PlanPanel.describeImpact(PKG + "ReportGenerator",
                                               impact.impactOf(PKG + "ReportGenerator"));
      check("singular: " + report,
            report.equals("Changing ReportGenerator affects 1 class in 1 level. Level 1: Main."));
      check("nothing depends on OldReport: \"affects no other classes\"",
            PlanPanel.describeImpact(PKG + "OldReport", impact.impactOf(PKG + "OldReport"))
               .equals("Changing OldReport affects no other classes."));

      PlanPanel planPanel = new PlanPanel();
      planPanel.setPlan(result, plan, layout);
      boolean weight = false;
      ListInterface<JSplitPane> splits = findAll(planPanel, JSplitPane.class);
      for (int s = 1; s <= splits.getLength(); s++)
      {
         JSplitPane split = splits.getEntry(s);
         if (split.getOrientation() == JSplitPane.VERTICAL_SPLIT)
            weight = Math.abs(split.getResizeWeight() - 0.45) < 0.001;
      } // end for
      check("steps / tasks split: vertical, divider at 45%", weight);

      GraphPanel graphPanel = findAll(planPanel, GraphPanel.class).getEntry(1);
      Rectangle box = layout.getBox(PKG + "DBUtil");
      graphPanel.dispatchEvent(new MouseEvent(graphPanel, MouseEvent.MOUSE_CLICKED,
                                              System.currentTimeMillis(), 0,
                                              (int) box.getCenterX(), (int) box.getCenterY(),
                                              2, false));
      LegendPanel legend = findAll(planPanel, LegendPanel.class).getEntry(1);
      check("double-clicking DBUtil runs Show Impact (status, colors, legend with 2 swatches)",
            planPanel.getStatusText().startsWith("Changing DBUtil affects 8 classes in 2 levels.")
            && graphPanel.getImpactSource().equals(PKG + "DBUtil")
            && legend.getLevelSwatchCount() == 2);
   } // end testImpactPolish

   private static void testWhyThisMatters(AnalysisResult result, MigrationPlan plan)
   {
      System.out.println("\n--- \"Why this matters\" panel ---");
      IssuesPanel panel = new IssuesPanel();
      WhyPanel why = findAll(panel, WhyPanel.class).getEntry(1);
      check("before any result: \"" + WhyPanel.PLACEHOLDER + "\"",
            why.getPlainText().equals(WhyPanel.PLACEHOLDER));
      panel.setResult(result, plan, catalog, "legacy-bank");
      check("after setResult, still the placeholder (no row selected)",
            why.getPlainText().equals(WhyPanel.PLACEHOLDER));

      // Every rule id in the sample has a non-empty explanation
      IssueExplainer explainer = new IssueExplainer(catalog, result, plan);
      ListInterface<Issue> issues = result.getIssues();
      ListInterface<String> seen = new AList<>();
      boolean allExplained = true;
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         if (seen.contains(issue.getRuleId()))
            continue;
         seen.add(issue.getRuleId());
         IssueExplainer.Explanation e = explainer.explain(issue);
         boolean ok = catalog.contains(issue.getRuleId())
                      && e.getTitle().startsWith(issue.getRuleId() + ": ")
                      && e.getTitle().length() > issue.getRuleId().length() + 2
                      && !e.getProblem().isEmpty() && !e.getFixModeText().isEmpty();
         if (!ok)
         {
            allExplained = false;
            System.out.println("   missing explanation for " + issue.getRuleId());
         } // end if
      } // end for
      check("all 16 rule ids in the sample (7 rules.csv + 9 built-in) have a title, a"
            + " description, and a fix-mode sentence", allExplained && seen.getLength() == 16);
      boolean builtIns = true;
      for (String id : RuleCatalog.BUILT_IN_IDS)
         builtIns = builtIns && seen.contains(id) && !catalog.isCsvRule(id)
                    && !catalog.getDescription(id).isEmpty();
      check("the 9 built-in rules all occur in the sample and have their own descriptions",
            builtIns);

      IssueExplainer.Explanation vector = explainer.explain(firstIssue(issues, "VECTOR"));
      check("VECTOR title: \"VECTOR: legacy collection\"",
            vector.getTitle().equals("VECTOR: legacy collection"));
      check("VECTOR: description from rules.csv",
            vector.getProblem().startsWith("Vector is a Java 1.0 list"));
      check("VECTOR: suggested change \"Vector -> ArrayList\" with its import",
            vector.getSuggestedChange().equals("Vector -> ArrayList")
            && vector.getRequiredImport().equals("import java.util.ArrayList;"));
      IssueExplainer.Explanation buffer = explainer.explain(firstIssue(issues, "STRINGBUFFER"));
      check("STRINGBUFFER: \"StringBuffer -> StringBuilder\", no import needed",
            buffer.getSuggestedChange().equals("StringBuffer -> StringBuilder")
            && buffer.getRequiredImport().isEmpty());
      IssueExplainer.Explanation date = explainer.explain(firstIssue(issues, "DATE"));
      check("DATE (no replacement in rules.csv): no suggested change",
            date.getSuggestedChange().isEmpty() && date.getRequiredImport().isEmpty());
      IssueExplainer.Explanation raw = explainer.explain(firstIssue(issues, "RAW_TYPE"));
      check("RAW_TYPE (built-in): plain-language description, no suggested change",
            raw.getProblem().contains("List<String>") && raw.getSuggestedChange().isEmpty());
      check("HTML escapes \"<\" so List<String> is shown, not swallowed",
            WhyPanel.toHtml(raw).contains("List&lt;String&gt;"));
      check("fix-mode sentences start with SAFE:, CHECK:, MANUAL:",
            IssueExplainer.describeFixMode(FixMode.SAFE).startsWith("SAFE: ")
            && IssueExplainer.describeFixMode(FixMode.CHECK).startsWith("CHECK: ")
            && IssueExplainer.describeFixMode(FixMode.MANUAL).startsWith("MANUAL: ")
            && buffer.getFixModeText().startsWith("SAFE: ")
            && vector.getFixModeText().startsWith("CHECK: "));
      check("non-CYCLE, non-HIGH_IMPACT issues have no cycle or impact extras",
            vector.getDesignLabel().isEmpty() && vector.getBlockedTasks().isEmpty()
            && vector.getEdgeToRemove().isEmpty() && vector.getDependents().isEmpty()
            && vector.getRiskText().isEmpty());

      // CYCLE: the same blocked tasks for each of the cycle's 3 classes
      String[] blocked = {"Customer: VECTOR x4 (CHECK)", "Customer: INDEX_FOR x1 (MANUAL)",
                          "TransactionLog: STACK x3 (MANUAL)", "TransactionLog: RAW_TYPE x2 (MANUAL)",
                          "TransactionLog: DUPLICATE_CODE x1 (MANUAL)",
                          "TransactionLog: INDEX_FOR x1 (MANUAL)"};
      int cycleIssues = 0;
      boolean sameForAll = true;
      String edge = "";
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         if (!issue.getRuleId().equals("CYCLE"))
            continue;
         cycleIssues++;
         IssueExplainer.Explanation cycle = explainer.explain(issue);
         sameForAll = sameForAll && cycle.getDesignLabel().equals("Design problem, not old code")
                      && cycle.getBlockedTasks().getLength() == blocked.length;
         for (String task : blocked)
            sameForAll = sameForAll && cycle.getBlockedTasks().contains(task);
         edge = cycle.getEdgeToRemove();
      } // end for
      System.out.println("   suggested edge to remove: " + edge);
      check("3 CYCLE issues, each labeled \"Design problem, not old code\" and listing the 6"
            + " blocked tasks of Customer and TransactionLog", cycleIssues == 3 && sameForAll);
      check("suggested edge to remove is the plan's closing edge (Customer -> Account)",
            edge.equals("Customer -> Account")
            && plan.getEdgesToBreak().getEntry(1).equals(PKG + "Customer -> " + PKG + "Account"));
      IssueExplainer.Explanation loop = explainer.explain(firstIssue(issues, "CYCLE"));
      check("loop path: \"Account -> TransactionLog -> Customer -> Account\"",
            loop.getCyclePath().equals("Account -> TransactionLog -> Customer -> Account"));
      ListInterface<String> members = loop.getCycleClasses();
      check("blocked tasks grouped by class in cycle order: Account, TransactionLog, Customer",
            members.getLength() == 3 && members.getEntry(1).equals("Account")
            && members.getEntry(2).equals("TransactionLog") && members.getEntry(3).equals("Customer")
            && loop.getBlockedByClass().getLength() == 3);
      check("Account has no old-code tasks (empty group)",
            loop.getBlockedByClass().getEntry(1).isEmpty());
      ListInterface<String> logTasks = loop.getBlockedByClass().getEntry(2);
      ListInterface<String> customerTasks = loop.getBlockedByClass().getEntry(3);
      System.out.println("   TransactionLog: " + join(logTasks));
      System.out.println("   Customer: " + join(customerTasks));
      check("TransactionLog: 4 tasks, Customer: 2 tasks (VECTOR first)",
            logTasks.getLength() == 4 && customerTasks.getLength() == 2
            && customerTasks.getEntry(1).startsWith("VECTOR x4 (CHECK, risk "));
      check("within each class, tasks are in descending risk order",
            descendingRisk(logTasks) && descendingRisk(customerTasks));
      check("how-to uses the edge's classes: \"How: change Customer so it no longer refers to"
            + " Account directly...\"", loop.getHowText().equals(
            "How: change Customer so it no longer refers to Account directly, for example store"
            + " account IDs instead of Account objects, pass the needed data in as parameters,"
            + " or depend on an interface."));
      check("how-to splits a two-word class name: \"transaction log IDs\"",
            IssueExplainer.howToRemove("Bank", "TransactionLog")
            .contains("store transaction log IDs instead of TransactionLog objects"));
      check("non-CYCLE issues have no path, groups, or how-to",
            vector.getCyclePath().isEmpty() && vector.getCycleClasses().isEmpty()
            && vector.getHowText().isEmpty());
      boolean noStructural = true;
      IssueExplainer.Explanation account = explainer.explain(firstIssue(issues, "CYCLE"));
      for (int position = 1; position <= account.getBlockedTasks().getLength(); position++)
      {
         String task = account.getBlockedTasks().getEntry(position);
         noStructural = noStructural && !task.contains("CYCLE") && !task.contains("HIGH_IMPACT");
      } // end for
      check("blocked tasks never include CYCLE or HIGH_IMPACT", noStructural);

      IssueExplainer.Explanation impact = null;
      int highImpact = 0;
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         if (issue.getRuleId().equals("HIGH_IMPACT"))
         {
            highImpact++;
            if (issue.getFile().endsWith("DBUtil.java"))
               impact = explainer.explain(issue);
         } // end if
      } // end for
      check("3 HIGH_IMPACT issues (DBUtil, Account, DateUtil)", highImpact == 3 && impact != null);
      System.out.println("   " + impact.getTitle() + ": " + impact.getRiskText());
      check("HIGH_IMPACT (DBUtil): lists its 7 dependents and says why changes are risky",
            impact.getDependents().getLength() == 7 && impact.getDependents().contains("Account")
            && impact.getRiskText().startsWith("7 classes use DBUtil directly."));
      Issue madeUp = new Issue("X.java", 1, 1, "MADE_UP", Severity.LOW, FixMode.MANUAL, "Some message");
      IssueExplainer.Explanation unknown = explainer.explain(madeUp);
      check("unknown rule id: title \"MADE_UP: issue\", the issue's message as description",
            unknown.getTitle().equals("MADE_UP: issue") && unknown.getProblem().equals("Some message"));
      check("RuleCatalog: unknown id throws NoSuchElementException; null rules throws"
            + " IllegalArgumentException",
            throwsException(() -> catalog.getShortName("MADE_UP"),
                            java.util.NoSuchElementException.class)
            && throwsException(() -> new RuleCatalog(null), IllegalArgumentException.class));

      // Selecting a row updates the panel
      JTable table = findTable(panel);
      int cycleRow = rowWith(table, 2, "CYCLE");
      table.setRowSelectionInterval(cycleRow, cycleRow);
      String shown = why.getPlainText();
      check("selecting a CYCLE row shows the label, blocked tasks, and edge to remove",
            shown.startsWith("CYCLE: circular dependency")
            && shown.contains("Design problem, not old code")
            && shown.contains("Old code blocked by this cycle")
            && shown.contains("VECTOR x4 (CHECK, risk 10)")
            && shown.contains("STACK x3 (MANUAL, risk 8)")
            && shown.contains("Customer -> Account"));
      check("CYCLE panel: the loop path right under the title",
            shown.startsWith("CYCLE: circular dependency\nAccount -> TransactionLog -> Customer"
                             + " -> Account"));
      check("CYCLE panel: Account's \"no old-code issues\" line, and the how-to",
            shown.contains("Account: no old-code issues; it is in the loop only through its links.")
            && shown.contains("How: change Customer so it no longer refers to Account directly"));
      int vectorRow = rowWith(table, 2, "VECTOR");
      table.setRowSelectionInterval(vectorRow, vectorRow);
      shown = why.getPlainText();
      check("selecting a VECTOR row replaces it: title, suggested change, fix mode",
            shown.startsWith("VECTOR: legacy collection") && shown.contains("Vector -> ArrayList")
            && shown.contains("Fix mode") && !shown.contains("blocked by this cycle"));
   } // end testWhyThisMatters

   private static String join(ListInterface<String> items)
   {
      StringBuilder text = new StringBuilder();
      for (int position = 1; position <= items.getLength(); position++)
         text.append((position > 1) ? "; " : "").append(items.getEntry(position));
      return text.toString();
   } // end join

   // True if every entry's "risk N" is no larger than the one before it.
   private static boolean descendingRisk(ListInterface<String> tasks)
   {
      int previous = Integer.MAX_VALUE;
      for (int position = 1; position <= tasks.getLength(); position++)
      {
         String task = tasks.getEntry(position);
         int risk = Integer.parseInt(task.substring(task.indexOf("risk ") + 5, task.length() - 1));
         if (risk > previous)
            return false;
         previous = risk;
      } // end for
      return true;
   } // end descendingRisk

   private static Issue firstIssue(ListInterface<Issue> issues, String ruleId)
   {
      for (int position = 1; position <= issues.getLength(); position++)
      {
         if (issues.getEntry(position).getRuleId().equals(ruleId))
            return issues.getEntry(position);
      } // end for
      throw new IllegalArgumentException("No " + ruleId + " issue");
   } // end firstIssue

   private static void renderImages(AnalysisResult result, MigrationPlan plan, GraphLayout layout,
                                    File folder) throws IOException
   {
      ProjectPanel emptyProject = new ProjectPanel(file -> { }, file -> { }, () -> { }, () -> { });
      File emptyImage = new File(folder, "project-empty.png");
      System.out.println("\n--- Rendering (headless) ---");
      save(emptyProject, 1300, 500, emptyImage);
      check("empty Project tab painted to " + emptyImage.getPath(), emptyImage.length() > 0);
      GraphPanel graphPanel = new GraphPanel();
      graphPanel.setGraphLayout(layout);
      graphPanel.setSelectedClass(PKG + "DBUtil");
      graphPanel.showImpact(PKG + "DBUtil", new ImpactAnalyzer(result.getGraph())
                                                .impactOf(PKG + "DBUtil"));
      Dimension size = graphPanel.getPreferredSize();
      File graphImage = new File(folder, "graph-impact-DBUtil.png");
      save(graphPanel, size.width, size.height, graphImage);
      check("graph panel painted to " + graphImage.getPath(), graphImage.length() > 0);

      IssuesPanel issuesPanel = new IssuesPanel();
      issuesPanel.setResult(result, plan, catalog, "legacy-bank");
      JTable table = findTable(issuesPanel);
      int bank67 = rowWithLocation(table, "Bank.java", "67:9");
      table.setRowSelectionInterval(bank67, bank67); // Selecting a row loads its file below
      File issuesImage = new File(folder, "issues-tab.png");
      save(issuesPanel, 1200, 800, issuesImage);
      check("Issues tab painted to " + issuesImage.getPath(), issuesImage.length() > 0);

      ProjectPanel projectPanel = new ProjectPanel(file -> { }, file -> { }, () -> { }, () -> { });
      ListInterface<File> files = FileWalker.findJavaFiles(sample);
      projectPanel.setTree(new FileTreeModel(sample, files), new FileIssueIndex(result.getIssues()));
      projectPanel.showStats(new ProjectStats(files.getLength(), result, plan, 87));
      projectPanel.appendLog("Files:        11");
      projectPanel.appendLog("Click a file in the tree to see its issues.");
      File projectImage = new File(folder, "project-tab.png");
      save(projectPanel, 1300, 600, projectImage);
      check("Project tab painted to " + projectImage.getPath(), projectImage.length() > 0);

      PlanPanel planPanel = new PlanPanel();
      planPanel.setPlan(result, plan, layout);
      GraphPanel planGraph = findAll(planPanel, GraphPanel.class).getEntry(1);
      Rectangle dbBox = layout.getBox(PKG + "DBUtil");
      planGraph.dispatchEvent(new MouseEvent(planGraph, MouseEvent.MOUSE_CLICKED,
                                             System.currentTimeMillis(), 0, (int) dbBox.getCenterX(),
                                             (int) dbBox.getCenterY(), 2, false));
      File planImage = new File(folder, "plan-tab.png");
      save(planPanel, 1300, 800, planImage);
      check("Migration Plan tab painted to " + planImage.getPath(), planImage.length() > 0);
   } // end renderImages

   // ---------------------------------------------------------------

   // Every component of a type inside container, in depth-first order.
   private static <T> ListInterface<T> findAll(Component component, Class<T> type)
   {
      ListInterface<T> found = new AList<>();
      collect(component, type, found);
      return found;
   } // end findAll

   private static <T> void collect(Component component, Class<T> type, ListInterface<T> found)
   {
      if (type.isInstance(component))
         found.add(type.cast(component));
      if (component instanceof Container)
      {
         Container container = (Container) component;
         for (int c = 0; c < container.getComponentCount(); c++)
            collect(container.getComponent(c), type, found);
      } // end if
   } // end collect

   private static boolean hasTitledBorder(Component root, String title)
   {
      ListInterface<JComponent> all = findAll(root, JComponent.class);
      for (int c = 1; c <= all.getLength(); c++)
      {
         Border border = all.getEntry(c).getBorder();
         if ((border instanceof TitledBorder) && ((TitledBorder) border).getTitle().equals(title))
            return true;
      } // end for
      return false;
   } // end hasTitledBorder

   private static boolean hasLabel(Component root, String text)
   {
      ListInterface<JLabel> labels = findAll(root, JLabel.class);
      for (int l = 1; l <= labels.getLength(); l++)
      {
         if (text.equals(labels.getEntry(l).getText()))
            return true;
      } // end for
      return false;
   } // end hasLabel

   private static boolean hasLabelContaining(Component root, String part)
   {
      ListInterface<JLabel> labels = findAll(root, JLabel.class);
      for (int l = 1; l <= labels.getLength(); l++)
      {
         String text = labels.getEntry(l).getText();
         if ((text != null) && text.contains(part))
            return true;
      } // end for
      return false;
   } // end hasLabelContaining

   // First row whose cell in column equals value.
   private static int rowWith(JTable table, int column, String value)
   {
      for (int row = 0; row < table.getRowCount(); row++)
      {
         if (value.equals(table.getValueAt(row, column)))
            return row;
      } // end for
      throw new IllegalStateException("No row with " + value);
   } // end rowWith

   // Row for a file name and "line:column".
   private static int rowWithLocation(JTable table, String fileName, String location)
   {
      for (int row = 0; row < table.getRowCount(); row++)
      {
         if (fileName.equals(table.getValueAt(row, 0)) && location.equals(table.getValueAt(row, 1)))
            return row;
      } // end for
      throw new IllegalStateException("No row " + fileName + " " + location);
   } // end rowWithLocation

   private static int topBoxY(GraphLayout layout)
   {
      int top = Integer.MAX_VALUE;
      ListInterface<String> keys = layout.getClassKeys();
      for (int k = 1; k <= keys.getLength(); k++)
         top = Math.min(top, layout.getBox(keys.getEntry(k)).y);
      return top;
   } // end topBoxY

   private static int brightness(Color color)
   {
      return color.getRed() + color.getGreen() + color.getBlue();
   } // end brightness

   private static void save(Component component, int width, int height, File file)
      throws IOException
   {
      component.setSize(width, height);
      layoutAll(component);
      BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = image.createGraphics();
      component.paint(g);
      g.dispose();
      ImageIO.write(image, "png", file);
   } // end save

   private static void layoutAll(Component component)
   {
      if (component instanceof Container)
      {
         Container container = (Container) component;
         container.doLayout();
         for (int c = 0; c < container.getComponentCount(); c++)
            layoutAll(container.getComponent(c));
      } // end if
   } // end layoutAll

   private static JTable findTable(Component component)
   {
      if (component instanceof JTable)
         return (JTable) component;
      if (component instanceof Container)
      {
         Container container = (Container) component;
         for (int c = 0; c < container.getComponentCount(); c++)
         {
            JTable found = findTable(container.getComponent(c));
            if (found != null)
               return found;
         } // end for
      } // end if
      return null;
   } // end findTable

   private static int count(ListInterface<Issue> issues, Severity severity, String ruleId)
   {
      int total = 0;
      for (int i = 1; i <= issues.getLength(); i++)
      {
         Issue issue = issues.getEntry(i);
         if (((severity == null) || (issue.getSeverity() == severity))
             && ((ruleId == null) || issue.getRuleId().equals(ruleId)))
            total++;
      } // end for
      return total;
   } // end count

   private static boolean allShown(IssueTableModel model, Severity severity)
   {
      for (int row = 0; row < model.getRowCount(); row++)
      {
         if (model.getIssueAt(row).getSeverity() != severity)
            return false;
      } // end for
      return true;
   } // end allShown

   private static int countLeaves(FileTreeModel tree, Object node)
   {
      if (tree.isLeaf(node))
         return 1;
      int total = 0;
      for (int c = 0; c < tree.getChildCount(node); c++)
         total = total + countLeaves(tree, tree.getChild(node, c));
      return total;
   } // end countLeaves

   private static boolean indexesConsistent(FileTreeModel tree, Object node)
   {
      for (int c = 0; c < tree.getChildCount(node); c++)
      {
         Object child = tree.getChild(node, c);
         if ((tree.getIndexOfChild(node, child) != c) || !indexesConsistent(tree, child))
            return false;
      } // end for
      return true;
   } // end indexesConsistent

   private static boolean isLowest(GraphLayout layout, ListInterface<String> keys, int y)
   {
      for (int k = 1; k <= keys.getLength(); k++)
      {
         if (layout.getBox(keys.getEntry(k)).y > y)
            return false;
      } // end for
      return true;
   } // end isLowest

   private static int countHighImpact(GraphLayout layout, ListInterface<String> keys)
   {
      int total = 0;
      for (int k = 1; k <= keys.getLength(); k++)
      {
         if (layout.isHighImpact(keys.getEntry(k)))
            total++;
      } // end for
      return total;
   } // end countHighImpact

   private static int countOccurrences(String text, String part)
   {
      int total = 0;
      int index = text.indexOf(part);
      while (index >= 0)
      {
         total++;
         index = text.indexOf(part, index + 1);
      } // end while
      return total;
   } // end countOccurrences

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
} // end GuiModelDemo
