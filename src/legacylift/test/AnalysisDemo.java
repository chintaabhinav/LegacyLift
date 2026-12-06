package legacylift.test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;
import legacylift.analyze.AnalysisResult;
import legacylift.analyze.Issue;
import legacylift.analyze.ProjectAnalyzer;

/** A demo driver for the analysis layer (DependencyExtractor,
    StructuralAnalyzer, ProjectAnalyzer), in the style of LinkedBagDemo1.
    Runs ProjectAnalyzer on the legacy-bank sample (found by SampleLocator) and checks the graph and
    structural issues against the sample's planted design. Also checks name
    resolution for dependencies on a small project in a scratch folder.
    Usage: java legacylift.test.AnalysisDemo [scratch-folder]
    Run from the LegacyLift project folder.
    Original (LegacyLift). */
public class AnalysisDemo
{
   private static final String PKG = "com.legacybank.";

   // Expected edges: each row is a class followed by the classes it uses
   private static final String[][] EXPECTED_EDGES = {
      {"Main", "Bank", "Customer", "Account", "SavingsAccount", "Transaction", "DBUtil",
       "ReportGenerator", "DateUtil"},
      {"Bank", "Customer", "Account", "SavingsAccount", "TransactionLog", "DBUtil", "DateUtil"},
      {"ReportGenerator", "Bank", "Customer", "Account", "SavingsAccount", "DBUtil", "DateUtil"},
      {"Customer", "Account", "DBUtil"},
      {"Account", "Transaction", "TransactionLog", "DBUtil"},
      {"SavingsAccount", "Account", "TransactionLog", "DateUtil"},
      {"TransactionLog", "Customer", "Transaction", "DBUtil"},
      {"Transaction", "DateUtil"},
      {"OldReport", "DBUtil"},
      {"DBUtil"},
      {"DateUtil"}
   };

   public static void main(String[] args) throws IOException
   {
      File scratch = (args.length > 0) ? new File(args[0])
                     : new File(System.getProperty("java.io.tmpdir"), "legacylift-analysis-test");
      scratch.mkdirs();

      File sample = SampleLocator.find();
      AnalysisResult result = ProjectAnalyzer.analyze(sample, new File("rules/rules.csv"));
      testGraph(result, sample);
      testStructuralIssues(result);
      testResolution(scratch);
      System.out.println("\nDone.");
   } // end main

   private static void testGraph(AnalysisResult result, File sample)
   {
      GraphInterface<String> graph = result.getGraph();
      System.out.println("--- Dependency graph of " + sample.getPath() + " ---");
      ListInterface<String> keys = result.getClassKeys();
      for (int position = 1; position <= keys.getLength(); position++)
      {
         String key = keys.getEntry(position);
         System.out.printf("   %-16s in %d  out %d  -> %s%n", simple(key),
                           graph.getInDegree(key), graph.getOutDegree(key),
                           simpleList(graph.getNeighbors(key)));
      } // end for

      check("no scan errors", result.getScanErrors().isEmpty());
      check("11 vertices (got " + graph.getNumberOfVertices() + ")",
            graph.getNumberOfVertices() == 11);
      check("33 edges (got " + graph.getNumberOfEdges() + ")", graph.getNumberOfEdges() == 33);
      String missing = "";
      for (int row = 0; row < EXPECTED_EDGES.length; row++)
      {
         for (int col = 1; col < EXPECTED_EDGES[row].length; col++)
         {
            String from = PKG + EXPECTED_EDGES[row][0];
            String to = PKG + EXPECTED_EDGES[row][col];
            if (!from.equals(to) && !graph.hasEdge(from, to))
               missing = missing + " " + EXPECTED_EDGES[row][0] + "->" + EXPECTED_EDGES[row][col];
         } // end for
      } // end for
      check("every expected edge is present" + missing,
            missing.isEmpty());
      check("vertex keys are \"package.ClassName\" (com.legacybank.DBUtil)",
            keys.contains("com.legacybank.DBUtil"));
      check("Transaction has no self-edge",
            !graph.hasEdge(PKG + "Transaction", PKG + "Transaction"));
      check("DBUtil in-degree 7", graph.getInDegree(PKG + "DBUtil") == 7);
      check("OldReport in-degree 0, Main in-degree 0",
            graph.getInDegree(PKG + "OldReport") == 0 && graph.getInDegree(PKG + "Main") == 0);

      ListInterface<String> cycle = graph.getCycle();
      check("graph cycle is exactly Account, TransactionLog, Customer: " + simpleList(cycle),
            cycle.getLength() == 3 && cycle.contains(PKG + "Account")
            && cycle.contains(PKG + "TransactionLog") && cycle.contains(PKG + "Customer"));
      check("getMigrationOrder() throws IllegalStateException because of the cycle",
            throwsIllegalState(graph));
   } // end testGraph

