package legacylift.ds;

import java.util.NoSuchElementException;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;

/** A class that implements the ADT directed graph for class dependencies.
    An edge from A to B means "class A depends on class B".
    Storage:
    - dependencies: HashedDictionary of vertex -&gt; AList of the vertices it
      depends on (forward adjacency lists).
    - dependents: HashedDictionary of vertex -&gt; AList of the vertices that
      depend on it (reverse adjacency lists). This costs extra memory (each
      edge is stored twice), in exchange for O(1) in-degree and fast reverse
      traversal, which impact analysis (BFS over dependents) and task
      ranking (risk = severity x in-degree) both need.
    - vertices: AList of vertices in the order they were added, so that
      traversals, and therefore migration orders, are repeatable.
    The two dictionaries are kept in sync by addVertex, addEdge, and clear.
    Cycle detection and the migration order use a recursive depth-first
    search with three states (unvisited, in progress, done). The recursion
    goes as deep as the longest dependency chain.
    Original code in the style of Carrano &amp; Henry. */
public class DirectedGraph<T> implements GraphInterface<T>
{
   private DictionaryInterface<T, ListInterface<T>> dependencies; // from -> tos
   private DictionaryInterface<T, ListInterface<T>> dependents;   // to -> froms
   private ListInterface<T> vertices; // Insertion order
   private int numberOfEdges;

   // Depth-first search states (a vertex absent from the state map is unvisited)
   private static final Integer IN_PROGRESS = 1; // On the current DFS path
   private static final Integer DONE = 2;        // It and all it depends on finished

   /** Creates an empty graph.
       Precondition: None.
       Postcondition: the graph is empty and ready for use.
       Time complexity: O(1). */
   public DirectedGraph()
   {
      dependencies = new HashedDictionary<>();
      dependents = new HashedDictionary<>();
      vertices = new AList<>();
      numberOfEdges = 0;
   } // end default constructor

   /** Adds a vertex to this graph.
       Precondition: vertex is not null.
       Postcondition: the graph contains vertex.
       Time complexity: O(1) average.
       @param vertex  The vertex to be added.
       @return  True if the vertex was added, or false if it was
                already in the graph.
       @throws IllegalArgumentException  if vertex is null. */
   public boolean addVertex(T vertex)
   {
      checkNotNull(vertex);
      if (dependencies.contains(vertex))
         return false;

      dependencies.add(vertex, new AList<>());
      dependents.add(vertex, new AList<>());
      vertices.add(vertex);
      return true;
   } // end addVertex

   /** Adds a directed edge meaning "from depends on to", adding either
       vertex first if needed. Duplicate edges and self-loops are ignored.
       Precondition: from and to are not null.
       Postcondition: both vertices are in the graph, and if from and to
       differ, hasEdge(from, to) is true.
       Time complexity: O(out-degree of from) to check for a duplicate.
       @param from  The dependent vertex.
       @param to    The vertex it depends on.
       @return  True if a new edge was added, or false if the edge
                already existed or from equals to.
       @throws IllegalArgumentException  if from or to is null. */
   public boolean addEdge(T from, T to)
   {
      checkNotNull(from);
      checkNotNull(to);
      addVertex(from);
      addVertex(to);

      if (from.equals(to))
         return false; // Self-loop ignored

      ListInterface<T> fromList = dependencies.getValue(from);
      if (fromList.contains(to))
         return false; // Duplicate edge ignored

      fromList.add(to);
      dependents.getValue(to).add(from); // Keep reverse edges in sync
      numberOfEdges++;
      return true;
   } // end addEdge

   /** Sees whether this graph has an edge from one vertex to another.
       Precondition: from and to are not null.
       Postcondition: the graph is unchanged.
       Time complexity: O(out-degree of from).
       @param from  The dependent vertex.
       @param to    The vertex it might depend on.
       @return  True if the edge exists, or false if it does not or if
                either vertex is not in the graph.
       @throws IllegalArgumentException  if from or to is null. */
   public boolean hasEdge(T from, T to)
   {
      checkNotNull(from);
      checkNotNull(to);
      ListInterface<T> fromList = dependencies.getValue(from); // null if absent
      return (fromList != null) && fromList.contains(to);
   } // end hasEdge

