package legacylift.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Shape;
import java.awt.geom.Rectangle2D;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.JViewport;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableColumnModel;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultCaret;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.DefaultStyledDocument;
import javax.swing.text.Element;
import javax.swing.text.Highlighter;
import javax.swing.text.JTextComponent;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.ListInterface;
import legacylift.analyze.AnalysisResult;
import legacylift.analyze.Issue;
import legacylift.analyze.RuleCatalog;
import legacylift.analyze.Severity;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;
import legacylift.plan.MigrationPlan;
import legacylift.transform.ReportExporter;

/** The Issues tab: a filterable table of issues (IssueTableModel) with
    colored severity and fix-mode cells; below it the selected issue's file,
    syntax-highlighted with our Tokenizer, with a line-number gutter (dots on
    lines that have issues), the issue's line highlighted, its token
    underlined, and the line scrolled to one third down the view; a summary
    of colored counts per severity; and "Export Report..." (ReportExporter).
    To the right of the source view (about 35% of the width), the "Why this
    matters" panel (WhyPanel) explains the selected issue.
    Original (LegacyLift). */
public final class IssuesPanel extends JPanel
{
   private static final long serialVersionUID = 1L;
   private static final String ALL_SEVERITIES = "All severities";
   private static final String ALL_RULES = "All rules";
   private static final int FONT_SIZE = 13;
   private static final Color LINE_HIGHLIGHT = new Color(255, 240, 150);
   private static final double WHY_SPLIT = 0.65; // Source 65%, "Why this matters" 35%

   private final IssueTableModel model;
   private final JTable table;
   private final ComboModelAdapter<String> severityModel;
   private final ComboModelAdapter<String> ruleModel;
   private final JTextField searchField;
   private final JTextPane source;
   private final JScrollPane sourceScroll;
   private final SourceGutter gutter;
   private final JLabel sourceTitle;
   private final JLabel summary;
   private final JButton exportButton;
   private final JLabel fileLabel;
   private final WhyPanel whyPanel;
   private transient IssueExplainer explainer;                      // Never serialized
   private transient AnalysisResult result;                         // Never serialized
   private transient DictionaryInterface<String, String> fileCache; // Path key -> text
   private String shownFileKey; // File currently in the source view ("" if none)
   private String projectName;

   /** Creates the tab (empty until setResult is called).
       Precondition: None. Postcondition: ready. Time complexity: O(1). */
   public IssuesPanel()
   {
      super(new BorderLayout());
      model = new IssueTableModel();
      table = new JTable(model);
      table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
      table.setFillsViewportHeight(true);
      table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN); // Message takes the rest
      TableColumnModel columns = table.getColumnModel();
      int[] widths = {170, 70, 150, 90, 90, 500};
      for (int column = 0; column < widths.length; column++)
         columns.getColumn(column).setPreferredWidth(widths[column]);
      columns.getColumn(1).setCellRenderer(TableRenderers.centered());
      columns.getColumn(3).setCellRenderer(TableRenderers.badge());
      columns.getColumn(4).setCellRenderer(TableRenderers.badge());
      columns.getColumn(5).setCellRenderer(TableRenderers.tooltip());
      fileCache = new HashedDictionary<>();
      shownFileKey = "";
      projectName = "";

      severityModel = new ComboModelAdapter<>();
      ListInterface<String> severities = new AList<>();
      severities.add(ALL_SEVERITIES);
      severities.add("HIGH");
      severities.add("MEDIUM");
      severities.add("LOW");
      severityModel.setEntries(severities);
      severityModel.setSelectedItem(ALL_SEVERITIES);
      JComboBox<String> severityBox = new JComboBox<>(severityModel);
      ruleModel = new ComboModelAdapter<>();
      setRuleChoices(new AList<>());
      JComboBox<String> ruleBox = new JComboBox<>(ruleModel);
      searchField = new JTextField(18);
      exportButton = new JButton("Export Report...");
      exportButton.setEnabled(false);
      fileLabel = new JLabel();
      fileLabel.setForeground(new Color(30, 90, 200));
      fileLabel.setVisible(false);
      JButton clearButton = new JButton("Clear filters");

      JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT));
      filters.add(new JLabel("Severity:"));
      filters.add(severityBox);
      filters.add(new JLabel("Rule:"));
      filters.add(ruleBox);
      filters.add(new JLabel("Search:"));
      filters.add(searchField);
      filters.add(fileLabel);
      filters.add(clearButton);
      filters.add(exportButton);

      source = new NoWrapTextPane();
      source.setEditable(false);
      source.setFont(new Font(Font.MONOSPACED, Font.PLAIN, FONT_SIZE));
      ((DefaultCaret) source.getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
      gutter = new SourceGutter(source, this::selectIssueOnLine);
      sourceScroll = new JScrollPane(source);
      sourceScroll.setRowHeaderView(gutter);
      sourceTitle = new JLabel(" Click an issue to see its file.");
      JPanel sourcePanel = new JPanel(new BorderLayout());
      sourcePanel.add(sourceTitle, BorderLayout.NORTH);
      sourcePanel.add(sourceScroll, BorderLayout.CENTER);

      whyPanel = new WhyPanel();
      JSplitPane sourceAndWhy = new ProportionalSplit(sourcePanel, whyPanel, WHY_SPLIT);

      JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(table),
                                        sourceAndWhy);
      split.setResizeWeight(0.5);
      summary = new JLabel(" No project loaded.");

      add(filters, BorderLayout.NORTH);
      add(split, BorderLayout.CENTER);
      add(summary, BorderLayout.SOUTH);

      clearButton.addActionListener(event -> clearFilters());
      severityBox.addActionListener(event -> applyFilters());
      ruleBox.addActionListener(event -> applyFilters());
      searchField.getDocument().addDocumentListener(new DocumentListener()
      {
         public void insertUpdate(DocumentEvent event)
         {
            applyFilters();
         } // end insertUpdate

         public void removeUpdate(DocumentEvent event)
         {
            applyFilters();
         } // end removeUpdate

         public void changedUpdate(DocumentEvent event)
         {
            applyFilters();
         } // end changedUpdate
      });
      table.getSelectionModel().addListSelectionListener(event ->
      {
         if (!event.getValueIsAdjusting() && (table.getSelectedRow() >= 0))
         {
            Issue issue = model.getIssueAt(table.getSelectedRow());
            showSource(issue);
            if (explainer != null)
               whyPanel.show(explainer.explain(issue));
         } // end if
      });
      exportButton.addActionListener(event -> exportReport());
   } // end default constructor

   /** Shows a new analysis result and resets the filters.
       Precondition: no argument is null.
       Postcondition: the table lists all issues; the "Why this matters"
       panel shows its placeholder until a row is selected.
       Time complexity: O(n log n) for n issues.
       @param newResult  The analysis result.
       @param plan       The migration plan (for CYCLE explanations).
       @param catalog    The rule explanations.
       @param name       The project name (for the report).
       @throws IllegalArgumentException  if an argument is null. */
   public void setResult(AnalysisResult newResult, MigrationPlan plan, RuleCatalog catalog,
                         String name)
   {
      if ((newResult == null) || (plan == null) || (catalog == null) || (name == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      result = newResult;
      explainer = new IssueExplainer(catalog, newResult, plan);
      whyPanel.clear();
      projectName = name;
      fileCache = new HashedDictionary<>();
      shownFileKey = "";
      model.setIssues(result.getIssues());
      setRuleChoices(model.getRuleIds());
      source.setText("");
      gutter.setMarks(new HashedDictionary<>());
      sourceTitle.setText(" Click an issue to see its file.");
      exportButton.setEnabled(true);
      clearFilters();
   } // end setResult

   /** Shows only one file's issues (other filters are reset), as when a
       file is clicked in the Project tab's tree.
       Precondition: file is not null.
       Postcondition: the table lists only that file's issues.
       Time complexity: O(n x p) for n issues and path length p.
       @param file  The file.
       @throws IllegalArgumentException  if file is null. */
   public void showFile(File file)
   {
      if (file == null)
         throw new IllegalArgumentException("File must not be null.");
      resetChoices();
      model.setFileFilter(file.getPath());
      fileLabel.setText("File: " + file.getName());
      fileLabel.setVisible(true);
      applyFilters();
   } // end showFile

   /** Selects the first table row for the file in the source view on a
       given line, as clicking a gutter dot does.
       Precondition: None.
       Postcondition: that row is selected, if it passes the current filters.
       Time complexity: O(n x p) for n shown rows and path length p.
       @param line  A 1-based line number.
       @return  True if a row was selected; false if no shown row matches. */
   public boolean selectIssueOnLine(int line)
   {
      for (int row = 0; row < model.getRowCount(); row++)
      {
         Issue issue = model.getIssueAt(row);
         if ((issue.getLine() == line) && FileIssueIndex.key(issue.getFile()).equals(shownFileKey))
         {
            table.setRowSelectionInterval(row, row);
            table.scrollRectToVisible(table.getCellRect(row, 0, true));
            return true;
         } // end if
      } // end for
      sourceTitle.setText(" Line " + line + " has an issue that the current filters hide.");
      return false;
   } // end selectIssueOnLine

   // Resets every filter, including the file filter.
   private void clearFilters()
   {
      resetChoices();
      model.setFileFilter(null);
      fileLabel.setVisible(false);
      applyFilters();
   } // end clearFilters

   // Resets severity, rule, and search (not the file filter).
   private void resetChoices()
   {
      severityModel.setSelectedItem(ALL_SEVERITIES);
      ruleModel.setSelectedItem(ALL_RULES);
      searchField.setText("");
   } // end resetChoices

   private void setRuleChoices(ListInterface<String> rules)
   {
      ListInterface<String> choices = new AList<>();
      choices.add(ALL_RULES);
      for (int position = 1; position <= rules.getLength(); position++)
         choices.add(rules.getEntry(position));
      ruleModel.setEntries(choices);
      ruleModel.setSelectedItem(ALL_RULES);
   } // end setRuleChoices

   private void applyFilters()
   {
      Object severityChoice = severityModel.getSelectedItem();
      Object ruleChoice = ruleModel.getSelectedItem();
      Severity severity = ((severityChoice == null) || ALL_SEVERITIES.equals(severityChoice))
                          ? null : Severity.valueOf(severityChoice.toString());
      String rule = ((ruleChoice == null) || ALL_RULES.equals(ruleChoice))
                    ? null : ruleChoice.toString();
      model.setFilters(severity, rule, searchField.getText());
      String where = model.hasFileFilter() ? " (" + fileLabel.getText() + ")" : "";
      summary.setText("<html>&nbsp;Showing " + model.getRowCount() + " of "
                      + model.getTotalCount() + " issues" + where + " &nbsp;&nbsp;&nbsp; "
                      + UiColors.boldHtml("HIGH " + model.countShown(Severity.HIGH), UiColors.HIGH)
                      + " &nbsp;&nbsp; " + UiColors.boldHtml("MEDIUM "
                         + model.countShown(Severity.MEDIUM), UiColors.MEDIUM)
                      + " &nbsp;&nbsp; " + UiColors.boldHtml("LOW " + model.countShown(Severity.LOW),
                                                            UiColors.LOW)
                      + "</html>");
   } // end applyFilters

   // Loads the issue's file (styled, with gutter dots), highlights its line,
   // underlines its token, and scrolls the line to one third down the view.
   private void showSource(Issue issue)
   {
      String key = FileIssueIndex.key(issue.getFile());
      String text = fileCache.getValue(key);
      if (text == null)
      {
         try
         {
            text = Files.readString(new File(issue.getFile()).toPath(), StandardCharsets.UTF_8)
                        .replace("\r\n", "\n"); // Offsets then match the Tokenizer's columns
         }
         catch (IOException e)
         {
            source.setText("Cannot read " + issue.getFile() + ": " + e.getMessage());
            shownFileKey = "";
            return;
         } // end try
         fileCache.add(key, text);
      } // end if
      if (!key.equals(shownFileKey))
      {
         source.setStyledDocument(styledDocument(text));
         gutter.setMarks(lineMarks(key));
         shownFileKey = key;
      } // end if
      sourceTitle.setText(" " + issue.getFile() + "  (line " + issue.getLine() + ":"
                          + issue.getColumn() + ", " + issue.getRuleId() + ")");
      highlight(issue, text);
      int line = issue.getLine();
      scrollToLine(line);
      SwingUtilities.invokeLater(() -> scrollToLine(line)); // Again once laid out
   } // end showSource

   // Highlights the issue's line and underlines its token.
   private void highlight(Issue issue, String text)
   {
      Highlighter highlighter = source.getHighlighter();
      highlighter.removeAllHighlights();
      Element root = source.getDocument().getDefaultRootElement();
      int lineIndex = Math.max(0, Math.min(issue.getLine() - 1, root.getElementCount() - 1));
      Element line = root.getElement(lineIndex);
      int[] token = SourceStyler.tokenExtent(text,
                       SourceStyler.offsetOf(text, issue.getLine(), issue.getColumn()));
      try
      {
         highlighter.addHighlight(line.getStartOffset(), line.getEndOffset(),
                                  new DefaultHighlighter.DefaultHighlightPainter(LINE_HIGHLIGHT));
         if (token[1] > token[0])
            highlighter.addHighlight(token[0], token[1],
                                     new UnderlinePainter(UiColors.of(issue.getSeverity())));
         source.setCaretPosition(Math.min(token[0], source.getDocument().getLength()));
      }
      catch (BadLocationException e)
      {
         // Position outside the file (changed since analysis): show without highlight
      } // end try
   } // end highlight

   // Scrolls so the line is about one third of the way down the view.
   private void scrollToLine(int line)
   {
      JViewport viewport = sourceScroll.getViewport();
      int target = SourceStyler.scrollTarget(gutter.lineTop(line),
                                             viewport.getExtentSize().height,
                                             source.getPreferredSize().height);
      viewport.setViewPosition(new Point(viewport.getViewPosition().x, target));
   } // end scrollToLine

   // Builds a document with keywords bold dark blue and literals green.
   private static StyledDocument styledDocument(String text)
   {
      DefaultStyledDocument document = new DefaultStyledDocument();
      SimpleAttributeSet plain = new SimpleAttributeSet();
      StyleConstants.setFontFamily(plain, Font.MONOSPACED);
      StyleConstants.setFontSize(plain, FONT_SIZE);
      SimpleAttributeSet keyword = new SimpleAttributeSet();
      StyleConstants.setBold(keyword, true);
      StyleConstants.setForeground(keyword, UiColors.KEYWORD);
      SimpleAttributeSet literal = new SimpleAttributeSet();
      StyleConstants.setForeground(literal, UiColors.LITERAL);
      try
      {
         document.insertString(0, text, plain);
      }
      catch (BadLocationException e)
      {
         return document; // Cannot happen at offset 0
      } // end try
      ListInterface<SourceStyler.Span> spans = SourceStyler.spans(text);
      for (int position = 1; position <= spans.getLength(); position++)
      {
         SourceStyler.Span span = spans.getEntry(position);
         document.setCharacterAttributes(span.getOffset(), span.getLength(),
                                         (span.getKind() == SourceStyler.KEYWORD) ? keyword
                                                                                  : literal,
                                         false);
      } // end for
      return document;
   } // end styledDocument

   // Line -> highest severity, for every issue in one file (ignoring filters).
   private DictionaryInterface<Integer, Severity> lineMarks(String fileKey)
   {
      DictionaryInterface<Integer, Severity> marks = new HashedDictionary<>();
      ListInterface<Issue> issues = result.getIssues();
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         if (!FileIssueIndex.key(issue.getFile()).equals(fileKey))
            continue;
         Severity current = marks.getValue(issue.getLine());
         if ((current == null) || (issue.getSeverity().getWeight() > current.getWeight()))
            marks.add(issue.getLine(), issue.getSeverity());
      } // end for
      return marks;
   } // end lineMarks

   private void exportReport()
   {
      if (result == null)
         return;
      JFileChooser chooser = new JFileChooser();
      chooser.setSelectedFile(new File(projectName + "-report.md"));
      if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION)
         return;
      File output = chooser.getSelectedFile();
      if (output.exists() && (JOptionPane.showConfirmDialog(this, output.getName()
                              + " exists. Replace it?", "Export Report",
                              JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION))
         return;
      try
      {
         ReportExporter.write(output, projectName, result.getIssues(), result.getScanErrors());
         JOptionPane.showMessageDialog(this, "Report written to\n" + output.getAbsolutePath(),
                                       "Export Report", JOptionPane.INFORMATION_MESSAGE);
      }
      catch (IOException e)
      {
         JOptionPane.showMessageDialog(this, "Could not write the report:\n" + e.getMessage(),
                                       "Export Report", JOptionPane.ERROR_MESSAGE);
      } // end try
   } // end exportReport

   // A side-by-side split whose divider starts at a fraction of the width.
   // It is placed on the first layout with a real width (setDividerLocation
   // with a fraction does nothing before the split has a size).
   private static final class ProportionalSplit extends JSplitPane
   {
      private static final long serialVersionUID = 1L;
      private final double fraction;
      private boolean placed;

      private ProportionalSplit(java.awt.Component left, java.awt.Component right, double share)
      {
         super(JSplitPane.HORIZONTAL_SPLIT, left, right);
         fraction = share;
         setResizeWeight(share); // Extra width later is shared in the same proportion
      } // end constructor

      @Override
      public void doLayout()
      {
         if (!placed && (getWidth() > 0))
         {
            placed = true;
            setDividerLocation((int) (getWidth() * fraction));
         } // end if
         super.doLayout();
      } // end doLayout
   } // end ProportionalSplit

   // A text pane that scrolls sideways instead of wrapping long lines.
   private static final class NoWrapTextPane extends JTextPane
   {
      private static final long serialVersionUID = 1L;

      @Override
      public boolean getScrollableTracksViewportWidth()
      {
         return (getParent() == null)
                || (getUI().getPreferredSize(this).width <= getParent().getSize().width);
      } // end getScrollableTracksViewportWidth
   } // end NoWrapTextPane

   // Draws a thick colored underline under a range of text.
   private static final class UnderlinePainter implements Highlighter.HighlightPainter
   {
      private final Color color;

      private UnderlinePainter(Color underlineColor)
      {
         color = underlineColor;
      } // end constructor

      public void paint(Graphics graphics, int start, int end, Shape bounds, JTextComponent text)
      {
         try
         {
            Rectangle2D first = text.modelToView2D(start);
            Rectangle2D last = text.modelToView2D(end);
            if ((first == null) || (last == null))
               return;
            Graphics2D g = (Graphics2D) graphics.create();
            g.setColor(color);
            g.setStroke(new BasicStroke(2f));
            int y = (int) (first.getY() + first.getHeight()) - 1;
            g.drawLine((int) first.getX(), y, (int) last.getX(), y);
            g.dispose();
         }
         catch (BadLocationException e)
         {
            // Range no longer in the document: draw nothing
         } // end try
      } // end paint
   } // end UnderlinePainter
} // end IssuesPanel