   private static void testStructuralIssues(AnalysisResult result)
   {
      System.out.println("\n--- Structural issues ---");
      ListInterface<Issue> issues = result.getIssues();
      String[] structural = {"LONG_METHOD", "DEEP_NESTING", "CYCLE", "HIGH_IMPACT",
                             "DEAD_CLASS", "DUPLICATE_CODE"};
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         for (int s = 0; s < structural.length; s++)
         {
            if (issue.getRuleId().equals(structural[s]))
               System.out.printf("   %-24s %-15s %-6s %s%n",
                                 new File(issue.getFile()).getName() + ":" + issue.getLine(),
                                 issue.getRuleId(), issue.getSeverity(), issue.getMessage());
         } // end for
      } // end for

      check("exactly one cycle: 3 CYCLE issues, on Account, TransactionLog, Customer",
            count(issues, "CYCLE", null, 0) == 3 && count(issues, "CYCLE", "Account.java", 6) == 1
            && count(issues, "CYCLE", "TransactionLog.java", 10) == 1
            && count(issues, "CYCLE", "Customer.java", 8) == 1);
      check("CYCLE message shows the full path",
            message(issues, "CYCLE", "Account.java")
               .contains("Account -> TransactionLog -> Customer -> Account"));
      check("DBUtil HIGH_IMPACT, message lists its 7 dependents",
            count(issues, "HIGH_IMPACT", "DBUtil.java", 13) == 1
            && message(issues, "HIGH_IMPACT", "DBUtil.java").startsWith("Used by 7 classes ("));
      check("HIGH_IMPACT (in-degree >= 5) is exactly Account (5), DBUtil (7), DateUtil (5)",
            count(issues, "HIGH_IMPACT", null, 0) == 3
            && count(issues, "HIGH_IMPACT", "Account.java", 6) == 1
            && count(issues, "HIGH_IMPACT", "DateUtil.java", 9) == 1);
      check("OldReport is DEAD_CLASS", count(issues, "DEAD_CLASS", "OldReport.java", 6) == 1);
      check("Main is not DEAD_CLASS (it has a main method)",
            count(issues, "DEAD_CLASS", "Main.java", 0) == 0);
      check("DEAD_CLASS is exactly 1 issue", count(issues, "DEAD_CLASS", null, 0) == 1);
      check("Bank.applyMonthlyFees DEEP_NESTING (line 65)",
            count(issues, "DEEP_NESTING", "Bank.java", 65) == 1
            && count(issues, "DEEP_NESTING", null, 0) == 1);
      check("ReportGenerator.generateFullReport LONG_METHOD (line 10)",
            count(issues, "LONG_METHOD", "ReportGenerator.java", 10) == 1
            && count(issues, "LONG_METHOD", null, 0) == 1);
      check("formatAmount DUPLICATE_CODE in TransactionLog (55) and ReportGenerator (69)",
            count(issues, "DUPLICATE_CODE", "TransactionLog.java", 55) == 1
            && count(issues, "DUPLICATE_CODE", "ReportGenerator.java", 69) == 1
            && count(issues, "DUPLICATE_CODE", null, 0) == 2);
      check("each duplicate names the other copy",
            message(issues, "DUPLICATE_CODE", "TransactionLog.java")
               .contains("ReportGenerator.formatAmount (ReportGenerator.java:69)")
            && message(issues, "DUPLICATE_CODE", "ReportGenerator.java")
               .contains("TransactionLog.formatAmount (TransactionLog.java:55)"));
      check("small identical bodies (getters such as getName) are not DUPLICATE_CODE",
            count(issues, "DUPLICATE_CODE", "Customer.java", 0) == 0);
      check("structural issues are all MANUAL", allManual(issues, structural));
   } // end testStructuralIssues

   private static void testResolution(File scratch) throws IOException
   {
      System.out.println("\n--- Dependency name resolution (scratch project) ---");
      File root = new File(scratch, "resolve-project");
      write(new File(root, "a/A.java"),
              "package a;\n"                                    // 1
            + "\n"                                              // 2
            + "import c.*;\n"                                   // 3
            + "\n"                                              // 4
            + "public class A {\n"                              // 5
            + "    private b.B fullName;      // fully qualified\n" // 6
            + "    private C viaWildcard;\n"                    // 7
            + "    private String text = \"D\"; // D only in a string\n" // 8
            + "    // D in a comment\n"                         // 9
            + "}\n"                                             // 10
            + "class A2 {\n"                                    // 11
            + "    private Outer.Inner nested;\n"               // 12
            + "}\n");                                           // 13
      write(new File(root, "a/Outer.java"),
            "package a;\npublic class Outer {\n    public static class Inner {\n    }\n}\n");
      write(new File(root, "b/B.java"), "package b;\npublic class B {\n}\n");
      write(new File(root, "c/C.java"),
            "package c;\npublic class C {\n    B notImported; // no import of b.B\n}\n");
      write(new File(root, "d/D.java"), "package d;\npublic class D {\n}\n");

      AnalysisResult result = ProjectAnalyzer.analyze(root, new File("rules/rules.csv"));
      GraphInterface<String> graph = result.getGraph();
      check("vertices a.A, a.A2, a.Outer, b.B, c.C, d.D (nested Inner is not a vertex): "
            + result.getClassKeys().getLength(),
            graph.getNumberOfVertices() == 6 && !result.getClassKeys().contains("a.Inner"));
      check("full name b.B -> edge a.A -> b.B", graph.hasEdge("a.A", "b.B"));
      check("wildcard import c.* -> edge a.A -> c.C", graph.hasEdge("a.A", "c.C"));
      check("second top-level class in A.java: Outer.Inner -> edge a.A2 -> a.Outer",
            graph.hasEdge("a.A2", "a.Outer") && !graph.hasEdge("a.A", "a.Outer"));
      check("\"D\" in a string and a comment -> no edge to d.D", graph.getInDegree("d.D") == 0);
      check("B in package c without an import -> no edge c.C -> b.B",
            !graph.hasEdge("c.C", "b.B"));
      check("exactly 3 edges", graph.getNumberOfEdges() == 3);
   } // end testResolution

   // ---------------------------------------------------------------

   private static int count(ListInterface<Issue> issues, String ruleId, String fileName, int line)
   {
      int total = 0;
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         if (issue.getRuleId().equals(ruleId)
             && ((fileName == null) || new File(issue.getFile()).getName().equals(fileName))
             && ((line == 0) || (issue.getLine() == line)))
            total++;
      } // end for
      return total;
   } // end count

   // Returns the message of the first matching issue, or "" if none.
   private static String message(ListInterface<Issue> issues, String ruleId, String fileName)
   {
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         if (issue.getRuleId().equals(ruleId)
             && new File(issue.getFile()).getName().equals(fileName))
            return issue.getMessage();
      } // end for
      return "";
   } // end message

   private static boolean allManual(ListInterface<Issue> issues, String[] ruleIds)
   {
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         for (int r = 0; r < ruleIds.length; r++)
         {
            if (issue.getRuleId().equals(ruleIds[r])
                && !issue.getFixMode().toString().equals("MANUAL"))
               return false;
         } // end for
      } // end for
      return true;
   } // end allManual

   private static boolean throwsIllegalState(GraphInterface<String> graph)
   {
      try
      {
         graph.getMigrationOrder();
         return false;
      }
      catch (IllegalStateException e)
      {
         return true;
      } // end try
   } // end throwsIllegalState

   private static String simple(String key)
   {
      return key.substring(key.lastIndexOf('.') + 1);
   } // end simple

   private static String simpleList(ListInterface<String> keys)
   {
      String result = "[";
      for (int position = 1; position <= keys.getLength(); position++)
         result = result + (position > 1 ? ", " : "") + simple(keys.getEntry(position));
      return result + "]";
   } // end simpleList

   private static void write(File file, String content) throws IOException
   {
      file.getParentFile().mkdirs();
      Files.writeString(file.toPath(), content, StandardCharsets.UTF_8);
   } // end write

   // Prints OK or ERROR for one check.
   private static void check(String description, boolean passed)
   {
      if (passed)
         System.out.println("OK    " + description);
      else
         System.out.println("ERROR " + description);
   } // end check
} // end AnalysisDemo
