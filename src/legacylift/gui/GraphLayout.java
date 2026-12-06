package legacylift.gui;

import java.awt.Rectangle;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;
import legacylift.analyze.AnalysisConfig;
import legacylift.analyze.CycleFinder;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;

/** Computes where to draw each class of the dependency graph (no drawing
    here, so it can be tested without a screen).
    Layers: using CycleFinder's acyclic copy, a class with no project
    dependencies is in layer 0; otherwise its layer is 1 + the highest
    layer of the classes it uses. Classes are visited in migration order
    (dependencies first), so each class's dependencies already have layers.
    Layer 0 is drawn at the bottom, so every edge except a broken cycle edge
    points downward. Each layer is a centered row of equal-width boxes.
    Also records which edges are part of a cycle (drawn red) and which
    classes are high impact (outlined).
    Original (LegacyLift). */
public class GraphLayout
{
   /** Box height in pixels. */
   public static final int BOX_HEIGHT = 32;
   /** Horizontal gap between boxes in a row. */
   public static final int H_GAP = 28;
   /** Vertical gap between rows. */
   public static final int V_GAP = 56;
   /** Space around the drawing (the legend is a separate LegendPanel). */
   public static final int MARGIN = 30;

   private final GraphInterface<String> graph;
   private final ListInterface<String> classKeys;
   private final CycleFinder finder;
   private final DictionaryInterface<String, Integer> layerOf;
   private final DictionaryInterface<String, Rectangle> boxOf;
   private final DictionaryInterface<String, Boolean> cycleEdges; // "from->to"
   private int layerCount;
   private int boxWidth;
   private int width;
   private int height;

