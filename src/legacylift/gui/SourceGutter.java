package legacylift.gui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.IntConsumer;
import javax.swing.JComponent;
import javax.swing.text.JTextComponent;
import legacylift.adt.DictionaryInterface;
import legacylift.analyze.Severity;
import legacylift.ds.HashedDictionary;

/** The line-number gutter beside the source view. Shows each line's number
    and, on lines that have issues, a dot colored by the highest severity.
    Clicking a line with a dot calls back with that line number.
    Lines are a fixed height (the source view uses one monospaced font size),
    so line positions are computed from the font, not from the text layout.
    Original (LegacyLift). */
public final class SourceGutter extends JComponent
{
   private static final long serialVersionUID = 1L;
   private static final int DOT = 8;
   private static final int PAD = 6;

   private final JTextComponent text;
   private transient DictionaryInterface<Integer, Severity> marks; // Line -> severity
   private transient IntConsumer onDotClicked;                     // Never serialized

   /** Creates a gutter for a text component.
       Precondition: textComponent and callback are not null.
       Postcondition: ready. Time complexity: O(1).
       @param textComponent  The source view.
       @param callback       Called with a line number when its dot is clicked.
       @throws IllegalArgumentException  if an argument is null. */
   public SourceGutter(JTextComponent textComponent, IntConsumer callback)
   {
      if ((textComponent == null) || (callback == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      text = textComponent;
      onDotClicked = callback;
      marks = new HashedDictionary<>();
      setBackground(new Color(244, 244, 244));
      setOpaque(true);
      addMouseListener(new MouseAdapter()
      {
         @Override
         public void mouseClicked(MouseEvent event)
         {
            int line = lineAt(event.getY());
            if (marks.contains(line))
               onDotClicked.accept(line);
         } // end mouseClicked
      });
   } // end constructor

   /** Sets which lines get dots, and repaints.
       Precondition: lineSeverities is not null.
       Postcondition: dots shown on those lines. Time complexity: O(1).
       @param lineSeverities  Line number -&gt; highest severity on that line.
       @throws IllegalArgumentException  if lineSeverities is null. */
   public void setMarks(DictionaryInterface<Integer, Severity> lineSeverities)
   {
      if (lineSeverities == null)
         throw new IllegalArgumentException("Marks must not be null.");
      marks = lineSeverities;
      revalidate();
      repaint();
   } // end setMarks

   /** Gets the y position of the top of a line, in the text's coordinates.
       Precondition: line &gt;= 1. Postcondition: unchanged. Time complexity: O(1).
       @param line  A 1-based line number.
       @return  The y position. */
   public int lineTop(int line)
   {
      return text.getInsets().top + (line - 1) * lineHeight();
   } // end lineTop

   /** Gets the line at a y position.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @param y  A y position in the gutter (same as in the text).
       @return  The 1-based line number. */
   public int lineAt(int y)
   {
      return Math.max(1, (y - text.getInsets().top) / lineHeight() + 1);
   } // end lineAt

   /** Gets the gutter's size: wide enough for the largest line number.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The preferred size. */
   @Override
   public Dimension getPreferredSize()
   {
      FontMetrics metrics = getFontMetrics(text.getFont());
      int digits = Math.max(3, String.valueOf(lineCount()).length());
      return new Dimension(PAD + DOT + PAD + digits * metrics.charWidth('0') + PAD,
                           text.getPreferredSize().height);
   } // end getPreferredSize

   /** Paints the visible line numbers and dots.
       Precondition: graphics is not null. Postcondition: unchanged.
       Time complexity: O(visible lines).
       @param graphics  The graphics context. */
   @Override
   protected void paintComponent(Graphics graphics)
   {
      Graphics2D g = (Graphics2D) graphics.create();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      Rectangle clip = g.getClipBounds();
      g.setColor(getBackground());
      g.fillRect(clip.x, clip.y, clip.width, clip.height);
      g.setFont(text.getFont());
      FontMetrics metrics = g.getFontMetrics();
      int height = lineHeight();
      Insets insets = text.getInsets();
      int first = lineAt(clip.y);
      int last = Math.min(lineCount(), lineAt(clip.y + clip.height) + 1);
      for (int line = first; line <= last; line++)
      {
         int top = insets.top + (line - 1) * height;
         Severity severity = marks.getValue(line);
         if (severity != null)
         {
            g.setColor(UiColors.of(severity));
            g.fillOval(PAD, top + (height - DOT) / 2, DOT, DOT);
         } // end if
         String number = String.valueOf(line);
         g.setColor(Color.GRAY);
         g.drawString(number, getWidth() - PAD - metrics.stringWidth(number),
                      top + metrics.getAscent());
      } // end for
      g.dispose();
   } // end paintComponent

   private int lineHeight()
   {
      return Math.max(1, getFontMetrics(text.getFont()).getHeight());
   } // end lineHeight

   private int lineCount()
   {
      return text.getDocument().getDefaultRootElement().getElementCount();
   } // end lineCount
} // end SourceGutter
