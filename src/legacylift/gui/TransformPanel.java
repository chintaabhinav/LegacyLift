package legacylift.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.File;
import java.io.IOException;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.border.TitledBorder;
import javax.swing.table.TableColumnModel;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import legacylift.adt.ListInterface;
import legacylift.analyze.FixMode;
import legacylift.analyze.Rule;
import legacylift.ds.AList;
import legacylift.plan.RankedTask;
import legacylift.transform.FileEdit;
import legacylift.transform.Preview;
import legacylift.transform.TaskStatus;
import legacylift.transform.TransformSession;

/** The Transform tab. Left: the SAFE and CHECK tasks with their status, and
    the selected task's details (such as the compiler error of a revert).
    Right: a side-by-side Before/After view of the task's file with the
    changed lines highlighted (the two views scroll together). Buttons:
    Preview, Apply, Apply All Safe, Undo, Redo, Export Modernized Project.
    Above the diff, a line "File: N lines changed (old -> new)"; below the
    fixes, a line naming the tasks that need manual review. While a CHECK fix
    is compiled, the status bar shows a moving progress bar and every button
    is disabled.
    All work is done by TransformSession on a background thread; this panel
    only shows results. The original project is never modified.
    Original (LegacyLift). */
public final class TransformPanel extends JPanel
{
   private static final long serialVersionUID = 1L;
   private static final Color REMOVED = new Color(255, 225, 225);
   private static final Color ADDED = new Color(220, 245, 220);

   private final TransformTaskTableModel taskModel;
   private final JTable taskTable;
   private final JTextArea details;
   private final JTextArea beforeText;
   private final JTextArea afterText;
   private final JLabel beforeTitle;
   private final JLabel afterTitle;
   private final JLabel status;
   private final JLabel changeSummary;
   private final JTextArea manualSummary; // Wraps: the rule list can be long
   private final JProgressBar progress;
   private final JButton previewButton;
   private final JButton applyButton;
   private final JButton applyAllButton;
   private final JButton undoButton;
   private final JButton redoButton;
   private final JButton exportButton;
   private transient TransformSession session; // Never serialized
   private boolean busy;

