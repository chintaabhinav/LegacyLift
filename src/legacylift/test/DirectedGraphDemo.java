package legacylift.test;

import java.util.NoSuchElementException;
import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;
import legacylift.ds.DirectedGraph;

/** A demo driver for DirectedGraph, in the style of LinkedBagDemo1.
    An edge A -&gt; B means "class A depends on class B".
    Tests an empty graph, a single vertex, a chain, a diamond, two
    disconnected parts, a self-loop, a 3-class cycle, duplicate edges,
    in/out degrees, dependents, null arguments, clear, and a long chain.
    Original (LegacyLift). */
public class DirectedGraphDemo
{
   public static void main(String[] args)
   {
      System.out.println("--- Testing an empty graph ---");
      GraphInterface<String> graph = new DirectedGraph<>();
      check("isEmpty() is true", graph.isEmpty());
      check("getNumberOfVertices() is 0", graph.getNumberOfVertices() == 0);
      check("getNumberOfEdges() is 0", graph.getNumberOfEdges() == 0);
      check("hasCycle() is false", !graph.hasCycle());
      check("getCycle() is empty", graph.getCycle().isEmpty());
      check("getMigrationOrder() is empty", graph.getMigrationOrder().isEmpty());
      check("hasEdge(A, B) is false", !graph.hasEdge("A", "B"));
      check("getNeighbors(A) throws NoSuchElementException",
            throwsException(() -> graph.getNeighbors("A"), NoSuchElementException.class));
      check("getDependents(A) throws NoSuchElementException",
            throwsException(() -> graph.getDependents("A"), NoSuchElementException.class));
      check("getInDegree(A) throws NoSuchElementException",
            throwsException(() -> graph.getInDegree("A"), NoSuchElementException.class));
      check("getOutDegree(A) throws NoSuchElementException",
            throwsException(() -> graph.getOutDegree("A"), NoSuchElementException.class));

      System.out.println("\n--- Testing a single vertex ---");
      check("addVertex(A) returns true", graph.addVertex("A"));
      check("addVertex(A) again returns false", !graph.addVertex("A"));
      check("1 vertex, 0 edges",
            graph.getNumberOfVertices() == 1 && graph.getNumberOfEdges() == 0);
      check("isEmpty() is false", !graph.isEmpty());
      check("getNeighbors(A) is empty", graph.getNeighbors("A").isEmpty());
      check("getDependents(A) is empty", graph.getDependents("A").isEmpty());
      check("in-degree and out-degree of A are 0",
            graph.getInDegree("A") == 0 && graph.getOutDegree("A") == 0);
      check("migration order is [A]", contentsAre(graph.getMigrationOrder(), "A"));

      System.out.println("\n--- Testing a chain A -> B -> C ---");
      GraphInterface<String> chain = new DirectedGraph<>();
      chain.addEdge("A", "B");
      chain.addEdge("B", "C");
      check("addEdge added missing vertices: 3 vertices, 2 edges",
            chain.getNumberOfVertices() == 3 && chain.getNumberOfEdges() == 2);
      check("hasEdge(A, B) and hasEdge(B, C)",
            chain.hasEdge("A", "B") && chain.hasEdge("B", "C"));
      check("hasEdge(B, A) is false (edges have direction)", !chain.hasEdge("B", "A"));
      check("hasEdge(A, C) is false (not direct)", !chain.hasEdge("A", "C"));
      check("migration order is [C, B, A]",
            contentsAre(chain.getMigrationOrder(), "C", "B", "A"));
      check("getNeighbors(A) is [B]", contentsAre(chain.getNeighbors("A"), "B"));
      check("getDependents(C) is [B]", contentsAre(chain.getDependents("C"), "B"));
      check("getDependents(B) is [A]", contentsAre(chain.getDependents("B"), "A"));
      check("getDependents(A) is empty (nothing depends on A)",
            chain.getDependents("A").isEmpty());
      check("hasCycle() is false", !chain.hasCycle());

      System.out.println("\n--- Testing a diamond A->B, A->C, B->D, C->D ---");
      GraphInterface<String> diamond = new DirectedGraph<>();
      diamond.addEdge("A", "B");
      diamond.addEdge("A", "C");
      diamond.addEdge("B", "D");
      diamond.addEdge("C", "D");
      ListInterface<String> diamondOrder = diamond.getMigrationOrder();
      check("migration order is [D, B, C, A]", contentsAre(diamondOrder, "D", "B", "C", "A"));
      check("every class comes after its dependencies",
            respectsDependencies(diamond, diamondOrder));
      check("D listed once (reached by two paths)", diamondOrder.getLength() == 4);
      check("getDependents(D) is [B, C]", contentsAre(diamond.getDependents("D"), "B", "C"));
      check("getNeighbors(A) is [B, C]", contentsAre(diamond.getNeighbors("A"), "B", "C"));
      check("in-degree: A 0, B 1, C 1, D 2",
            diamond.getInDegree("A") == 0 && diamond.getInDegree("B") == 1
            && diamond.getInDegree("C") == 1 && diamond.getInDegree("D") == 2);
      check("out-degree: A 2, B 1, C 1, D 0",
            diamond.getOutDegree("A") == 2 && diamond.getOutDegree("B") == 1
            && diamond.getOutDegree("C") == 1 && diamond.getOutDegree("D") == 0);
      check("hasCycle() is false (two paths to D is not a cycle)", !diamond.hasCycle());
      ListInterface<String> copy = diamond.getDependents("D");
      copy.add("Z");
      check("changing a returned list does not change the graph",
            diamond.getInDegree("D") == 2);

      System.out.println("\n--- Testing two disconnected parts ---");
      GraphInterface<String> parts = new DirectedGraph<>();
      parts.addEdge("A", "B");
      parts.addEdge("X", "Y");
      ListInterface<String> partsOrder = parts.getMigrationOrder();
      check("migration order is [B, A, Y, X]", contentsAre(partsOrder, "B", "A", "Y", "X"));
      check("all 4 vertices included and order is valid",
            partsOrder.getLength() == 4 && respectsDependencies(parts, partsOrder));

      System.out.println("\n--- Testing a self-loop ---");
      GraphInterface<String> self = new DirectedGraph<>();
      check("addEdge(A, A) returns false", !self.addEdge("A", "A"));
      check("A was still added as a vertex", self.getNumberOfVertices() == 1);
      check("no edge was added", self.getNumberOfEdges() == 0 && !self.hasEdge("A", "A"));
      check("hasCycle() is false", !self.hasCycle());
      check("migration order is [A]", contentsAre(self.getMigrationOrder(), "A"));

      System.out.println("\n--- Testing a 3-class cycle A -> B -> C -> A ---");
      GraphInterface<String> cyclic = new DirectedGraph<>();
      cyclic.addEdge("Start", "A"); // leads into the cycle, not part of it
      cyclic.addEdge("A", "B");
      cyclic.addEdge("B", "C");
      cyclic.addEdge("C", "A");
      cyclic.addEdge("B", "Leaf"); // leads out of the cycle, not part of it
      check("hasCycle() is true", cyclic.hasCycle());
      ListInterface<String> cycle = cyclic.getCycle();
      check("getCycle() returns exactly 3 vertices: " + listToString(cycle),
            cycle.getLength() == 3 && cycle.contains("A") && cycle.contains("B")
            && cycle.contains("C"));
      check("getCycle() excludes Start and Leaf",
            !cycle.contains("Start") && !cycle.contains("Leaf"));
      check("each cycle vertex depends on the next, last on first",
            isCycleInOrder(cyclic, cycle));
      check("getMigrationOrder() throws IllegalStateException",
            throwsException(() -> cyclic.getMigrationOrder(), IllegalStateException.class));
      try
      {
         cyclic.getMigrationOrder();
      }
      catch (IllegalStateException e)
      {
         System.out.println("      message: " + e.getMessage());
      } // end try

      System.out.println("\n--- Testing duplicate edges ---");
      GraphInterface<String> dup = new DirectedGraph<>();
      check("first addEdge(A, B) returns true", dup.addEdge("A", "B"));
      check("second addEdge(A, B) returns false", !dup.addEdge("A", "B"));
      check("still 1 edge", dup.getNumberOfEdges() == 1);
      check("out-degree of A is 1, in-degree of B is 1",
            dup.getOutDegree("A") == 1 && dup.getInDegree("B") == 1);
      check("getDependents(B) is [A] (no duplicate)",
            contentsAre(dup.getDependents("B"), "A"));
      check("addEdge(B, A) is a different edge: returns true", dup.addEdge("B", "A"));
      check("A <-> B is a 2-class cycle", dup.hasCycle() && dup.getCycle().getLength() == 2);

      System.out.println("\n--- Testing null arguments ---");
      check("addVertex(null) throws IllegalArgumentException",
            throwsException(() -> graph.addVertex(null), IllegalArgumentException.class));
      check("addEdge(null, A) throws IllegalArgumentException",
            throwsException(() -> graph.addEdge(null, "A"), IllegalArgumentException.class));
      check("addEdge(A, null) throws IllegalArgumentException",
            throwsException(() -> graph.addEdge("A", null), IllegalArgumentException.class));
      check("hasEdge(null, A) throws IllegalArgumentException",
            throwsException(() -> graph.hasEdge(null, "A"), IllegalArgumentException.class));
      check("getNeighbors(null) throws IllegalArgumentException",
            throwsException(() -> graph.getNeighbors(null), IllegalArgumentException.class));
      check("getDependents(null) throws IllegalArgumentException",
            throwsException(() -> graph.getDependents(null), IllegalArgumentException.class));
      check("graph unchanged after null calls (1 vertex, 0 edges)",
            graph.getNumberOfVertices() == 1 && graph.getNumberOfEdges() == 0);

      System.out.println("\n--- Testing clear ---");
      diamond.clear();
      check("clear(): isEmpty() is true, 0 edges",
            diamond.isEmpty() && diamond.getNumberOfEdges() == 0);
      check("clear(): getDependents(D) throws NoSuchElementException",
            throwsException(() -> diamond.getDependents("D"), NoSuchElementException.class));
      diamond.addEdge("P", "Q");
      check("graph usable after clear(): order is [Q, P]",
            contentsAre(diamond.getMigrationOrder(), "Q", "P"));

      System.out.println("\n--- Testing a long chain (deep recursion) ---");
      int length = 5000;
      GraphInterface<Integer> longChain = new DirectedGraph<>();
      for (int index = 1; index < length; index++)
         longChain.addEdge(index, index + 1); // 1 -> 2 -> ... -> 5000
      ListInterface<Integer> longOrder = longChain.getMigrationOrder();
      check(length + "-class chain: order is " + length + ", ..., 2, 1",
            longOrder.getLength() == length && longOrder.getEntry(1) == length
            && longOrder.getEntry(length) == 1);
      longChain.addEdge(length, 1); // close the loop
      check(length + "-class cycle: getCycle() has all " + length + " vertices",
            longChain.getCycle().getLength() == length);

      System.out.println("\nDone.");
   } // end main

