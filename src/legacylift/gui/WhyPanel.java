package legacylift.gui;

import java.awt.BorderLayout;
import javax.swing.JEditorPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.border.TitledBorder;
import legacylift.adt.ListInterface;

/** The Issues tab's "Why this matters" panel: shows an IssueExplainer
    explanation as formatted text (title, why it is a problem, suggested
    change, fix mode, and the CYCLE or HIGH_IMPACT extras).
    Original (LegacyLift). */
public final class WhyPanel extends JPanel
{
   private static final long serialVersionUID = 1L;
   /** Text shown before any issue is selected. */
   public static final String PLACEHOLDER = "Select an issue to see why it matters.";

   private final JEditorPane text;

   /** Creates the panel showing the placeholder.
       Precondition: None. Postcondition: shows PLACEHOLDER. Time complexity: O(1). */
   public WhyPanel()
   {
      super(new BorderLayout());
      text = new JEditorPane();
      text.setContentType("text/html");
      text.setEditable(false);
      text.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE); // UI font
      JScrollPane scroll = new JScrollPane(text);
      scroll.setBorder(null);
      add(scroll, BorderLayout.CENTER);
      setBorder(new TitledBorder("Why this matters"));
      clear();
   } // end default constructor

   /** Shows the placeholder (no issue selected).
       Precondition: None. Postcondition: shows PLACEHOLDER. Time complexity: O(1). */
   public void clear()
   {
      text.setText("<html><body><p style='color:gray'>" + PLACEHOLDER + "</p></body></html>");
   } // end clear

   /** Shows an explanation.
       Precondition: explanation is not null.
       Postcondition: the panel shows it, scrolled to the top.
       Time complexity: O(length of the explanation).
       @param explanation  The explanation.
       @throws IllegalArgumentException  if explanation is null. */
   public void show(IssueExplainer.Explanation explanation)
   {
      if (explanation == null)
         throw new IllegalArgumentException("Explanation must not be null.");
      text.setText(toHtml(explanation));
      text.setCaretPosition(0);
   } // end show

   /** Gets the panel's text without formatting (for tests).
       Precondition: None. Postcondition: unchanged.
       Time complexity: O(length of the text).
       @return  The plain text. */
   public String getPlainText()
   {
      try
      {
         return text.getDocument().getText(0, text.getDocument().getLength()).trim();
      }
      catch (javax.swing.text.BadLocationException e)
      {
         return ""; // Cannot happen for the whole document
      } // end try
   } // end getPlainText

   /** Formats an explanation as HTML (text is escaped).
       Precondition: explanation is not null. Postcondition: unchanged.
       Time complexity: O(length of the explanation).
       @param explanation  The explanation.
       @return  The HTML page. */
   public static String toHtml(IssueExplainer.Explanation explanation)
   {
      StringBuilder html = new StringBuilder("<html><body style='margin:4px'>");
      html.append("<h3 style='margin-top:0; margin-bottom:2px'>").append(escape(explanation.getTitle())).append("</h3>");
      if (!explanation.getCyclePath().isEmpty())
         html.append("<p style='margin-top:0'><code>").append(escape(explanation.getCyclePath()))
             .append("</code></p>");
      if (!explanation.getDesignLabel().isEmpty())
         html.append("<p>").append(UiColors.boldHtml(escape(explanation.getDesignLabel()),
                                                    UiColors.HIGH_IMPACT)).append("</p>");
      section(html, "Why it's a problem", explanation.getProblem());
      if (!explanation.getSuggestedChange().isEmpty())
      {
         String change = "<code>" + escape(explanation.getSuggestedChange()) + "</code>";
         if (!explanation.getRequiredImport().isEmpty())
            change = change + "<br>Needs <code>" + escape(explanation.getRequiredImport()) + "</code>";
         html.append("<p><b>Suggested change</b><br>").append(change).append("</p>");
      } // end if
      section(html, "Fix mode", explanation.getFixModeText());
      if (!explanation.getDesignLabel().isEmpty())
      {
         html.append("<p><b>Old code blocked by this cycle</b></p>");
         ListInterface<String> classes = explanation.getCycleClasses();
         for (int position = 1; position <= classes.getLength(); position++)
         {
            String name = escape(classes.getEntry(position));
            ListInterface<String> tasks = explanation.getBlockedByClass().getEntry(position);
            if (tasks.isEmpty())
               html.append("<p>").append(name).append(": no old-code issues; it is in the loop"
                                                   + " only through its links.</p>");
            else
               list(html, name, tasks, "");
         } // end for
         if (!explanation.getEdgeToRemove().isEmpty())
            html.append("<p><b>Suggested edge to remove</b><br><code>")
                .append(escape(explanation.getEdgeToRemove()))
                .append("</code><br>Removing this one dependency breaks the cycle.<br>")
                .append(escape(explanation.getHowText())).append("</p>");
      } // end if
      if (!explanation.getRiskText().isEmpty())
      {
         list(html, "Dependents", explanation.getDependents(), "None.");
         section(html, "Why changes here are risky", explanation.getRiskText());
      } // end if
      return html.append("</body></html>").toString();
   } // end toHtml

   private static void section(StringBuilder html, String heading, String body)
   {
      html.append("<p><b>").append(heading).append("</b><br>").append(escape(body)).append("</p>");
   } // end section

   private static void list(StringBuilder html, String heading, ListInterface<String> items,
                            String whenEmpty)
   {
      html.append("<p><b>").append(heading).append("</b></p>");
      if (items.isEmpty())
      {
         html.append("<p>").append(whenEmpty).append("</p>");
         return;
      } // end if
      html.append("<ul style='margin-top:0'>");
      for (int position = 1; position <= items.getLength(); position++)
         html.append("<li>").append(escape(items.getEntry(position))).append("</li>");
      html.append("</ul>");
   } // end list

   private static String escape(String plain)
   {
      return plain.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
   } // end escape
} // end WhyPanel
