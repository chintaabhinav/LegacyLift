package legacylift.gui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

/** Cell renderers shared by the Issues and ranked-task tables:
    centered text, colored badges (bold severity or fix-mode color on a
    light tint of it), and a message cell whose tooltip shows the full text.
    Original (LegacyLift). */
public final class TableRenderers
{
   private TableRenderers()
   {
   } // end private constructor (factory methods only)

   /** Creates a renderer that centers its text.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  A new renderer. */
   public static TableCellRenderer centered()
   {
      DefaultTableCellRenderer renderer = new DefaultTableCellRenderer();
      renderer.setHorizontalAlignment(SwingConstants.CENTER);
      return renderer;
   } // end centered

   /** Creates a renderer for severity and fix-mode cells: centered bold text
       in its color (UiColors.forLabel) on a light tint of that color.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  A new renderer. */
   public static TableCellRenderer badge()
   {
      return new BadgeRenderer();
   } // end badge

   /** Creates a renderer whose tooltip is the cell's full text, for long
       messages that do not fit.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  A new renderer. */
   public static TableCellRenderer tooltip()
   {
      return new TooltipRenderer();
   } // end tooltip

   private static final class BadgeRenderer extends DefaultTableCellRenderer
   {
      private static final long serialVersionUID = 1L;

      private BadgeRenderer()
      {
         setHorizontalAlignment(SwingConstants.CENTER);
      } // end constructor

      @Override
      public Component getTableCellRendererComponent(JTable table, Object value,
                                                     boolean isSelected, boolean hasFocus,
                                                     int row, int column)
      {
         super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
         Color color = UiColors.forLabel(String.valueOf(value));
         setFont(getFont().deriveFont(Font.BOLD));
         if (isSelected)
         {
            setForeground(table.getSelectionForeground());
            setBackground(table.getSelectionBackground());
         }
         else
         {
            setForeground(color);
            setBackground(color.equals(Color.BLACK) ? table.getBackground()
                                                   : UiColors.tint(color));
         } // end if
         return this;
      } // end getTableCellRendererComponent
   } // end BadgeRenderer

   private static final class TooltipRenderer extends DefaultTableCellRenderer
   {
      private static final long serialVersionUID = 1L;

      @Override
      public Component getTableCellRendererComponent(JTable table, Object value,
                                                     boolean isSelected, boolean hasFocus,
                                                     int row, int column)
      {
         super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
         setToolTipText(String.valueOf(value));
         return this;
      } // end getTableCellRendererComponent
   } // end TooltipRenderer
} // end TableRenderers
