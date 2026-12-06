package legacylift.plan;

import legacylift.adt.DictionaryInterface;
import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;
import legacylift.adt.QueueInterface;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;
import legacylift.ds.LinkedQueue;

/** Answers "if I change this class, what else is affected, and how far
    away?" with a breadth-first search over the graph's dependents
    (reverse edges), using our LinkedQueue and a HashedDictionary of
    visited classes.
    The search goes level by level: at the start of each level, the queue
    holds exactly that level's classes (queue.size() says how many), so
    the classes they lead to form the next level.
    Original (LegacyLift). */
public class ImpactAnalyzer
{
   private final GraphInterface<String> graph;

   /** Creates an analyzer for a dependency graph.
       Precondition: graph is not null.
       Postcondition: the analyzer is ready.
       Time complexity: O(1).
       @param graph  A graph where an edge A -&gt; B means "A uses B".
       @throws IllegalArgumentException  if graph is null. */
   public ImpactAnalyzer(GraphInterface<String> graph)
   {
      if (graph == null)
         throw new IllegalArgumentException("Graph must not be null.");
      this.graph = graph;
   } // end constructor

   /** Finds every class affected by a change to a given class, grouped by
       distance. Level 1 is the classes that use it directly; level 2 is
       the classes that use those and were not already found; and so on.
       The changed class itself is never listed, even if a cycle leads
       back to it, and no class appears twice.
       Precondition: classKey is a vertex of the graph.
       Postcondition: the graph is unchanged.
       Time complexity: O(V + E) for the V classes and E edges reached.
       @param classKey  The class being changed.
       @return  A new list of levels (each a list of class keys, in the order
                found); empty if nothing depends on classKey.
       @throws IllegalArgumentException  if classKey is null.
       @throws java.util.NoSuchElementException  if classKey is not in the graph. */
   public ListInterface<ListInterface<String>> impactOf(String classKey)
   {
      if (classKey == null)
         throw new IllegalArgumentException("Class key must not be null.");
      graph.getInDegree(classKey); // Throws NoSuchElementException if absent

      ListInterface<ListInterface<String>> levels = new AList<>();
      DictionaryInterface<String, Boolean> visited = new HashedDictionary<>();
      QueueInterface<String> queue = new LinkedQueue<>();
      visited.add(classKey, Boolean.TRUE);
      queue.enqueue(classKey);

      while (!queue.isEmpty())
      {
         int classesInLevel = queue.size(); // The whole current level
         ListInterface<String> nextLevel = new AList<>();
         for (int count = 0; count < classesInLevel; count++)
         {
            String current = queue.dequeue();
            ListInterface<String> dependents = graph.getDependents(current);
            for (int d = 1; d <= dependents.getLength(); d++)
            {
               String dependent = dependents.getEntry(d);
               if (!visited.contains(dependent))
               {
                  visited.add(dependent, Boolean.TRUE);
                  nextLevel.add(dependent);
                  queue.enqueue(dependent);
               } // end if
            } // end for
         } // end for
         if (!nextLevel.isEmpty())
            levels.add(nextLevel);
      } // end while
      return levels;
   } // end impactOf
} // end ImpactAnalyzer
