package legacylift.gui;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.border.TitledBorder;
import javax.swing.table.TableColumnModel;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;
import legacylift.analyze.AnalysisResult;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;
import legacylift.plan.ImpactAnalyzer;
import legacylift.plan.MigrationPlan;
import legacylift.plan.MigrationStep;

/** The Migration Plan tab: on the left a fixed legend bar above the scrolling
    dependency graph; on the right, in a vertical split (about 45% / 55%),
    step 0 and the safe order, and the ranked tasks. Selecting a class (in
    the graph, the step list, or the task table) highlights it; "Show Impact"
    or double-clicking a class colors its dependents by breadth-first level
    (ImpactAnalyzer) and the status line names them per level.
    Original (LegacyLift). */
public final class PlanPanel extends JPanel
{
   private static final long serialVersionUID = 1L;
   private static final double STEP_SHARE = 0.45; // Step list's share of the right split

   private final GraphPanel graphPanel;
   private final LegendPanel legend;
   private final ListModelAdapter<String> stepModel;
   private final JList<String> stepList;
   private final RankedTaskTableModel taskModel;
   private final JTable taskTable;
   private final JSplitPane rightSplit;
   private final JLabel status;
   private transient ListInterface<String> stepKeys;                 // List row -> class key
   private transient DictionaryInterface<String, Integer> rowOfClass; // Class key -> list row
   private transient GraphInterface<String> graph;
   private boolean syncing; // Prevents graph and list from updating each other forever

   /** Creates the tab (empty until setPlan is called).
       Precondition: None. Postcondition: ready. Time complexity: O(1). */
   public PlanPanel()
   {
      super(new BorderLayout());
      graphPanel = new GraphPanel();
      legend = new LegendPanel();
      stepModel = new ListModelAdapter<>();
      stepList = new JList<>(stepModel);
      stepList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
      taskModel = new RankedTaskTableModel();
      taskTable = new JTable(taskModel);
      taskTable.setFillsViewportHeight(true);
      taskTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
      TableColumnModel columns = taskTable.getColumnModel();
      int[] widths = {50, 130, 160, 55, 90};
      for (int column = 0; column < widths.length; column++)
         columns.getColumn(column).setPreferredWidth(widths[column]);
      columns.getColumn(2).setMinWidth(140); // DUPLICATE_CODE fits
      columns.getColumn(0).setCellRenderer(TableRenderers.centered());
      columns.getColumn(3).setCellRenderer(TableRenderers.centered());
      columns.getColumn(4).setCellRenderer(TableRenderers.badge());
      stepKeys = new AList<>();
      rowOfClass = new HashedDictionary<>();
      status = new JLabel("Select a class, then click Show Impact (or double-click it).");

      JButton showImpact = new JButton("Show Impact");
      JButton clearImpact = new JButton("Clear");
      showImpact.addActionListener(event -> showImpact(graphPanel.getSelectedClass()));
      clearImpact.addActionListener(event ->
      {
         graphPanel.clearImpact();
         legend.clearImpact();
         status.setText("Impact coloring cleared.");
      });
      JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
      buttons.add(showImpact);
      buttons.add(clearImpact);

      JScrollPane stepScroll = new JScrollPane(stepList);
      stepScroll.setBorder(new TitledBorder("Step 0 and safe migration order"));
      JScrollPane taskScroll = new JScrollPane(taskTable);
      taskScroll.setBorder(new TitledBorder("Ranked tasks (risk = severity x (1 + dependents))"));
      rightSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, stepScroll, taskScroll);
      rightSplit.setResizeWeight(STEP_SHARE);
      rightSplit.addComponentListener(new ComponentAdapter()
      {
         @Override
         public void componentResized(ComponentEvent event)
         {
            if (rightSplit.getHeight() > 0)
            {
               rightSplit.setDividerLocation(STEP_SHARE); // Once real size is known
               rightSplit.removeComponentListener(this);
            } // end if
         } // end componentResized
      });
      JPanel right = new JPanel(new BorderLayout());
      right.add(buttons, BorderLayout.NORTH);
      right.add(rightSplit, BorderLayout.CENTER);

      JPanel left = new JPanel(new BorderLayout());
      left.add(legend, BorderLayout.NORTH);
      left.add(new JScrollPane(graphPanel), BorderLayout.CENTER);

      JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
      split.setResizeWeight(0.6);
      add(split, BorderLayout.CENTER);
      add(status, BorderLayout.SOUTH);