   /** Gets a copy of the vertices that a vertex depends on, in edge order.
       Precondition: vertex is not null and is in the graph.
       Postcondition: the graph is unchanged.
       Time complexity: O(out-degree of vertex).
       @param vertex  The vertex whose dependencies are desired.
       @return  A new list of the vertices that vertex depends on.
       @throws IllegalArgumentException  if vertex is null.
       @throws NoSuchElementException  if vertex is not in the graph. */
   public ListInterface<T> getNeighbors(T vertex)
   {
      return copyOf(getListFor(dependencies, vertex));
   } // end getNeighbors

   /** Gets a copy of the vertices that depend on a vertex, in edge order.
       Precondition: vertex is not null and is in the graph.
       Postcondition: the graph is unchanged.
       Time complexity: O(in-degree of vertex).
       @param vertex  The vertex whose dependents are desired.
       @return  A new list of the vertices that depend on vertex.
       @throws IllegalArgumentException  if vertex is null.
       @throws NoSuchElementException  if vertex is not in the graph. */
   public ListInterface<T> getDependents(T vertex)
   {
      return copyOf(getListFor(dependents, vertex));
   } // end getDependents

   /** Gets the number of classes that depend on a vertex.
       Precondition: vertex is not null and is in the graph.
       Postcondition: the graph is unchanged.
       Time complexity: O(1) average - the length of its dependents list.
       @param vertex  The vertex of interest.
       @return  The number of edges ending at vertex.
       @throws IllegalArgumentException  if vertex is null.
       @throws NoSuchElementException  if vertex is not in the graph. */
   public int getInDegree(T vertex)
   {
      return getListFor(dependents, vertex).getLength();
   } // end getInDegree

   /** Gets the number of classes a vertex depends on directly.
       Precondition: vertex is not null and is in the graph.
       Postcondition: the graph is unchanged.
       Time complexity: O(1) average.
       @param vertex  The vertex of interest.
       @return  The number of edges starting at vertex.
       @throws IllegalArgumentException  if vertex is null.
       @throws NoSuchElementException  if vertex is not in the graph. */
   public int getOutDegree(T vertex)
   {
      return getListFor(dependencies, vertex).getLength();
   } // end getOutDegree

   /** Gets the number of vertices in this graph.
       Precondition: None.
       Postcondition: the graph is unchanged.
       Time complexity: O(1).
       @return  The number of vertices. */
   public int getNumberOfVertices()
   {
      return vertices.getLength();
   } // end getNumberOfVertices

   /** Gets the number of edges in this graph.
       Precondition: None.
       Postcondition: the graph is unchanged.
       Time complexity: O(1).
       @return  The number of edges. */
   public int getNumberOfEdges()
   {
      return numberOfEdges;
   } // end getNumberOfEdges

   /** Sees whether this graph has no vertices.
       Precondition: None.
       Postcondition: the graph is unchanged.
       Time complexity: O(1).
       @return  True if the graph has no vertices. */
   public boolean isEmpty()
   {
      return vertices.isEmpty();
   } // end isEmpty

   /** Removes all vertices and edges, from both dictionaries.
       Precondition: None.
       Postcondition: isEmpty() is true and getNumberOfEdges() is 0.
       Time complexity: O(V) for V vertices.
       */
   public void clear()
   {
      dependencies.clear();
      dependents.clear();
      vertices.clear();
      numberOfEdges = 0;
   } // end clear

   /** Sees whether this graph contains a circular dependency.
       Precondition: None.
       Postcondition: the graph is unchanged.
       Time complexity: O(V + E).
       @return  True if the graph has at least one cycle. */
   public boolean hasCycle()
   {
      return !getCycle().isEmpty();
   } // end hasCycle

   /** Gets the vertices of the first cycle found by depth-first search.
       Each vertex in the list depends on the next; the last depends on
       the first.
       Precondition: None.
       Postcondition: the graph is unchanged.
       Time complexity: O(V + E).
       @return  A new list of the vertices of one cycle, or an empty list
                if the graph has no cycle. */
   public ListInterface<T> getCycle()
   {
      ListInterface<T> cycle = new AList<>();
      searchAll(new AList<>(), cycle);
      return cycle;
   } // end getCycle

