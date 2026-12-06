package legacylift.gui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.Icon;
import legacylift.analyze.FixMode;
import legacylift.analyze.Severity;

/** Every color the GUI uses, in one place: severities (HIGH red, MEDIUM
    orange, LOW gray), fix modes (SAFE green, CHECK blue, MANUAL gray),
    impact levels (strong orange, lighter, lighter still), and the light
    tints used as cell backgrounds. Also a small dot icon for the file tree
    and source gutter. No state; testable without a screen.
    Original (LegacyLift). */
public final class UiColors
{
   /** HIGH severity: red. */
   public static final Color HIGH = new Color(196, 36, 36);
   /** MEDIUM severity: orange. */
   public static final Color MEDIUM = new Color(205, 105, 0);
   /** LOW severity: gray. */
   public static final Color LOW = new Color(115, 115, 115);
   /** SAFE fix mode: green. */
   public static final Color SAFE = new Color(28, 130, 58);
   /** CHECK fix mode: blue. */
   public static final Color CHECK = new Color(28, 92, 196);
   /** MANUAL fix mode: gray. */
   public static final Color MANUAL = new Color(115, 115, 115);
   /** Cycle edges: red. */
   public static final Color CYCLE = new Color(210, 35, 35);
   /** Outline of high-impact classes: purple (distinct from impact orange). */
   public static final Color HIGH_IMPACT = new Color(128, 56, 168);
   /** Fill of the class whose impact is shown: blue. */
   public static final Color IMPACT_SOURCE = new Color(110, 160, 245);
   /** Fill of the selected class: light blue. */
   public static final Color SELECTED = new Color(205, 225, 255);
   /** Keywords in the source view: dark blue. */
   public static final Color KEYWORD = new Color(20, 40, 140);
   /** String and char literals in the source view: green. */
   public static final Color LITERAL = new Color(20, 120, 40);

   private static final Color[] IMPACT_LEVELS = {
      new Color(240, 128, 28), new Color(248, 182, 112), new Color(252, 222, 182)};

   private UiColors()
   {
   } // end private constructor (constants only)

   /** Gets the color of a severity.
       Precondition: severity is not null. Postcondition: unchanged.
       Time complexity: O(1).
       @param severity  The severity.
       @return  Red, orange, or gray. */
   public static Color of(Severity severity)
   {
      if (severity == Severity.HIGH)
         return HIGH;
      if (severity == Severity.MEDIUM)
         return MEDIUM;
      return LOW;
   } // end of

   /** Gets the color of a fix mode.
       Precondition: fixMode is not null. Postcondition: unchanged.
       Time complexity: O(1).
       @param fixMode  The fix mode.
       @return  Green, blue, or gray. */
   public static Color of(FixMode fixMode)
   {
      if (fixMode == FixMode.SAFE)
         return SAFE;
      if (fixMode == FixMode.CHECK)
         return CHECK;
      return MANUAL;
   } // end of

   /** Gets the color for a table cell's text, such as "HIGH", "SAFE", or a
       Transform status ("Applied" green, "Reverted" red, "Manual review" gray).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @param label  The cell text.
       @return  The matching color, or black for any other text. */
   public static Color forLabel(String label)
   {
      if (label == null)
         return Color.BLACK;
      switch (label)
      {
         case "HIGH":   return HIGH;
         case "MEDIUM": return MEDIUM;
         case "LOW":    return LOW;
         case "SAFE":   return SAFE;
         case "CHECK":  return CHECK;
         case "MANUAL": return MANUAL;
         case "Applied":       return SAFE;   // Transform statuses
         case "Reverted":      return HIGH;
         case "Manual review": return MANUAL;
         default:       return Color.BLACK;
      } // end switch
   } // end forLabel

   /** Gets the fill color for an impact level (1 = direct dependents).
       Precondition: level &gt;= 1. Postcondition: unchanged.
       Time complexity: O(1).
       @param level  The breadth-first level.
       @return  Strong orange for 1, lighter for 2, lighter still for 3+. */
   public static Color impactLevel(int level)
   {
      int index = Math.max(1, Math.min(level, IMPACT_LEVELS.length)) - 1;
      return IMPACT_LEVELS[index];
   } // end impactLevel

   /** Gets a light tint of a color (mostly white), for cell backgrounds.
       Precondition: color is not null. Postcondition: unchanged.
       Time complexity: O(1).
       @param color  The color.
       @return  The tint. */
   public static Color tint(Color color)
   {
      return new Color(255 - (255 - color.getRed()) * 12 / 100,
                       255 - (255 - color.getGreen()) * 12 / 100,
                       255 - (255 - color.getBlue()) * 12 / 100);
   } // end tint

   /** Gets a color as "#rrggbb" for HTML labels.
       Precondition: color is not null. Postcondition: unchanged.
       Time complexity: O(1).
       @param color  The color.
       @return  The hex string. */
   public static String hex(Color color)
   {
      return String.format("#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
   } // end hex

   /** Wraps text in bold HTML of a color (no &lt;html&gt; tag).
       Precondition: arguments are not null. Postcondition: unchanged.
       Time complexity: O(length of text).
       @param text   The text.
       @param color  The color.
       @return  The HTML fragment. */
   public static String boldHtml(String text, Color color)
   {
      return "<font color='" + hex(color) + "'><b>" + text + "</b></font>";
   } // end boldHtml

   /** Creates a dot icon in a severity's color.
       Precondition: severity is not null. Postcondition: unchanged.
       Time complexity: O(1).
       @param severity  The severity.
       @return  A 10 x 10 dot icon. */
   public static Icon dot(Severity severity)
   {
      return new DotIcon(of(severity));
   } // end dot

   // A filled circle.
   private static final class DotIcon implements Icon
   {
      private static final int SIZE = 10;
      private final Color color;

      private DotIcon(Color dotColor)
      {
         color = dotColor;
      } // end constructor

      public void paintIcon(Component component, Graphics graphics, int x, int y)
      {
         Graphics2D g = (Graphics2D) graphics.create();
         g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         g.setColor(color);
         g.fillOval(x, y, SIZE, SIZE);
         g.dispose();
      } // end paintIcon

      public int getIconWidth()
      {
         return SIZE;
      } // end getIconWidth

      public int getIconHeight()
      {
         return SIZE;
      } // end getIconHeight
   } // end DotIcon
} // end UiColors
