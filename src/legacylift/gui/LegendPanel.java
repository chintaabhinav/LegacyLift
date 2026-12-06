package legacylift.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JPanel;

/** The fixed legend bar above the dependency graph (outside its scroll pane,
    so it is never clipped). Row 1: cycle edge, suggested break, high impact.
    Row 2, while impact is shown: the changed class and one swatch per impact
    level present.
    Original (LegacyLift). */
public final class LegendPanel extends JPanel
{
   private static final long serialVersionUID = 1L;
   /** Height of the legend bar in pixels. */
   public static final int HEIGHT = 48;

   private String impactSource;
   private int impactLevels;

   /** Creates the legend with no impact shown.
       Precondition: None. Postcondition: ready. Time complexity: O(1). */
   public LegendPanel()
   {
      impactSource = "";
      impactLevels = 0;
      setBackground(Color.WHITE);
      setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(220, 220, 220)));
      setPreferredSize(new Dimension(400, HEIGHT));
   } // end default constructor

   /** Shows the impact row.
       Precondition: sourceName is not null; levels &gt;= 0.
       Postcondition: row 2 shows the changed class and one swatch per level.
       Time complexity: O(1).
       @param sourceName  Simple name of the changed class.
       @param levels      How many impact levels there are.
       @throws IllegalArgumentException  if sourceName is null or levels &lt; 0. */
   public void setImpact(String sourceName, int levels)
   {
      if ((sourceName == null) || (levels < 0))
         throw new IllegalArgumentException("Invalid impact.");
      impactSource = sourceName;
      impactLevels = levels;
      repaint();
   } // end setImpact

   /** Hides the impact row.
       Precondition: None. Postcondition: only row 1 is shown. Time complexity: O(1). */
   public void clearImpact()
   {
      impactSource = "";
      impactLevels = 0;
      repaint();
   } // end clearImpact

   /** Gets how many level swatches are shown.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The number of impact levels shown; 0 if none. */
   public int getLevelSwatchCount()
   {
      return impactLevels;
   } // end getLevelSwatchCount

   /** Paints the legend.
       Precondition: graphics is not null. Postcondition: unchanged.
       Time complexity: O(levels).
       @param graphics  The graphics context. */
   @Override
   protected void paintComponent(Graphics graphics)
   {
      super.paintComponent(graphics);
      Graphics2D g = (Graphics2D) graphics.create();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                         RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      FontMetrics metrics = g.getFontMetrics();
      int x = 10;
      int y = 18;
      g.setColor(UiColors.CYCLE);
      g.setStroke(new BasicStroke(2.2f));
      g.drawLine(x, y - 4, x + 24, y - 4);
      x = label(g, metrics, "cycle edge", x + 30, y);
      g.setColor(UiColors.CYCLE);
      g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
                                  new float[] {6f, 4f}, 0f));
      g.drawLine(x, y - 4, x + 24, y - 4);
      x = label(g, metrics, "suggested break", x + 30, y);
      g.setColor(UiColors.HIGH_IMPACT);
      g.setStroke(new BasicStroke(3f));
      g.drawRect(x, y - 11, 22, 12);
      label(g, metrics, "high impact (5+ dependents)", x + 30, y);

      if (!impactSource.isEmpty())
      {
         x = 10;
         y = 39;
         g.setColor(UiColors.IMPACT_SOURCE);
         g.fillRect(x, y - 11, 22, 12);
         x = label(g, metrics, "changed: " + impactSource, x + 30, y);
         if (impactLevels == 0)
            label(g, metrics, "(no other class depends on it)", x, y);
         for (int level = 1; level <= impactLevels; level++)
         {
            g.setColor(UiColors.impactLevel(level));
            g.fillRect(x, y - 11, 22, 12);
            x = label(g, metrics, "level " + level, x + 28, y);
         } // end for
      } // end if
      g.dispose();
   } // end paintComponent

   // Draws text and returns the x position after it plus a gap.
   private static int label(Graphics2D g, FontMetrics metrics, String text, int x, int y)
   {
      g.setColor(Color.DARK_GRAY);
      g.drawString(text, x, y);
      return x + metrics.stringWidth(text) + 22;
   } // end label
} // end LegendPanel
