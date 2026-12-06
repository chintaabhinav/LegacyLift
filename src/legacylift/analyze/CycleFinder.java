package legacylift.analyze;

import legacylift.adt.DictionaryInterface;
import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.ds.DirectedGraph;
import legacylift.ds.HashedDictionary;

/** Finds the cycles of a dependency graph one at a time and produces an
    acyclic copy. After each cycle is found, its closing edge (from the
    cycle's last vertex back to its first) is left out of a working copy
    and the search repeats, until no cycle remains. Every circular group is
    therefore reported at least once, and the copy without the closing
    edges has a valid migration order.
    Shared by StructuralAnalyzer (CYCLE issues) and MigrationPlanner
    (step 0 and the safe order).
    Original (LegacyLift). */
public final class CycleFinder
{
   private final ListInterface<ListInterface<String>> cycles;
   private final ListInterface<String> edgesToBreak;       // "from -> to", one per cycle
   private final DictionaryInterface<String, Boolean> removed; // "from->to" keys
   private final GraphInterface<String> acyclicGraph;

   /** Finds all cycles of a graph (one per closing edge removed).
       Precondition: graph and vertices are not null, and vertices lists
       every vertex of graph.
       Postcondition: graph is unchanged.
       Time complexity: O(K x (V + E)) for K cycles found, V vertices,
       E edges (each round rebuilds a copy and searches it).
       @param graph     The dependency graph.
       @param vertices  Every vertex of graph, in the order to copy them.
       @throws IllegalArgumentException  if an argument is null. */
   public CycleFinder(GraphInterface<String> graph, ListInterface<String> vertices)
   {
      if ((graph == null) || (vertices == null))
         throw new IllegalArgumentException("Graph and vertices must not be null.");
      cycles = new AList<>();
      edgesToBreak = new AList<>();
      removed = new HashedDictionary<>();

      GraphInterface<String> working = copyWithout(graph, vertices);
      ListInterface<String> cycle = working.getCycle();
      while (!cycle.isEmpty())
      {
         cycles.add(cycle);
         String last = cycle.getEntry(cycle.getLength());
         String first = cycle.getEntry(1);
         removed.add(last + "->" + first, Boolean.TRUE); // The edge that closes the cycle
         edgesToBreak.add(last + " -> " + first);
         working = copyWithout(graph, vertices);
         cycle = working.getCycle();
      } // end while
      acyclicGraph = working;
   } // end constructor

   /** Gets the cycles found, in the order found. In each, every vertex
       depends on the next and the last depends on the first.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The list of cycles; empty if the graph is acyclic. */
   public ListInterface<ListInterface<String>> getCycles()
   {
      return cycles;
   } // end getCycles

   /** Gets the closing edge of each cycle, as "from -&gt; to", in the same
       order as getCycles(). Breaking that dependency breaks the cycle.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The list of edges to break. */
   public ListInterface<String> getEdgesToBreak()
   {
      return edgesToBreak;
   } // end getEdgesToBreak

   /** Sees whether an edge was left out to break a cycle.
       Precondition: arguments are not null. Postcondition: unchanged.
       Time complexity: O(1) average.
       @param from  The dependent vertex.
       @param to    The vertex it depends on.
       @return  True if from -&gt; to is a closing edge that was removed. */
   public boolean isBrokenEdge(String from, String to)
   {
      return removed.contains(from + "->" + to);
   } // end isBrokenEdge

   /** Gets a copy of the graph without the closing edges; it has no cycle.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The acyclic copy. */
   public GraphInterface<String> getAcyclicGraph()
   {
      return acyclicGraph;
   } // end getAcyclicGraph

   // Copies graph, leaving out every removed edge.
   private GraphInterface<String> copyWithout(GraphInterface<String> graph,
                                              ListInterface<String> vertices)
   {
      GraphInterface<String> copy = new DirectedGraph<>();
      for (int position = 1; position <= vertices.getLength(); position++)
         copy.addVertex(vertices.getEntry(position));
      for (int position = 1; position <= vertices.getLength(); position++)
      {
         String from = vertices.getEntry(position);
         ListInterface<String> neighbors = graph.getNeighbors(from);
         for (int n = 1; n <= neighbors.getLength(); n++)
         {
            String to = neighbors.getEntry(n);
            if (!removed.contains(from + "->" + to))
               copy.addEdge(from, to);
         } // end for
      } // end for
      return copy;
   } // end copyWithout
} // end CycleFinder