   /** Creates the tab (empty until setSession is called).
       Precondition: None. Postcondition: ready. Time complexity: O(1). */
   public TransformPanel()
   {
      super(new BorderLayout());
      taskModel = new TransformTaskTableModel();
      taskTable = new JTable(taskModel);
      taskTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
      taskTable.setFillsViewportHeight(true);
      TableColumnModel columns = taskTable.getColumnModel();
      int[] widths = {120, 120, 50, 75, 110};
      for (int column = 0; column < widths.length; column++)
         columns.getColumn(column).setPreferredWidth(widths[column]);
      columns.getColumn(2).setCellRenderer(TableRenderers.centered());
      columns.getColumn(3).setCellRenderer(TableRenderers.badge());
      columns.getColumn(4).setCellRenderer(TableRenderers.badge());

      details = new JTextArea(5, 30);
      details.setEditable(false);
      details.setLineWrap(true);
      details.setWrapStyleWord(true);
      JScrollPane detailScroll = new JScrollPane(details);
      detailScroll.setBorder(new TitledBorder("Details"));
      JScrollPane taskScroll = new JScrollPane(taskTable);
      taskScroll.setBorder(new TitledBorder("Fixes (SAFE and CHECK)"));
      manualSummary = new JTextArea(" ");
      manualSummary.setEditable(false);
      manualSummary.setLineWrap(true);
      manualSummary.setWrapStyleWord(true);
      manualSummary.setOpaque(false);
      manualSummary.setFont(new JLabel().getFont());
      manualSummary.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 6, 4, 6));
      JPanel below = new JPanel(new BorderLayout());
      below.add(manualSummary, BorderLayout.NORTH);
      below.add(detailScroll, BorderLayout.CENTER);
      JPanel left = new JPanel(new BorderLayout());
      left.add(taskScroll, BorderLayout.CENTER);
      left.add(below, BorderLayout.SOUTH);

      beforeText = codeArea();
      afterText = codeArea();
      beforeTitle = new JLabel(" Before");
      afterTitle = new JLabel(" After");
      JScrollPane beforeScroll = new JScrollPane(beforeText);
      JScrollPane afterScroll = new JScrollPane(afterText);
      afterScroll.getVerticalScrollBar().setModel(beforeScroll.getVerticalScrollBar().getModel());
      JPanel beforePanel = titled(beforeTitle, beforeScroll);
      JPanel afterPanel = titled(afterTitle, afterScroll);
      JSplitPane diff = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, beforePanel, afterPanel);
      diff.setResizeWeight(0.5);
      diff.addComponentListener(new java.awt.event.ComponentAdapter()
      {
         @Override
         public void componentResized(java.awt.event.ComponentEvent event)
         {
            if (diff.getWidth() > 0)
            {
               diff.setDividerLocation(0.5); // Equal halves once the real size is known
               diff.removeComponentListener(this);
            } // end if
         } // end componentResized
      });

      changeSummary = new JLabel(" Select a fix to see its change.");
      changeSummary.setFont(changeSummary.getFont().deriveFont(Font.BOLD));
      changeSummary.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 2, 4, 2));
      JPanel right = new JPanel(new BorderLayout());
      right.add(changeSummary, BorderLayout.NORTH);
      right.add(diff, BorderLayout.CENTER);

      JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
      split.setDividerLocation(500);

      previewButton = new JButton("Preview");
      applyButton = new JButton("Apply");
      applyAllButton = new JButton("Apply All Safe");
      undoButton = new JButton("Undo");
      redoButton = new JButton("Redo");
      exportButton = new JButton("Export Modernized Project...");
      JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
      buttons.add(previewButton);
      buttons.add(applyButton);
      buttons.add(applyAllButton);
      buttons.add(undoButton);
      buttons.add(redoButton);
      buttons.add(exportButton);
      status = new JLabel(" Run an analysis first.");
      progress = new JProgressBar();
      progress.setIndeterminate(true);
      progress.setVisible(false);
      JPanel statusBar = new JPanel(new BorderLayout(8, 0));
      statusBar.add(status, BorderLayout.CENTER);
      statusBar.add(progress, BorderLayout.EAST);

      add(buttons, BorderLayout.NORTH);
      add(split, BorderLayout.CENTER);
      add(statusBar, BorderLayout.SOUTH);

      previewButton.addActionListener(event -> preview());
      applyButton.addActionListener(event -> apply());
      applyAllButton.addActionListener(event -> applyAllSafe());
      undoButton.addActionListener(event -> undoOrRedo(true));
      redoButton.addActionListener(event -> undoOrRedo(false));
      exportButton.addActionListener(event -> export());
      taskTable.getSelectionModel().addListSelectionListener(event ->
      {
         if (!event.getValueIsAdjusting())
            showDetails();
      });
      updateButtons();
   } // end default constructor

   /** Shows a new session (after an analysis).
       Precondition: newSession is not null.
       Postcondition: the task list shows the session's tasks.
       Time complexity: O(1).
       @param newSession  The session.
       @throws IllegalArgumentException  if newSession is null. */
   public void setSession(TransformSession newSession)
   {
      if (newSession == null)
         throw new IllegalArgumentException("Session must not be null.");
      session = newSession;
      taskModel.setSession(session);
      beforeText.setText("");
      afterText.setText("");
      beforeTitle.setText(" Before");
      afterTitle.setText(" After");
      changeSummary.setText(" Select a fix to see its change.");
      manualSummary.setText(manualReviewText(session.getManualTasks()));
      details.setText("Select a fix, then Preview or Apply. Fixes go to a working copy in the "
                      + "temp folder; the original project is never changed.");
      status.setText(" " + session.getFixableTasks().getLength() + " fixes. Compiler: "
                     + (session.isCompilerAvailable() ? "available (CHECK fixes are verified)"
                                                      : "not available (CHECK fixes are manual)"));
      updateButtons();
   } // end setSession

   // ----- Actions (each runs on a background thread) -----

   private void preview()
   {
      RankedTask task = selectedTask();
      if (task == null)
         return;
      Preview[] result = new Preview[1];
      runInBackground("Previewing", false, () -> result[0] = session.preview(task),
                      () -> showPreview(task, result[0], "Preview (not applied)"));
   } // end preview

   private void apply()
   {
      RankedTask task = selectedTask();
      if (task == null)
         return;
      Preview[] change = new Preview[1];
      TaskStatus[] outcome = new TaskStatus[1];
      boolean compiles = (task.getFixMode() == FixMode.CHECK) && session.isCompilerAvailable();
      runInBackground(compiles ? "Compiling working copy" : "Applying", compiles, () ->
      {
         change[0] = session.preview(task);
         outcome[0] = session.apply(task);
      }, () ->
      {
         String label = (outcome[0] == TaskStatus.APPLIED) ? "Applied"
                        : (outcome[0] == TaskStatus.REVERTED) ? "Reverted (the change below was tried)"
                        : outcome[0].getLabel();
         select(task);            // Keep this fix selected
         showPreview(task, change[0], label);
         showDetails();
      });
   } // end apply

   private void applyAllSafe()
   {
      // Remember which SAFE fixes were pending, to find the first one applied
      ListInterface<RankedTask> pending = new AList<>();
      ListInterface<RankedTask> tasks = session.getFixableTasks();
      for (int position = 1; position <= tasks.getLength(); position++)
      {
         RankedTask task = tasks.getEntry(position);
         if ((task.getFixMode() == FixMode.SAFE) && (session.getStatus(task) == TaskStatus.PENDING))
            pending.add(task);
      } // end for
      int[] count = new int[1];
      runInBackground("Applying all SAFE fixes", false, () -> count[0] = session.applyAllSafe(), () ->
      {
         RankedTask first = null;
         for (int position = 1; (first == null) && (position <= pending.getLength()); position++)
         {
            if (session.hasAppliedEdit(pending.getEntry(position)))
               first = pending.getEntry(position);
         } // end for
         if (first != null)
         {
            select(first);
            FileEdit edit = session.getAppliedEdit(first);
            showChange(first, edit.getFile().getName(), edit.getOldText(), edit.getNewText(), "Applied");
         } // end if
         status.setText(" Applied " + PlanPanel.plural(count[0], "SAFE fix")
                        + ((first == null) ? "." : ". Showing the first one."));
      });
   } // end applyAllSafe

   private void undoOrRedo(boolean undo)
   {
      FileEdit[] edit = new FileEdit[1];
      runInBackground(undo ? "Undoing" : "Redoing", false,
                      () -> edit[0] = undo ? session.undo() : session.redo(), () ->
      {
         int row = taskModel.rowOf(edit[0].getTaskKey());
         if (row >= 0)
            taskTable.setRowSelectionInterval(row, row);
         RankedTask task = (row >= 0) ? taskModel.getTaskAt(row) : null;
         showChange(task, edit[0].getFile().getName(), edit[0].getOldText(), edit[0].getNewText(),
                    undo ? "undone" : "redone");
         status.setText(" " + (undo ? "Undid" : "Redid") + " the change to "
                        + edit[0].getFile().getName() + ".");
      });
   } // end undoOrRedo

   private void export()
   {
      JFileChooser chooser = new JFileChooser(new File("."));
      chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
      chooser.setDialogTitle("Choose where to save the modernized project");
      if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION)
         return;
      File parent = chooser.getSelectedFile();
      File[] destination = new File[1];
      runInBackground("Exporting", false, () -> destination[0] = session.exportTo(parent),
                      () -> JOptionPane.showMessageDialog(this, "Modernized project saved to\n"
                                                          + destination[0].getAbsolutePath(),
                                                          "Export", JOptionPane.INFORMATION_MESSAGE));
   } // end export

   // Runs work off the event thread, then done (or an error) on it. While it
   // runs every button is disabled; showProgress adds a moving progress bar
   // (used for the CHECK compile, which takes about a second).
   private void runInBackground(String what, boolean showProgress, IoAction work, Runnable done)
   {
      if ((session == null) || busy)
         return;
      busy = true;
      updateButtons();
      progress.setVisible(showProgress);
      status.setText(" " + what + "...");
      Thread worker = new Thread(() ->
      {
         try
         {
            work.run();
            SwingUtilities.invokeLater(() ->
            {
               busy = false;
               progress.setVisible(false);
               taskModel.refresh();
               done.run();
               updateButtons();
            });
         }
         catch (IOException | RuntimeException e)
         {
            SwingUtilities.invokeLater(() ->
            {
               busy = false;
               progress.setVisible(false);
               taskModel.refresh();
               updateButtons();
               status.setText(" Failed: " + e.getMessage());
               JOptionPane.showMessageDialog(this, what + " failed:\n" + e.getMessage(),
                                             "Transform", JOptionPane.ERROR_MESSAGE);
            });
         } // end try
      }, "transform");
      worker.start();
   } // end runInBackground

   // ----- Display -----

   private void showPreview(RankedTask task, Preview preview, String label)
   {
      showChange(task, preview.getFile().getName(), preview.getBefore(), preview.getAfter(), label);
   } // end showPreview

   // Shows a file's text before and after a change, with the changed lines
   // highlighted, and the summary line above the two views.
   private void showChange(RankedTask task, String name, String before, String after, String label)
   {
      ListInterface<Integer> removed = changedLines(before, after);
      ListInterface<Integer> added = changedLines(after, before);
      beforeTitle.setText(" Before: " + name);
      afterTitle.setText(" After: " + name + "  [" + label + "]");
      show(beforeText, before, removed, REMOVED);
      show(afterText, after, added, ADDED);
      Rule rule = (task == null) ? null : session.getRule(task);
      changeSummary.setText(" " + changeSummaryText(name,
                                                    Math.max(removed.getLength(), added.getLength()),
                                                    (rule == null) ? "" : rule.getTrigger(),
                                                    (rule == null) ? "" : rule.getReplacement()));
      status.setText(" " + name + ": " + label + ".");
   } // end showChange

   /** Builds the line shown above the Before/After views, such as
       "DBUtil.java: 2 lines changed (StringBuffer -> StringBuilder)".
       Precondition: name is not null; changed &gt;= 0.
       Postcondition: unchanged. Time complexity: O(1).
       @param name         The file name.
       @param changed      How many lines changed.
       @param oldName      The name being replaced (empty to leave out the
                           parentheses).
       @param replacement  The new name.
       @return  The summary line. */
   public static String changeSummaryText(String name, int changed, String oldName, String replacement)
   {
      String text = name + ": " + PlanPanel.plural(changed, "line") + " changed";
      if ((oldName != null) && !oldName.isEmpty())
         text = text + " (" + oldName + " -> " + replacement + ")";
      return text;
   } // end changeSummaryText

   /** Builds the line shown below the fixes table, such as "7 tasks need
       manual review (rules: DATE, CALENDAR). See the Migration Plan tab."
       Each rule is named once, in the order the tasks are ranked.
       Precondition: manualTasks is not null. Postcondition: unchanged.
       Time complexity: O(n * r) for n tasks and r distinct rules.
       @param manualTasks  The plan's MANUAL tasks.
       @return  The line, or "No tasks need manual review." if there are none. */
   public static String manualReviewText(ListInterface<RankedTask> manualTasks)
   {
      int count = manualTasks.getLength();
      if (count == 0)
         return "No tasks need manual review.";
      ListInterface<String> rules = new AList<>();
      for (int position = 1; position <= count; position++)
      {
         String rule = manualTasks.getEntry(position).getRuleId();
         if (!rules.contains(rule))
            rules.add(rule);
      } // end for
      StringBuilder names = new StringBuilder();
      for (int position = 1; position <= rules.getLength(); position++)
      {
         if (position > 1)
            names.append(", ");
         names.append(rules.getEntry(position));
      } // end for
      return PlanPanel.plural(count, "task") + ((count == 1) ? " needs" : " need")
             + " manual review (rules: " + names + "). See the Migration Plan tab.";
   } // end manualReviewText

   /** Sees whether a background action (such as a CHECK compile) is running.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  True while busy; every button is then disabled. */
   public boolean isBusy()
   {
      return busy;
   } // end isBusy

   private void showDetails()
   {
      RankedTask task = selectedTask();
      if ((task == null) || (session == null))
         return;
      String reason = session.getReason(task);
      details.setText(GraphLayout.simpleName(task.getClassKey()) + ": " + task.getRuleId() + " x"
                      + task.getOccurrences() + " (" + task.getFixMode() + ")\nStatus: "
                      + session.getStatus(task).getLabel()
                      + (reason.isEmpty() ? "" : "\n" + reason));
      updateButtons();
   } // end showDetails

   // Puts text in a view and highlights whole lines.
   private static void show(JTextArea area, String text, ListInterface<Integer> lines, Color color)
   {
      area.setText(text);
      area.getHighlighter().removeAllHighlights();
      DefaultHighlighter.DefaultHighlightPainter painter =
         new DefaultHighlighter.DefaultHighlightPainter(color);
      int firstLine = Integer.MAX_VALUE;
      for (int position = 1; position <= lines.getLength(); position++)
      {
         int index = lines.getEntry(position) - 1;
         if ((index < 0) || (index >= area.getLineCount()))
            continue;
         try
         {
            area.getHighlighter().addHighlight(area.getLineStartOffset(index),
                                               area.getLineEndOffset(index), painter);
            firstLine = Math.min(firstLine, index);
         }
         catch (BadLocationException e)
         {
            // Line outside the text: skip
         } // end try
      } // end for
      if (firstLine != Integer.MAX_VALUE)
      {
         try
         {
            area.setCaretPosition(area.getLineStartOffset(Math.max(0, firstLine - 5)));
         }
         catch (BadLocationException e)
         {
            area.setCaretPosition(0);
         } // end try
      } // end if
   } // end show

   // Lines (1-based) of first that differ from second: line by line when both
   // have the same number of lines, otherwise the region between their common
   // first and last lines.
   private static ListInterface<Integer> changedLines(String first, String second)
   {
      String[] a = first.split("\n", -1);
      String[] b = second.split("\n", -1);
      ListInterface<Integer> changed = new AList<>();
      if (a.length == b.length)
      {
         for (int index = 0; index < a.length; index++)
         {
            if (!a[index].equals(b[index]))
               changed.add(index + 1);
         } // end for
         return changed;
      } // end if
      int prefix = 0;
      while ((prefix < a.length) && (prefix < b.length) && a[prefix].equals(b[prefix]))
         prefix++;
      int suffix = 0;
      while ((suffix < a.length - prefix) && (suffix < b.length - prefix)
             && a[a.length - 1 - suffix].equals(b[b.length - 1 - suffix]))
         suffix++;
      for (int index = prefix; index < a.length - suffix; index++)
         changed.add(index + 1);
      return changed;
   } // end changedLines

   // Selects a task's row (this also shows its details)
   private void select(RankedTask task)
   {
      int row = taskModel.rowOf(task.getClassKey() + "|" + task.getRuleId());
      if (row >= 0)
      {
         taskTable.setRowSelectionInterval(row, row);
         taskTable.scrollRectToVisible(taskTable.getCellRect(row, 0, true));
      } // end if
   } // end select

   private RankedTask selectedTask()
   {
      int row = taskTable.getSelectedRow();
      return (row < 0) ? null : taskModel.getTaskAt(row);
   } // end selectedTask

   private void updateButtons()
   {
      boolean ready = (session != null) && !busy;
      boolean selected = ready && (selectedTask() != null);
      previewButton.setEnabled(selected);
      applyButton.setEnabled(selected && (session.getStatus(selectedTask()) != TaskStatus.APPLIED)
                             && (session.getStatus(selectedTask()) != TaskStatus.MANUAL));
      applyAllButton.setEnabled(ready);
      undoButton.setEnabled(ready && session.canUndo());
      redoButton.setEnabled(ready && session.canRedo());
      exportButton.setEnabled(ready);
   } // end updateButtons

   private static JTextArea codeArea()
   {
      JTextArea area = new JTextArea();
      area.setEditable(false);
      area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
      return area;
   } // end codeArea

   private static JPanel titled(JLabel title, JScrollPane scroll)
   {
      JPanel panel = new JPanel(new BorderLayout());
      panel.add(title, BorderLayout.NORTH);
      panel.add(scroll, BorderLayout.CENTER);
      return panel;
   } // end titled

   // Work that may throw IOException (run on the background thread).
   private interface IoAction
   {
      void run() throws IOException;
   } // end IoAction
} // end TransformPanel
