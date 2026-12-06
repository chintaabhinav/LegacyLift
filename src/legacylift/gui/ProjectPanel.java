package legacylift.gui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.border.TitledBorder;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.function.Consumer;
import java.util.prefs.Preferences;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.TreePath;
import legacylift.analyze.Severity;
import legacylift.ds.AList;

/** The Project tab: "Open Project..." (the window's default button), a progress bar, the
    project's file tree on the left (each file shows its issue count and a
    dot for its highest severity), and on the right a row of stat cards,
    "View Issues" and "View Migration Plan" buttons, and a short scan log
    (8 lines), all under the title "Summary".
    Clicking a file opens the Issues tab filtered to that file. The panel
    only hands requests to LegacyLiftApp; it does no analysis.
    The folder chooser remembers the last project folder opened (in
    java.util.prefs.Preferences, which is not a collection) and starts there,
    with that folder selected, so reopening it is one click.
    Original (LegacyLift). */
public final class ProjectPanel extends JPanel
{
   private static final long serialVersionUID = 1L;
   /** Preferences key that stores the last project folder opened. */
   public static final String LAST_FOLDER_KEY = "lastProjectFolder";
   /** Text shown in the right pane before any project is loaded. */
   public static final String EMPTY_TEXT = "No project loaded. Click Open Project... and"
                                           + " choose a legacy Java project folder.";
   /** Height of the scan log in text lines (the stat cards show the counts). */
   public static final int LOG_ROWS = 8;

   private final JButton openButton;
   private final JButton viewIssuesButton;
   private final JButton viewPlanButton;
   private final JProgressBar progress;
   private final JLabel status;
   private final JTree tree;
   private final JTextArea log;
   private final StatCard filesCard;
   private final StatCard classesCard;
   private final StatCard issuesCard;
   private final StatCard cyclesCard;
   private final StatCard tasksCard;
   private final StatCard timeCard;
   private final CardLayout rightCards;
   private final JPanel right;
   private boolean showingResults;
   private transient FileIssueIndex issueIndex; // Never serialized
   private static final String EMPTY_CARD = "empty";
   private static final String RESULTS_CARD = "results";