   /** Gets a migration order: every vertex after all the vertices it
       depends on. Starts depth-first search from vertices in the order
       they were added, and visits neighbors in edge order, so the result
       is the same every time for the same graph.
       Precondition: the graph has no cycle.
       Postcondition: the graph is unchanged.
       Time complexity: O(V + E).
       @return  A new list of all vertices, dependencies first.
       @throws IllegalStateException  if the graph has a cycle. */
   public ListInterface<T> getMigrationOrder()
   {
      ListInterface<T> order = new AList<>();
      ListInterface<T> cycle = new AList<>();
      searchAll(order, cycle);
      if (!cycle.isEmpty())
         throw new IllegalStateException("Cannot order classes: circular dependency "
                                         + describeCycle(cycle));
      return order;
   } // end getMigrationOrder

   // Runs depth-first search from every unvisited vertex, in insertion order.
   // Appends each vertex to order when it finishes (postorder). Because an
   // edge points from a class to its dependency, a class finishes only after
   // all its dependencies, so order lists dependencies first.
   // Stops at the first cycle found and puts its vertices in cycle.
   private void searchAll(ListInterface<T> order, ListInterface<T> cycle)
   {
      DictionaryInterface<T, Integer> state = new HashedDictionary<>();
      ListInterface<T> path = new AList<>(); // Vertices currently IN_PROGRESS
      int position = 1;
      while (cycle.isEmpty() && (position <= vertices.getLength()))
      {
         T start = vertices.getEntry(position);
         if (state.getValue(start) == null) // Unvisited
            depthFirst(start, state, path, order, cycle);
         position++;
      } // end while
   } // end searchAll

   // Recursive depth-first search from vertex. Returns true if a cycle was
   // found, in which case cycle holds its vertices and the search stops.
   private boolean depthFirst(T vertex, DictionaryInterface<T, Integer> state,
                              ListInterface<T> path, ListInterface<T> order,
                              ListInterface<T> cycle)
   {
      state.add(vertex, IN_PROGRESS);
      path.add(vertex);

      ListInterface<T> neighbors = dependencies.getValue(vertex);
      for (int position = 1; position <= neighbors.getLength(); position++)
      {
         T neighbor = neighbors.getEntry(position);
         Integer neighborState = state.getValue(neighbor);
         if (neighborState == null) // Unvisited: explore it
         {
            if (depthFirst(neighbor, state, path, order, cycle))
               return true;
         }
         else if (neighborState.equals(IN_PROGRESS)) // Back edge: a cycle
         {
            copyCycleFromPath(path, neighbor, cycle);
            return true;
         } // end if
         // DONE: already finished, nothing to do
      } // end for

      state.add(vertex, DONE);
      path.remove(path.getLength());
      order.add(vertex); // Postorder: after everything it depends on
      return false;
   } // end depthFirst

   // Copies into cycle the part of path that starts at cycleStart. Those
   // vertices form the cycle: each depends on the next, and the last
   // (the current vertex) depends on cycleStart.
   private void copyCycleFromPath(ListInterface<T> path, T cycleStart,
                                  ListInterface<T> cycle)
   {
      int startPosition = path.getLength();
      while (!path.getEntry(startPosition).equals(cycleStart))
         startPosition--;
      for (int position = startPosition; position <= path.getLength(); position++)
         cycle.add(path.getEntry(position));
   } // end copyCycleFromPath

   // Returns the cycle as text, such as "A -> B -> C -> A".
   private String describeCycle(ListInterface<T> cycle)
   {
      String result = "";
      for (int position = 1; position <= cycle.getLength(); position++)
         result = result + cycle.getEntry(position) + " -> ";
      return result + cycle.getEntry(1);
   } // end describeCycle

   // Returns the list stored for vertex in the given dictionary.
   // Throws IllegalArgumentException if vertex is null, or
   // NoSuchElementException if vertex is not in the graph.
   private ListInterface<T> getListFor(DictionaryInterface<T, ListInterface<T>> lists,
                                       T vertex)
   {
      checkNotNull(vertex);
      ListInterface<T> result = lists.getValue(vertex);
      if (result == null)
         throw new NoSuchElementException("Vertex not in graph: " + vertex);
      return result;
   } // end getListFor

   // Returns a new list with the same entries as source, in the same order.
   private ListInterface<T> copyOf(ListInterface<T> source)
   {
      ListInterface<T> copy = new AList<>();
      for (int position = 1; position <= source.getLength(); position++)
         copy.add(source.getEntry(position));
      return copy;
   } // end copyOf

   // Throws IllegalArgumentException if vertex is null.
   private void checkNotNull(T vertex)
   {
      if (vertex == null)
         throw new IllegalArgumentException("Null vertices are not allowed in a graph.");
   } // end checkNotNull
} // end DirectedGraph