   /** Lays out a graph.
       Precondition: arguments are not null; classKeys lists every vertex.
       Postcondition: every class has a layer and a box.
       Time complexity: O(K x (V + E)) for K cycles (CycleFinder), then O(V + E).
       @param graph      The dependency graph (A -&gt; B means A uses B).
       @param classKeys  Every vertex, in the order to place them in a row.
       @throws IllegalArgumentException  if an argument is null. */
   public GraphLayout(GraphInterface<String> graph, ListInterface<String> classKeys)
   {
      if ((graph == null) || (classKeys == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      this.graph = graph;
      this.classKeys = classKeys;
      finder = new CycleFinder(graph, classKeys);
      layerOf = new HashedDictionary<>();
      boxOf = new HashedDictionary<>();
      cycleEdges = new HashedDictionary<>();
      assignLayers();
      placeBoxes();
      recordCycleEdges();
   } // end constructor

   /** Gets the box of a class.
       Precondition: classKey is a vertex. Postcondition: unchanged.
       Time complexity: O(1) average.
       @param classKey  A class key.
       @return  A copy of its box.
       @throws java.util.NoSuchElementException  if classKey is not a vertex. */
   public Rectangle getBox(String classKey)
   {
      Rectangle box = boxOf.getValue(classKey);
      if (box == null)
         throw new java.util.NoSuchElementException("Not in layout: " + classKey);
      return new Rectangle(box);
   } // end getBox

   /** Gets the layer of a class (0 = bottom row, no project dependencies).
       Precondition: classKey is a vertex. Postcondition: unchanged.
       Time complexity: O(1) average.
       @param classKey  A class key.
       @return  The layer.
       @throws java.util.NoSuchElementException  if classKey is not a vertex. */
   public int getLayer(String classKey)
   {
      Integer layer = layerOf.getValue(classKey);
      if (layer == null)
         throw new java.util.NoSuchElementException("Not in layout: " + classKey);
      return layer;
   } // end getLayer

   /** Finds the class whose box contains a point.
       Precondition: None. Postcondition: unchanged.
       Time complexity: O(V).
       @param x  The x coordinate.
       @param y  The y coordinate.
       @return  The class key, or "" if the point is in no box. */
   public String classAt(int x, int y)
   {
      for (int position = 1; position <= classKeys.getLength(); position++)
      {
         String key = classKeys.getEntry(position);
         if (boxOf.getValue(key).contains(x, y))
            return key;
      } // end for
      return "";
   } // end classAt

   /** Sees whether an edge is part of a cycle found by CycleFinder.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1) average.
       @param from  The dependent class.
       @param to    The class it uses.
       @return  True if from -&gt; to is a cycle edge. */
   public boolean isCycleEdge(String from, String to)
   {
      return cycleEdges.contains(from + "->" + to);
   } // end isCycleEdge

   /** Sees whether an edge was left out to compute layers (the suggested
       edge to break in each cycle).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1) average.
       @param from  The dependent class.
       @param to    The class it uses.
       @return  True if from -&gt; to is a broken cycle edge. */
   public boolean isBrokenEdge(String from, String to)
   {
      return finder.isBrokenEdge(from, to);
   } // end isBrokenEdge

   /** Sees whether a class is high impact (in-degree at least
       AnalysisConfig.HIGH_IMPACT_IN_DEGREE).
       Precondition: classKey is a vertex. Postcondition: unchanged.
       Time complexity: O(1) average.
       @param classKey  A class key.
       @return  True if many classes depend on it. */
   public boolean isHighImpact(String classKey)
   {
      return graph.getInDegree(classKey) >= AnalysisConfig.HIGH_IMPACT_IN_DEGREE;
   } // end isHighImpact

   /** Gets the graph being laid out.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The graph. */
   public GraphInterface<String> getGraph()
   {
      return graph;
   } // end getGraph

   /** Gets every class key, in placement order.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The class keys. */
   public ListInterface<String> getClassKeys()
   {
      return classKeys;
   } // end getClassKeys

   /** Gets the number of layers (rows).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The layer count; 0 for an empty graph. */
   public int getLayerCount()
   {
      return layerCount;
   } // end getLayerCount

   /** Gets the drawing width in pixels.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The width. */
   public int getWidth()
   {
      return width;
   } // end getWidth

   /** Gets the drawing height in pixels.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The height. */
   public int getHeight()
   {
      return height;
   } // end getHeight

   /** Gets the part of a key after the last dot, such as "DBUtil".
       Precondition: key is not null. Postcondition: unchanged.
       Time complexity: O(length of key).
       @param key  A class key such as "com.legacybank.DBUtil".
       @return  The simple class name. */
   public static String simpleName(String key)
   {
      return key.substring(key.lastIndexOf('.') + 1);
   } // end simpleName

   // Layer = 0 with no dependencies, else 1 + highest dependency layer.
   private void assignLayers()
   {
      GraphInterface<String> acyclic = finder.getAcyclicGraph();
      ListInterface<String> order = acyclic.getMigrationOrder(); // Dependencies first
      layerCount = 0;
      for (int position = 1; position <= order.getLength(); position++)
      {
         String key = order.getEntry(position);
         int layer = 0;
         ListInterface<String> uses = acyclic.getNeighbors(key);
         for (int n = 1; n <= uses.getLength(); n++)
            layer = Math.max(layer, layerOf.getValue(uses.getEntry(n)) + 1);
         layerOf.add(key, layer);
         layerCount = Math.max(layerCount, layer + 1);
      } // end for
   } // end assignLayers

   // One centered row per layer, layer 0 at the bottom.
   private void placeBoxes()
   {
      int longestName = 0;
      for (int position = 1; position <= classKeys.getLength(); position++)
         longestName = Math.max(longestName, simpleName(classKeys.getEntry(position)).length());
      boxWidth = Math.max(90, longestName * 8 + 24);

      ListInterface<ListInterface<String>> rows = new AList<>();
      for (int layer = 0; layer < layerCount; layer++)
         rows.add(new AList<>());
      int widestRow = 0;
      for (int position = 1; position <= classKeys.getLength(); position++)
      {
         String key = classKeys.getEntry(position);
         ListInterface<String> row = rows.getEntry(layerOf.getValue(key) + 1);
         row.add(key);
         widestRow = Math.max(widestRow, row.getLength());
      } // end for

      width = 2 * MARGIN + widestRow * boxWidth + Math.max(0, widestRow - 1) * H_GAP;
      height = 2 * MARGIN + layerCount * BOX_HEIGHT
               + Math.max(0, layerCount - 1) * V_GAP;
      for (int layer = 0; layer < layerCount; layer++)
      {
         ListInterface<String> row = rows.getEntry(layer + 1);
         int rowWidth = row.getLength() * boxWidth + Math.max(0, row.getLength() - 1) * H_GAP;
         int x = (width - rowWidth) / 2;
         int y = MARGIN + (layerCount - 1 - layer) * (BOX_HEIGHT + V_GAP);
         for (int position = 1; position <= row.getLength(); position++)
         {
            boxOf.add(row.getEntry(position), new Rectangle(x, y, boxWidth, BOX_HEIGHT));
            x = x + boxWidth + H_GAP;
         } // end for
      } // end for
   } // end placeBoxes

   private void recordCycleEdges()
   {
      ListInterface<ListInterface<String>> cycles = finder.getCycles();
      for (int c = 1; c <= cycles.getLength(); c++)
      {
         ListInterface<String> cycle = cycles.getEntry(c);
         for (int position = 1; position <= cycle.getLength(); position++)
         {
            String from = cycle.getEntry(position);
            String to = cycle.getEntry((position % cycle.getLength()) + 1);
            if (!cycleEdges.contains(from + "->" + to))
               cycleEdges.add(from + "->" + to, Boolean.TRUE);
         } // end for
      } // end for
   } // end recordCycleEdges
} // end GraphLayout