      stepList.addListSelectionListener(event ->
      {
         if (event.getValueIsAdjusting() || syncing || (stepList.getSelectedIndex() < 0))
            return;
         syncing = true;
         graphPanel.setSelectedClass(stepKeys.getEntry(stepList.getSelectedIndex() + 1));
         syncing = false;
      });
      taskTable.getSelectionModel().addListSelectionListener(event ->
      {
         if (!event.getValueIsAdjusting() && (taskTable.getSelectedRow() >= 0))
            graphPanel.setSelectedClass(taskModel.getTaskAt(taskTable.getSelectedRow())
                                                 .getClassKey());
      });
      graphPanel.addPropertyChangeListener("selectedClass", event ->
      {
         if (syncing)
            return;
         syncing = true;
         Integer row = rowOfClass.getValue(graphPanel.getSelectedClass());
         if (row == null)
            stepList.clearSelection();
         else
            stepList.setSelectedIndex(row);
         syncing = false;
      });
      graphPanel.addPropertyChangeListener("impactRequested",
                                           event -> showImpact((String) event.getNewValue()));
   } // end default constructor

   /** Shows a new plan.
       Precondition: no argument is null.
       Postcondition: graph, steps, and tasks show the new project.
       Time complexity: O(V + T) for V classes and T tasks.
       @param result  The analysis result (for the graph).
       @param plan    The migration plan.
       @param layout  The graph layout.
       @throws IllegalArgumentException  if an argument is null. */
   public void setPlan(AnalysisResult result, MigrationPlan plan, GraphLayout layout)
   {
      if ((result == null) || (plan == null) || (layout == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      graph = result.getGraph();
      graphPanel.setGraphLayout(layout);
      legend.clearImpact();
      taskModel.setTasks(plan.getRankedTasks());

      ListInterface<String> lines = new AList<>();
      stepKeys = new AList<>();
      rowOfClass = new HashedDictionary<>();
      ListInterface<ListInterface<String>> cycles = plan.getCyclesToBreak();
      if (cycles.isEmpty())
         addLine(lines, "Step 0: no circular dependencies to break", "");
      for (int c = 1; c <= cycles.getLength(); c++)
      {
         ListInterface<String> cycle = cycles.getEntry(c);
         String path = "";
         for (int p = 1; p <= cycle.getLength(); p++)
            path = path + GraphLayout.simpleName(cycle.getEntry(p)) + " -> ";
         addLine(lines, "Step 0: break cycle " + path + GraphLayout.simpleName(cycle.getEntry(1)),
                 "");
         addLine(lines, "            suggested: remove "
                        + simpleEdge(plan.getEdgesToBreak().getEntry(c)), "");
      } // end for
      ListInterface<MigrationStep> steps = plan.getSteps();
      for (int s = 1; s <= steps.getLength(); s++)
      {
         MigrationStep step = steps.getEntry(s);
         int count = step.getIssues().getLength();
         rowOfClass.add(step.getClassKey(), lines.getLength());
         addLine(lines, "Step " + step.getNumber() + ": " + GraphLayout.simpleName(step.getClassKey())
                 + "  (" + plural(count, "issue") + ", used by " + step.getInDegree() + ")",
                 step.getClassKey());
      } // end for
      stepModel.setEntries(lines);
      status.setText(plural(steps.getLength(), "class") + ", "
                     + plural(cycles.getLength(), "cycle") + ", "
                     + plural(plan.getRankedTasks().getLength(), "ranked task") + ".");
   } // end setPlan

   /** Gets the selected class.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The selected class key, or "" if none. */
   public String getSelectedClass()
   {
      return graphPanel.getSelectedClass();
   } // end getSelectedClass

   /** Gets the status line text.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The status text. */
   public String getStatusText()
   {
      return status.getText();
   } // end getStatusText

   /** Describes an impact result for the status line, such as
       "Changing DBUtil affects 8 classes in 2 levels. Level 1: Account, ...
       Level 2: SavingsAccount." with correct singular and plural.
       Precondition: arguments are not null.
       Postcondition: unchanged. Time complexity: O(V).
       @param classKey  The changed class.
       @param levels    The result of ImpactAnalyzer.impactOf(classKey).
       @return  The description.
       @throws IllegalArgumentException  if an argument is null. */
   public static String describeImpact(String classKey, ListInterface<ListInterface<String>> levels)
   {
      if ((classKey == null) || (levels == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      String name = GraphLayout.simpleName(classKey);
      int affected = 0;
      for (int level = 1; level <= levels.getLength(); level++)
         affected = affected + levels.getEntry(level).getLength();
      if (affected == 0)
         return "Changing " + name + " affects no other classes.";

      StringBuilder text = new StringBuilder();
      text.append("Changing ").append(name).append(" affects ").append(plural(affected, "class"))
          .append(" in ").append(plural(levels.getLength(), "level")).append('.');
      for (int level = 1; level <= levels.getLength(); level++)
      {
         ListInterface<String> classes = levels.getEntry(level);
         text.append(" Level ").append(level).append(": ");
         for (int c = 1; c <= classes.getLength(); c++)
            text.append((c > 1) ? ", " : "").append(GraphLayout.simpleName(classes.getEntry(c)));
         text.append('.');
      } // end for
      return text.toString();
   } // end describeImpact

   /** Formats a count with a noun, singular or plural: "1 class", "8 classes",
       "2 levels".
       Precondition: noun is not null. Postcondition: unchanged.
       Time complexity: O(length of noun).
       @param count  The count.
       @param noun   The singular noun.
       @return  The phrase. */
   public static String plural(int count, String noun)
   {
      if (count == 1)
         return "1 " + noun;
      String plural = (noun.endsWith("s") || noun.endsWith("x") || noun.endsWith("ch"))
                      ? noun + "es" : noun + "s";
      return count + " " + plural;
   } // end plural

   private void addLine(ListInterface<String> lines, String text, String classKey)
   {
      lines.add(text);
      stepKeys.add(classKey);
   } // end addLine

   // Colors the class's dependents by level and describes them.
   private void showImpact(String classKey)
   {
      if ((graph == null) || (classKey == null) || classKey.isEmpty())
      {
         JOptionPane.showMessageDialog(this, "Select a class in the graph or the list first.",
                                       "Show Impact", JOptionPane.INFORMATION_MESSAGE);
         return;
      } // end if
      graphPanel.setSelectedClass(classKey);
      ListInterface<ListInterface<String>> levels = new ImpactAnalyzer(graph).impactOf(classKey);
      graphPanel.showImpact(classKey, levels);
      legend.setImpact(GraphLayout.simpleName(classKey), levels.getLength());
      status.setText(describeImpact(classKey, levels));
   } // end showImpact

   // "com.x.A -> com.x.B" becomes "A -> B".
   private static String simpleEdge(String edge)
   {
      int arrow = edge.indexOf(" -> ");
      return GraphLayout.simpleName(edge.substring(0, arrow)) + " -> "
             + GraphLayout.simpleName(edge.substring(arrow + 4));
   } // end simpleEdge
} // end PlanPanel
