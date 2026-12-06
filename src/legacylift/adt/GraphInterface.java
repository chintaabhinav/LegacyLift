package legacylift.adt;

/** An interface for the ADT directed graph, used for class dependencies.
    An edge from A to B, made by addEdge(A, B), means "class A depends on
    class B". Null vertices are not allowed.
    Self-loops are ignored: addEdge(A, A) adds A as a vertex but no edge,
    because a class that refers to itself (such as a Node class with a
    Node field) is not a migration problem.
    Used in LegacyLift for the dependency map, circular dependency
    detection (cycles must be fixed first), the safe migration order
    (never change a class before the classes it depends on), impact
    analysis, and task ranking.
    Original, in the style of Carrano &amp; Henry. */
public interface GraphInterface<T>
{
   /** Adds a vertex to this graph.
       Precondition: vertex is not null.
       Postcondition: the graph contains vertex. If it was new, the
       number of vertices has increased by 1; otherwise the graph is
       unchanged.
       @param vertex  The vertex to be added.
       @return  True if the vertex was added, or false if it was
                already in the graph.
       @throws IllegalArgumentException  if vertex is null. */
   public boolean addVertex(T vertex);

   /** Adds a directed edge meaning "from depends on to". Either vertex
       that is not yet in the graph is added first. Duplicate edges and
       self-loops are ignored.
       Precondition: from and to are not null.
       Postcondition: both vertices are in the graph, and if from and to
       differ, hasEdge(from, to) is true.
       @param from  The vertex that depends on another (the dependent class).
       @param to    The vertex it depends on (the dependency).
       @return  True if a new edge was added, or false if the edge
                already existed or from equals to.
       @throws IllegalArgumentException  if from or to is null. */
   public boolean addEdge(T from, T to);

   /** Sees whether this graph has a directed edge from one vertex
       to another.
       Precondition: from and to are not null.
       Postcondition: the graph is unchanged.
       @param from  The dependent vertex.
       @param to    The vertex it might depend on.
       @return  True if the edge exists, or false if it does not or if
                either vertex is not in the graph.
       @throws IllegalArgumentException  if from or to is null. */
   public boolean hasEdge(T from, T to);

   /** Gets the vertices that a given vertex depends on directly, in the
       order their edges were added. The returned list is a copy, so
       changing it does not change the graph.
       Precondition: vertex is not null and is in the graph.
       Postcondition: the graph is unchanged.
       @param vertex  The vertex whose dependencies are desired.
       @return  A new list of the vertices that vertex depends on;
                empty if it has no outgoing edges.
       @throws IllegalArgumentException  if vertex is null.
       @throws java.util.NoSuchElementException  if vertex is not in the graph. */
   public ListInterface<T> getNeighbors(T vertex);

   /** Gets the vertices that depend directly on a given vertex, in the
       order their edges were added. The returned list is a copy, so
       changing it does not change the graph.
       Precondition: vertex is not null and is in the graph.
       Postcondition: the graph is unchanged.
       @param vertex  The vertex whose dependents are desired.
       @return  A new list of the vertices that depend on vertex;
                empty if it has no incoming edges.
       @throws IllegalArgumentException  if vertex is null.
       @throws java.util.NoSuchElementException  if vertex is not in the graph. */
   public ListInterface<T> getDependents(T vertex);

   /** Gets the number of edges coming into a vertex: how many classes
       depend on it.
       Precondition: vertex is not null and is in the graph.
       Postcondition: the graph is unchanged.
       @param vertex  The vertex of interest.
       @return  The number of edges ending at vertex.
       @throws IllegalArgumentException  if vertex is null.
       @throws java.util.NoSuchElementException  if vertex is not in the graph. */
   public int getInDegree(T vertex);

   /** Gets the number of edges leaving a vertex: how many classes it
       depends on directly.
       Precondition: vertex is not null and is in the graph.
       Postcondition: the graph is unchanged.
       @param vertex  The vertex of interest.
       @return  The number of edges starting at vertex.
       @throws IllegalArgumentException  if vertex is null.
       @throws java.util.NoSuchElementException  if vertex is not in the graph. */
   public int getOutDegree(T vertex);

   /** Gets the number of vertices in this graph.
       Precondition: None.
       Postcondition: the graph is unchanged.
       @return  The number of vertices. */
   public int getNumberOfVertices();

   /** Gets the number of edges in this graph.
       Precondition: None.
       Postcondition: the graph is unchanged.
       @return  The number of edges. */
   public int getNumberOfEdges();

   /** Sees whether this graph has no vertices.
       Precondition: None.
       Postcondition: the graph is unchanged.
       @return  True if the graph has no vertices. */
   public boolean isEmpty();

   /** Removes all vertices and edges from this graph.
       Precondition: None.
       Postcondition: isEmpty() is true and getNumberOfEdges() is 0. */
   public void clear();

   /** Sees whether this graph contains a directed cycle (a circular
       dependency).
       Precondition: None.
       Postcondition: the graph is unchanged.
       @return  True if the graph has at least one cycle. */
   public boolean hasCycle();

   /** Gets the vertices of one directed cycle. In the returned list,
       each vertex depends on the next one, and the last depends on the
       first. If the graph has several cycles, which one is returned is
       up to the implementation.
       Precondition: None.
       Postcondition: the graph is unchanged.
       @return  A new list of the vertices of one cycle, each listed once,
                or an empty list if the graph has no cycle. */
   public ListInterface<T> getCycle();

   /** Gets a safe migration order: every vertex, listed so that each
       class comes after every class it depends on. If several orders
       are valid, which one is returned is up to the implementation.
       Precondition: the graph has no cycle.
       Postcondition: the graph is unchanged.
       @return  A new list of all vertices, dependencies first; empty if
                the graph is empty.
       @throws IllegalStateException  if the graph has a cycle. */
   public ListInterface<T> getMigrationOrder();
} // end GraphInterface
