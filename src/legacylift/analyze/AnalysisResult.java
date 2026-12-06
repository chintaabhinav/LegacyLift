package legacylift.analyze;

import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;
import legacylift.scan.FileSummary;

/** Everything ProjectAnalyzer found: the file summaries, the dependency
    graph and its class keys, all issues, and any scan errors. The lists
    and graph belong to this result; read them, do not change them.
    Original (LegacyLift). */
public class AnalysisResult
{
   private final ListInterface<FileSummary> summaries;
   private final GraphInterface<String> graph;
   private final ListInterface<String> classKeys;
   private final ListInterface<Issue> issues;
   private final ListInterface<String> scanErrors;

   // Created only by ProjectAnalyzer.
   AnalysisResult(ListInterface<FileSummary> summaries, GraphInterface<String> graph,
                  ListInterface<String> classKeys, ListInterface<Issue> issues,
                  ListInterface<String> scanErrors)
   {
      this.summaries = summaries;
      this.graph = graph;
      this.classKeys = classKeys;
      this.issues = issues;
      this.scanErrors = scanErrors;
   } // end constructor

   /** Gets one summary per file that could be read.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The file summaries. */
   public ListInterface<FileSummary> getSummaries()
   {
      return summaries;
   } // end getSummaries

   /** Gets the class dependency graph (A -&gt; B means A uses B).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The graph. */
   public GraphInterface<String> getGraph()
   {
      return graph;
   } // end getGraph

   /** Gets the graph's vertex keys ("package.ClassName"), in file order.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The class keys. */
   public ListInterface<String> getClassKeys()
   {
      return classKeys;
   } // end getClassKeys

   /** Gets every issue: rule issues first, then structural issues.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The issues. */
   public ListInterface<Issue> getIssues()
   {
      return issues;
   } // end getIssues

   /** Gets scan errors, such as unreadable files and unbalanced braces,
       each starting with the file path.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The scan errors; empty if none. */
   public ListInterface<String> getScanErrors()
   {
      return scanErrors;
   } // end getScanErrors
} // end AnalysisResult