   // Returns true if every vertex in order appears after all its neighbors.
   private static <T> boolean respectsDependencies(GraphInterface<T> aGraph,
                                                   ListInterface<T> order)
   {
      for (int position = 1; position <= order.getLength(); position++)
      {
         ListInterface<T> needs = aGraph.getNeighbors(order.getEntry(position));
         for (int n = 1; n <= needs.getLength(); n++)
         {
            if (positionOf(order, needs.getEntry(n)) >= position)
               return false;
         } // end for
      } // end for
      return true;
   } // end respectsDependencies

   // Returns true if each vertex in cycle has an edge to the next one,
   // and the last has an edge back to the first.
   private static <T> boolean isCycleInOrder(GraphInterface<T> aGraph, ListInterface<T> cycle)
   {
      int length = cycle.getLength();
      for (int position = 1; position <= length; position++)
      {
         T from = cycle.getEntry(position);
         T to = cycle.getEntry((position % length) + 1);
         if (!aGraph.hasEdge(from, to))
            return false;
      } // end for
      return true;
   } // end isCycleInOrder

   // Returns the 1-based position of anEntry in aList, or 0 if absent.
   private static <T> int positionOf(ListInterface<T> aList, T anEntry)
   {
      for (int position = 1; position <= aList.getLength(); position++)
      {
         if (aList.getEntry(position).equals(anEntry))
            return position;
      } // end for
      return 0;
   } // end positionOf

   // Returns true if aList holds exactly the expected entries, in order.
   private static boolean contentsAre(ListInterface<String> aList, String... expected)
   {
      if (aList.getLength() != expected.length)
         return false;
      for (int index = 0; index < expected.length; index++)
      {
         if (!expected[index].equals(aList.getEntry(index + 1)))
            return false;
      } // end for
      return true;
   } // end contentsAre

   // Returns aList as text, such as "[A, B, C]".
   private static String listToString(ListInterface<String> aList)
   {
      String result = "[";
      for (int position = 1; position <= aList.getLength(); position++)
      {
         if (position > 1)
            result = result + ", ";
         result = result + aList.getEntry(position);
      } // end for
      return result + "]";
   } // end listToString

   // Prints OK or ERROR for one check.
   private static void check(String description, boolean passed)
   {
      if (passed)
         System.out.println("OK    " + description);
      else
         System.out.println("ERROR " + description);
   } // end check

   // Returns true if running action throws an exception of the given type.
   private static boolean throwsException(Runnable action,
                                          Class<? extends RuntimeException> type)
   {
      try
      {
         action.run();
         return false;
      }
      catch (RuntimeException e)
      {
         return type.isInstance(e);
      } // end try
   } // end throwsException
} // end DirectedGraphDemo
