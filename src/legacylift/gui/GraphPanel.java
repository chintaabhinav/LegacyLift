package legacylift.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import javax.swing.JPanel;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.ListInterface;
import legacylift.ds.HashedDictionary;

/** Draws the dependency graph from a GraphLayout: classes as boxes in layers
    (no project dependencies at the bottom) and arrows for "uses" edges.
    Edge styles (see edgeStyle): normal edges are thin and light gray; while
    a class is selected, its incoming and outgoing edges are darker and
    thicker and all others fade; cycle edges are always red (the suggested
    break is dashed). High-impact classes are outlined in purple. Impact
    coloring fills dependents by breadth-first level (UiColors.impactLevel).
    Clicking a box selects it ("selectedClass" property change); double-
    clicking asks for its impact ("impactRequested" property change).
    The legend is a separate LegendPanel. All positions come from GraphLayout.
    Original (LegacyLift). */
public final class GraphPanel extends JPanel
{
   private static final long serialVersionUID = 1L;

   /** How an edge is drawn. */
   public enum EdgeStyle
   {
      /** Thin light gray: nothing selected, or a selection elsewhere is not shown. */
      NORMAL,
      /** Darker and thicker: touches the selected class. */
      HIGHLIGHTED,
      /** Very light: a class is selected and this edge does not touch it. */
      FADED,
      /** Red: part of a cycle. */
      CYCLE,
      /** Dashed red: the suggested edge to break in a cycle. */
      BROKEN
   } // end EdgeStyle

   private static final Color BOX_FILL = new Color(250, 250, 250);
   private static final Color NORMAL_EDGE = new Color(190, 190, 190);
   private static final Color FADED_EDGE = new Color(232, 232, 232);
   private static final Color HIGHLIGHTED_EDGE = new Color(60, 60, 60);
   private static final Stroke THIN = new BasicStroke(1f);
   private static final Stroke THICK = new BasicStroke(2.2f);
   private static final Stroke CYCLE_STROKE = new BasicStroke(2.2f);
   private static final Stroke BROKEN_STROKE = new BasicStroke(2.2f, BasicStroke.CAP_BUTT,
                                                  BasicStroke.JOIN_MITER, 10f,
                                                  new float[] {7f, 5f}, 0f);
   private static final Stroke OUTLINE = new BasicStroke(3f);

   private transient GraphLayout layout;                               // Never serialized
   private transient DictionaryInterface<String, Integer> impactLevel; // class -> BFS level
   private String selectedClass;
   private String impactSource;

   /** Creates an empty graph panel.
       Precondition: None. Postcondition: shows a hint until a layout is set.
       Time complexity: O(1). */
   public GraphPanel()
   {
      selectedClass = "";
      impactSource = "";
      impactLevel = new HashedDictionary<>();
      setBackground(Color.WHITE);
      setPreferredSize(new Dimension(600, 400));
      addMouseListener(new MouseAdapter()
      {
         @Override
         public void mouseClicked(MouseEvent event)
         {
            if (layout == null)
               return;
            String key = layout.classAt(event.getX(), event.getY());
            setSelectedClass(key);
            if ((event.getClickCount() == 2) && !key.isEmpty())
               firePropertyChange("impactRequested", null, key);
         } // end mouseClicked
      });
   } // end default constructor

   /** Shows a new graph layout and clears selection and impact coloring.
       Precondition: newLayout is not null.
       Postcondition: the panel is sized to the layout and repainted.
       Time complexity: O(1).
       @param newLayout  The layout to draw.
       @throws IllegalArgumentException  if newLayout is null. */
   public void setGraphLayout(GraphLayout newLayout)
   {
      if (newLayout == null)
         throw new IllegalArgumentException("Layout must not be null.");
      layout = newLayout;
      clearImpact();
      setSelectedClass("");
      setPreferredSize(new Dimension(Math.max(600, layout.getWidth()), layout.getHeight()));
      revalidate();
      repaint();
   } // end setGraphLayout

   /** Gets the selected class.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The selected class key, or "" if none. */
   public String getSelectedClass()
   {
      return selectedClass;
   } // end getSelectedClass