   /** Creates the tab.
       Precondition: no argument is null.
       Postcondition: ready; the buttons and tree call the given callbacks.
       Time complexity: O(1).
       @param onAnalyze       Called with the folder to analyze.
       @param onFileSelected  Called with a .java file clicked in the tree.
       @param onViewIssues    Called by "View Issues".
       @param onViewPlan      Called by "View Migration Plan".
       @throws IllegalArgumentException  if an argument is null. */
   public ProjectPanel(Consumer<File> onAnalyze, Consumer<File> onFileSelected,
                       Runnable onViewIssues, Runnable onViewPlan)
   {
      super(new BorderLayout());
      if ((onAnalyze == null) || (onFileSelected == null) || (onViewIssues == null)
          || (onViewPlan == null))
         throw new IllegalArgumentException("Callbacks must not be null.");
      openButton = new JButton("Open Project...");
      viewIssuesButton = new JButton("View Issues →");
      viewPlanButton = new JButton("View Migration Plan →");
      viewIssuesButton.setEnabled(false);
      viewPlanButton.setEnabled(false);
      progress = new JProgressBar();
      progress.setVisible(false);
      status = new JLabel("Open a legacy Java project folder.");
      issueIndex = new FileIssueIndex(new AList<>());

      tree = new JTree(new FileTreeModel(new File("."), new AList<>()));
      tree.setRootVisible(false);
      tree.setCellRenderer(new BadgeRenderer());
      tree.setToolTipText("Click a file to see its issues");

      log = new JTextArea(LOG_ROWS, 0); // Short: the cards above show the counts
      log.setEditable(false);
      log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));

      filesCard = new StatCard("Files");
      classesCard = new StatCard("Classes");
      issuesCard = new StatCard("Issues");
      cyclesCard = new StatCard("Cycles");
      tasksCard = new StatCard("Tasks");
      timeCard = new StatCard("Analysis time");
      // The Issues card gets twice the width so its three colored counts fit
      JPanel cards = new JPanel(new GridBagLayout());
      StatCard[] order = {filesCard, classesCard, issuesCard, cyclesCard, tasksCard, timeCard};
      for (int index = 0; index < order.length; index++)
      {
         GridBagConstraints place = new GridBagConstraints();
         place.gridx = index;
         place.fill = GridBagConstraints.BOTH;
         place.weightx = (order[index] == issuesCard) ? 2.0 : 1.0;
         place.insets = new Insets(0, (index == 0) ? 0 : 8, 0, 0);
         cards.add(order[index], place);
      } // end for
      cards.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
      JPanel viewButtons = new JPanel(new FlowLayout(FlowLayout.LEFT));
      viewButtons.add(viewIssuesButton);
      viewButtons.add(viewPlanButton);
      JPanel header = new JPanel(new BorderLayout());
      header.add(cards, BorderLayout.CENTER);
      header.add(viewButtons, BorderLayout.SOUTH);
      JPanel summary = new JPanel(new BorderLayout());
      summary.add(header, BorderLayout.NORTH);
      summary.add(new JScrollPane(log), BorderLayout.CENTER);
      JPanel results = new JPanel(new BorderLayout());
      results.add(summary, BorderLayout.NORTH); // Cards and an 8-line log at the top

      // Right pane: an empty state until the first analysis, then the results
      rightCards = new CardLayout();
      right = new JPanel(rightCards);
      right.add(emptyState(), EMPTY_CARD);
      right.add(results, RESULTS_CARD);
      rightCards.show(right, EMPTY_CARD);
      right.setBorder(new TitledBorder("Summary"));
      showingResults = false;

      JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
      top.add(openButton);
      top.add(progress);
      top.add(status);

      JScrollPane treeScroll = new JScrollPane(tree);
      treeScroll.setBorder(new TitledBorder("Files"));
      JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, treeScroll, right);
      split.setDividerLocation(300);
      add(top, BorderLayout.NORTH);
      add(split, BorderLayout.CENTER);

      openButton.addActionListener(event ->
      {
         Preferences prefs = Preferences.userNodeForPackage(ProjectPanel.class);
         JFileChooser chooser = createChooser(prefs);
         if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
         {
            File folder = chooser.getSelectedFile();
            rememberFolder(prefs, folder);
            onAnalyze.accept(folder);
         } // end if
      });
      viewIssuesButton.addActionListener(event -> onViewIssues.run());
      viewPlanButton.addActionListener(event -> onViewPlan.run());
      tree.addMouseListener(new MouseAdapter()
      {
         @Override
         public void mouseClicked(MouseEvent event)
         {
            TreePath path = tree.getPathForLocation(event.getX(), event.getY());
            if ((path != null) && tree.getModel().isLeaf(path.getLastPathComponent()))
               onFileSelected.accept(((FileTreeModel.Node) path.getLastPathComponent()).getFile());
         } // end mouseClicked
      });
   } // end constructor

   /** Shows or hides the busy state (progress bar, disabled buttons).
       Precondition: message is not null. Postcondition: updated.
       Time complexity: O(1).
       @param busy     True while an analysis runs.
       @param message  Status text. */
   public void setBusy(boolean busy, String message)
   {
      openButton.setEnabled(!busy);
      if (busy)
      {
         viewIssuesButton.setEnabled(false);
         viewPlanButton.setEnabled(false);
      } // end if
      progress.setIndeterminate(busy);
      progress.setVisible(busy);
      status.setText(message);
   } // end setBusy

   /** Fills the stat cards and enables the view buttons.
       Precondition: stats is not null. Postcondition: cards show stats.
       Time complexity: O(1).
       @param stats  The numbers to show.
       @throws IllegalArgumentException  if stats is null. */
   public void showStats(ProjectStats stats)
   {
      if (stats == null)
         throw new IllegalArgumentException("Stats must not be null.");
      filesCard.show(String.valueOf(stats.getFiles()), "Java files", Color.BLACK);
      classesCard.show(String.valueOf(stats.getClasses()),
                       stats.getDependencies() + " dependencies", Color.BLACK);
      issuesCard.show(String.valueOf(stats.getIssues()),
                      "<html>" + colored("HIGH " + stats.getIssues(Severity.HIGH), Severity.HIGH)
                      + " &nbsp;" + colored("MEDIUM " + stats.getIssues(Severity.MEDIUM),
                                            Severity.MEDIUM)
                      + " &nbsp;" + colored("LOW " + stats.getIssues(Severity.LOW), Severity.LOW)
                      + "</html>", Color.BLACK);
      cyclesCard.show(String.valueOf(stats.getCycles()),
                      (stats.getCycles() > 0) ? "break first (step 0)" : "none",
                      (stats.getCycles() > 0) ? UiColors.HIGH : Color.BLACK);
      tasksCard.show(String.valueOf(stats.getTasks()), "ranked by risk", Color.BLACK);
      timeCard.show(stats.getElapsedMillis() + " ms",
                    stats.getScanErrors() + " scan error" + ((stats.getScanErrors() == 1) ? "" : "s"),
                    Color.BLACK);
      viewIssuesButton.setEnabled(true);
      viewPlanButton.setEnabled(true);
      rightCards.show(right, RESULTS_CARD);
      showingResults = true;
   } // end showStats

   /** Sees whether the right pane shows results (true) or the empty state.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  True after the first successful analysis. */
   public boolean isShowingResults()
   {
      return showingResults;
   } // end isShowingResults

   /** Gets the button the window should use as its default button
       ("Open Project...", so Enter opens the folder chooser).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The Open Project... button. */
   public JButton getDefaultButton()
   {
      return openButton;
   } // end getDefaultButton

   /** Creates the folder chooser for "Open Project...". If the last folder
       opened still exists, the chooser starts in its parent with that folder
       selected, so clicking Open reopens it; otherwise it starts in the
       working directory.
       Precondition: prefs is not null.
       Postcondition: prefs is unchanged.
       Time complexity: O(1).
       @param prefs  Where the last folder is stored.
       @return  A chooser for folders only.
       @throws IllegalArgumentException  if prefs is null. */
   public static JFileChooser createChooser(Preferences prefs)
   {
      if (prefs == null)
         throw new IllegalArgumentException("Preferences must not be null.");
      JFileChooser chooser = new JFileChooser(new File("."));
      chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
      chooser.setDialogTitle("Choose a legacy Java project folder");
      String last = prefs.get(LAST_FOLDER_KEY, null);
      if (last != null)
      {
         File folder = new File(last);
         if (folder.isDirectory())
         {
            chooser.setCurrentDirectory(folder.getParentFile());
            chooser.setSelectedFile(folder);
         } // end if
      } // end if
      return chooser;
   } // end createChooser

   /** Stores a folder as the last project folder opened.
       Precondition: arguments are not null.
       Postcondition: prefs holds the folder's absolute path under LAST_FOLDER_KEY.
       Time complexity: O(1).
       @param prefs   Where to store it.
       @param folder  The folder that was opened.
       @throws IllegalArgumentException  if an argument is null. */
   public static void rememberFolder(Preferences prefs, File folder)
   {
      if ((prefs == null) || (folder == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      prefs.put(LAST_FOLDER_KEY, folder.getAbsolutePath());
   } // end rememberFolder

   // The centered message shown before any project is loaded.
   private static JPanel emptyState()
   {
      JLabel pipeline = new JLabel("Scan → Detect → Map dependencies → Plan → Transform");
      pipeline.setFont(pipeline.getFont().deriveFont(Font.BOLD, 18f));
      pipeline.setForeground(new Color(70, 70, 70));
      pipeline.setAlignmentX(Component.CENTER_ALIGNMENT);
      JLabel hint = new JLabel(EMPTY_TEXT);
      hint.setForeground(Color.GRAY);
      hint.setAlignmentX(Component.CENTER_ALIGNMENT);
      JPanel column = new JPanel();
      column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
      column.setOpaque(false);
      column.add(pipeline);
      column.add(Box.createVerticalStrut(12));
      column.add(hint);
      JPanel centered = new JPanel(new GridBagLayout()); // Centers its one child
      centered.setBackground(Color.WHITE);
      centered.add(column);
      return centered;
   } // end emptyState

   /** Adds a line to the scan log.
       Precondition: line is not null. Postcondition: the line is shown.
       Time complexity: O(length of line).
       @param line  The text to add. */
   public void appendLog(String line)
   {
      log.append(line + "\n");
      log.setCaretPosition(log.getDocument().getLength());
   } // end appendLog

   /** Clears the scan log.
       Precondition: None. Postcondition: the log is empty. Time complexity: O(1). */
   public void clearLog()
   {
      log.setText("");
   } // end clearLog

   /** Shows a new file tree with issue badges, every folder expanded.
       Precondition: arguments are not null. Postcondition: the tree shows model.
       Time complexity: O(F) for F tree rows.
       @param model  The file tree model.
       @param index  Issue counts per file, for the badges.
       @throws IllegalArgumentException  if an argument is null. */
   public void setTree(FileTreeModel model, FileIssueIndex index)
   {
      if ((model == null) || (index == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      issueIndex = index;
      tree.setModel(model);
      tree.setRootVisible(true);
      for (int row = 0; row < tree.getRowCount(); row++)
         tree.expandRow(row); // Rows grow as folders open, so this reaches every level
   } // end setTree

   private static String colored(String text, Severity severity)
   {
      return "<font color='" + UiColors.hex(UiColors.of(severity)) + "'>" + text
             + "</font>";
   } // end colored

   // Shows "Name.java (n)" with a severity dot for files that have issues.
   private final class BadgeRenderer extends DefaultTreeCellRenderer
   {
      private static final long serialVersionUID = 1L;

      @Override
      public Component getTreeCellRendererComponent(JTree aTree, Object value, boolean selected,
                                                    boolean expanded, boolean leaf, int row,
                                                    boolean hasFocus)
      {
         super.getTreeCellRendererComponent(aTree, value, selected, expanded, leaf, row,
                                            hasFocus);
         if (leaf && (value instanceof FileTreeModel.Node))
         {
            File file = ((FileTreeModel.Node) value).getFile();
            setText(issueIndex.labelFor(file));
            if (issueIndex.getCount(file) > 0)
               setIcon(UiColors.dot(issueIndex.getHighestSeverity(file)));
         } // end if
         return this;
      } // end getTreeCellRendererComponent
   } // end BadgeRenderer

   // One stat card: a small title, a big value, and a detail line.
   private static final class StatCard extends JPanel
   {
      private static final long serialVersionUID = 1L;
      private final JLabel value;
      private final JLabel detail;

      private StatCard(String title)
      {
         super(new BorderLayout(0, 2));
         setBackground(Color.WHITE);
         setBorder(BorderFactory.createCompoundBorder(
                      BorderFactory.createLineBorder(new Color(210, 210, 210)),
                      BorderFactory.createEmptyBorder(6, 10, 6, 10)));
         JLabel titleLabel = new JLabel(title);
         titleLabel.setForeground(Color.GRAY);
         titleLabel.setFont(titleLabel.getFont().deriveFont(Font.PLAIN, 11f));
         value = new JLabel("—");
         value.setFont(value.getFont().deriveFont(Font.BOLD, 22f));
         detail = new JLabel(" ");
         detail.setFont(detail.getFont().deriveFont(Font.PLAIN, 11f));
         add(titleLabel, BorderLayout.NORTH);
         add(value, BorderLayout.CENTER);
         add(detail, BorderLayout.SOUTH);
      } // end constructor

      private void show(String valueText, String detailText, Color valueColor)
      {
         value.setText(valueText);
         value.setForeground(valueColor);
         detail.setText(detailText);
      } // end show
   } // end StatCard
} // end ProjectPanel