   /** Selects a class (or none) and fires the "selectedClass" property change.
       Precondition: None.
       Postcondition: the class and its edges are highlighted.
       Time complexity: O(1).
       @param classKey  The class key, or "" or null for none. */
   public void setSelectedClass(String classKey)
   {
      String old = selectedClass;
      selectedClass = (classKey == null) ? "" : classKey;
      firePropertyChange("selectedClass", old, selectedClass);
      repaint();
   } // end setSelectedClass

   /** Gets the class whose impact is shown.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  Its key, or "" if no impact is shown. */
   public String getImpactSource()
   {
      return impactSource;
   } // end getImpactSource

   /** Colors the classes affected by a change, by breadth-first level.
       Precondition: source and levels are not null.
       Postcondition: affected classes are colored.
       Time complexity: O(V).
       @param source  The changed class.
       @param levels  The result of ImpactAnalyzer.impactOf(source).
       @throws IllegalArgumentException  if an argument is null. */
   public void showImpact(String source, ListInterface<ListInterface<String>> levels)
   {
      if ((source == null) || (levels == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      impactLevel = new HashedDictionary<>();
      for (int level = 1; level <= levels.getLength(); level++)
      {
         ListInterface<String> classes = levels.getEntry(level);
         for (int c = 1; c <= classes.getLength(); c++)
            impactLevel.add(classes.getEntry(c), level);
      } // end for
      impactSource = source;
      repaint();
   } // end showImpact

   /** Removes impact coloring.
       Precondition: None. Postcondition: no impact colors. Time complexity: O(1). */
   public void clearImpact()
   {
      impactLevel = new HashedDictionary<>();
      impactSource = "";
      repaint();
   } // end clearImpact

   /** Decides how an edge is drawn, given the current selection.
       Precondition: a layout is set; from -&gt; to is an edge.
       Postcondition: unchanged. Time complexity: O(1) average.
       @param from  The dependent class.
       @param to    The class it uses.
       @return  BROKEN or CYCLE for cycle edges (always); otherwise NORMAL with
                no selection, HIGHLIGHTED if the edge touches the selected
                class, or FADED.
       @throws IllegalStateException  if no layout is set. */
   public EdgeStyle edgeStyle(String from, String to)
   {
      if (layout == null)
         throw new IllegalStateException("No graph layout.");
      if (layout.isCycleEdge(from, to))
         return layout.isBrokenEdge(from, to) ? EdgeStyle.BROKEN : EdgeStyle.CYCLE;
      if (selectedClass.isEmpty())
         return EdgeStyle.NORMAL;
      if (from.equals(selectedClass) || to.equals(selectedClass))
         return EdgeStyle.HIGHLIGHTED;
      return EdgeStyle.FADED;
   } // end edgeStyle

   /** Paints the graph.
       Precondition: graphics is not null. Postcondition: unchanged.
       Time complexity: O(V + E).
       @param graphics  The graphics context. */
   @Override
   protected void paintComponent(Graphics graphics)
   {
      super.paintComponent(graphics);
      Graphics2D g = (Graphics2D) graphics.create();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                         RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      if (layout == null)
      {
         g.setColor(Color.GRAY);
         g.drawString("Open a project to see its dependency graph.", 30, 40);
         g.dispose();
         return;
      } // end if
      // Back to front: faded/normal, then highlighted, then cycle edges on top
      drawEdges(g, EdgeStyle.FADED);
      drawEdges(g, EdgeStyle.NORMAL);
      drawEdges(g, EdgeStyle.HIGHLIGHTED);
      drawEdges(g, EdgeStyle.CYCLE);
      drawEdges(g, EdgeStyle.BROKEN);
      drawBoxes(g);
      g.dispose();
   } // end paintComponent

   // Draws every edge of one style.
   private void drawEdges(Graphics2D g, EdgeStyle style)
   {
      switch (style)
      {
         case FADED:
            g.setColor(FADED_EDGE);
            g.setStroke(THIN);
            break;
         case HIGHLIGHTED:
            g.setColor(HIGHLIGHTED_EDGE);
            g.setStroke(THICK);
            break;
         case CYCLE:
            g.setColor(UiColors.CYCLE);
            g.setStroke(CYCLE_STROKE);
            break;
         case BROKEN:
            g.setColor(UiColors.CYCLE);
            g.setStroke(BROKEN_STROKE);
            break;
         default:
            g.setColor(NORMAL_EDGE);
            g.setStroke(THIN);
            break;
      } // end switch
      ListInterface<String> keys = layout.getClassKeys();
      for (int k = 1; k <= keys.getLength(); k++)
      {
         String from = keys.getEntry(k);
         ListInterface<String> uses = layout.getGraph().getNeighbors(from);
         for (int n = 1; n <= uses.getLength(); n++)
         {
            String to = uses.getEntry(n);
            if (edgeStyle(from, to) == style)
               drawArrow(g, layout.getBox(from), layout.getBox(to));
         } // end for
      } // end for
   } // end drawEdges

   private void drawBoxes(Graphics2D g)
   {
      FontMetrics metrics = g.getFontMetrics();
      ListInterface<String> keys = layout.getClassKeys();
      for (int k = 1; k <= keys.getLength(); k++)
      {
         String key = keys.getEntry(k);
         Rectangle box = layout.getBox(key);
         Integer level = impactLevel.getValue(key);
         Color fill = BOX_FILL;
         if (key.equals(impactSource))
            fill = UiColors.IMPACT_SOURCE;
         else if (level != null)
            fill = UiColors.impactLevel(level);
         else if (key.equals(selectedClass))
            fill = UiColors.SELECTED;
         g.setColor(fill);
         g.fillRoundRect(box.x, box.y, box.width, box.height, 10, 10);

         if (layout.isHighImpact(key))
         {
            g.setColor(UiColors.HIGH_IMPACT);
            g.setStroke(OUTLINE);
         }
         else if (key.equals(selectedClass))
         {
            g.setColor(Color.BLUE);
            g.setStroke(new BasicStroke(2f));
         }
         else
         {
            g.setColor(Color.DARK_GRAY);
            g.setStroke(THIN);
         } // end if
         g.drawRoundRect(box.x, box.y, box.width, box.height, 10, 10);

         String name = GraphLayout.simpleName(key);
         g.setColor(Color.BLACK);
         g.drawString(name, box.x + (box.width - metrics.stringWidth(name)) / 2,
                      box.y + (box.height + metrics.getAscent() - metrics.getDescent()) / 2);
      } // end for
   } // end drawBoxes

   // Draws a line between the box borders with an arrowhead at "to".
   private static void drawArrow(Graphics2D g, Rectangle from, Rectangle to)
   {
      Point2D start = borderPoint(from, to.getCenterX(), to.getCenterY());
      Point2D end = borderPoint(to, from.getCenterX(), from.getCenterY());
      g.draw(new Line2D.Double(start, end));

      double angle = Math.atan2(end.getY() - start.getY(), end.getX() - start.getX());
      double size = 9;
      Polygon head = new Polygon();
      head.addPoint((int) Math.round(end.getX()), (int) Math.round(end.getY()));
      head.addPoint((int) Math.round(end.getX() - size * Math.cos(angle - 0.4)),
                    (int) Math.round(end.getY() - size * Math.sin(angle - 0.4)));
      head.addPoint((int) Math.round(end.getX() - size * Math.cos(angle + 0.4)),
                    (int) Math.round(end.getY() - size * Math.sin(angle + 0.4)));
      g.fillPolygon(head);
   } // end drawArrow

   // The point where the line from the box center toward (x, y) leaves the box.
   private static Point2D borderPoint(Rectangle box, double x, double y)
   {
      double centerX = box.getCenterX();
      double centerY = box.getCenterY();
      double dx = x - centerX;
      double dy = y - centerY;
      if ((dx == 0) && (dy == 0))
         return new Point2D.Double(centerX, centerY);
      double scaleX = (dx == 0) ? Double.MAX_VALUE : (box.width / 2.0) / Math.abs(dx);
      double scaleY = (dy == 0) ? Double.MAX_VALUE : (box.height / 2.0) / Math.abs(dy);
      double scale = Math.min(scaleX, scaleY);
      return new Point2D.Double(centerX + dx * scale, centerY + dy * scale);
   } // end borderPoint
} // end GraphPanel
