package legacylift.test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.ListInterface;
import legacylift.analyze.Issue;
import legacylift.analyze.ProjectAnalyzer;
import legacylift.analyze.Rule;
import legacylift.analyze.RuleEngine;
import legacylift.analyze.RuleLoader;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;
import legacylift.scan.FileAnalyzer;
import legacylift.scan.FileSummary;
import legacylift.scan.FileWalker;

/** Measures the rule engine's accuracy on the legacy-bank sample against the
    answer key of planted issues stored in this class, in the style of
    LinkedBagDemo1 (OK/ERROR per check). Also tests RuleLoader, the
    name-resolution rules (triggerImport), and each built-in detector on
    small files written to a scratch folder.
    Comparison is by line: an expected "File.java:line" is found if at
    least one issue of the category's rule is on that line.
    Usage: java legacylift.test.AccuracyDemo [scratch-folder]
    Run from the LegacyLift project folder; the sample is found by SampleLocator.
    Original (LegacyLift). */
public class AccuracyDemo
{
   private static File sample; // Set in main by SampleLocator.find()
   private static final File RULES = new File("rules/rules.csv");

   // Answer key: the planted issues in legacy-bank, by File.java:line
   private static final String[] VECTOR_LINES = {          // legacy collections
      "Bank.java:4", "Bank.java:12", "Bank.java:26", "Bank.java:70",
      "Customer.java:3", "Customer.java:12", "Customer.java:32",
      "ReportGenerator.java:3", "ReportGenerator.java:18", "ReportGenerator.java:30",
      "OldReport.java:17"};
   private static final String[] HASHTABLE_LINES = {"DBUtil.java:8", "DBUtil.java:15"};
   private static final String[] STRINGBUFFER_LINES = {
      "DBUtil.java:30", "DateUtil.java:33", "ReportGenerator.java:11", "OldReport.java:9"};
   private static final String[] STACK_LINES = {"TransactionLog.java:5", "TransactionLog.java:13"};
   private static final String[] ENUMERATION_LINES = {"DBUtil.java:7", "DBUtil.java:31"};
   // Raw types: raw uses of Vector, Hashtable, Stack, and Enumeration are
   // counted under their own rule (above), so RAW_TYPE expects 1 line.
   private static final String[] RAW_TYPE_LINES = {"TransactionLog.java:12"};
   // Raw lines counted under their own rule; each must carry that rule's issue
   private static final String[] RAW_LEGACY_LINES = {
      "TransactionLog.java:13", "DBUtil.java:15", "DBUtil.java:31", "Bank.java:12",
      "Bank.java:26", "Bank.java:70", "Customer.java:12", "Customer.java:32",
      "ReportGenerator.java:18", "ReportGenerator.java:30", "OldReport.java:17"};
   private static final String[] DATE_LINES = {            // legacy dates
      "Bank.java:3", "Bank.java:13", "DateUtil.java:4", "DateUtil.java:11", "DateUtil.java:12",
      "DateUtil.java:15", "DateUtil.java:22", "DateUtil.java:27", "SavingsAccount.java:3",
      "SavingsAccount.java:11", "SavingsAccount.java:19", "Transaction.java:3",
      "Transaction.java:13", "Transaction.java:31"};
   private static final String[] CALENDAR_LINES = {
      "DateUtil.java:3", "DateUtil.java:16", "DateUtil.java:18", "DateUtil.java:28",
      "DateUtil.java:30", "DateUtil.java:31", "DateUtil.java:32"};
   private static final String[] INDEX_FOR_LINES = {       // index loops
      "Bank.java:52", "Bank.java:67", "Bank.java:71", "Customer.java:38",
      "ReportGenerator.java:26", "ReportGenerator.java:31", "TransactionLog.java:41"};
   private static final String[] FINALLY_CLOSE_LINES = {"DBUtil.java:46", "DBUtil.java:58"};
   // Structural issues;
   // reported at the class or method start line
   private static final String[] LONG_METHOD_LINES = {"ReportGenerator.java:10"};
   private static final String[] DEEP_NESTING_LINES = {"Bank.java:65"};
   private static final String[] CYCLE_LINES = {
      "Account.java:6", "TransactionLog.java:10", "Customer.java:8"};
   private static final String[] HIGH_IMPACT_LINES = {
      "Account.java:6", "DBUtil.java:13", "DateUtil.java:9"};
   private static final String[] DEAD_CLASS_LINES = {"OldReport.java:6"};
   private static final String[] DUPLICATE_CODE_LINES = {
      "TransactionLog.java:55", "ReportGenerator.java:69"};
   private static final String[] TABLE_RULES = {
      "VECTOR", "HASHTABLE", "STRINGBUFFER", "STACK", "ENUMERATION", "RAW_TYPE", "DATE",
      "CALENDAR", "INDEX_FOR", "FINALLY_CLOSE", "LONG_METHOD", "DEEP_NESTING", "CYCLE",
      "HIGH_IMPACT", "DEAD_CLASS", "DUPLICATE_CODE"};

   private static int totalMissed = 0;
   private static int totalFalseAlarms = 0;

   public static void main(String[] args) throws IOException
   {
      File scratch = (args.length > 0) ? new File(args[0])
                     : new File(System.getProperty("java.io.tmpdir"), "legacylift-rule-test");
      scratch.mkdirs();
      sample = SampleLocator.find();

      testRuleLoader(scratch);
      // Full pipeline (scan, rules, dependencies, structural checks)
      ListInterface<Issue> issues = ProjectAnalyzer.analyze(sample, RULES)
                                                   .getIssues();
      printIssues(issues);
      printAccuracyTable(issues);
      testTraps(issues);
      testNameResolution(scratch);
      testDetectors(scratch);
      testNeighborConditions(scratch);
      System.out.println("\nDone.");
   } // end main

   // ---------------------------------------------------------------

   private static void testRuleLoader(File scratch) throws IOException
   {
      System.out.println("--- RuleLoader ---");
      ListInterface<Rule> rules = RuleLoader.load(RULES);
      check("rules.csv loads 7 rules", rules.getLength() == 7);
      DictionaryInterface<String, ListInterface<Rule>> index = RuleLoader.indexByTrigger(rules);
      check("index has 7 triggers", index.getSize() == 7);
      check("index lookup \"Vector\" -> [VECTOR]", index.getValue("Vector").getLength() == 1
            && index.getValue("Vector").getEntry(1).getId().equals("VECTOR"));
      check("index lookup \"Foo\" -> null (no rule)", index.getValue("Foo") == null);
      Rule vector = index.getValue("Vector").getEntry(1);
      check("VECTOR fields: triggerImport java.util.Vector, ArrayList, CHECK, MEDIUM",
            vector.getTriggerImport().equals("java.util.Vector")
            && vector.getReplacement().equals("ArrayList")
            && vector.getFixMode().toString().equals("CHECK")
            && vector.getSeverity().toString().equals("MEDIUM"));

      String header = "id,trigger,triggerImport,prevToken,nextToken,replacement,"
                      + "requiredImport,severity,fixMode,description\n";
      File headerOnly = write(new File(scratch, "headerOnly.csv"), header);
      check("header-only file: 0 rules", RuleLoader.load(headerOnly).getLength() == 0);

      File quoted = write(new File(scratch, "quoted.csv"), header
                          + "Q1,Foo,,,,Bar,,LOW,SAFE,\"Has a comma, and \"\"quotes\"\"\"\n\n");
      ListInterface<Rule> quotedRules = RuleLoader.load(quoted);
      check("quoted field keeps comma and quotes: " + quotedRules.getEntry(1).getDescription(),
            quotedRules.getEntry(1).getDescription().equals("Has a comma, and \"quotes\""));

      checkLoadError(scratch, "badCount.csv", header + "X,Foo,,,,,,LOW,SAFE\n", "line 2");
      checkLoadError(scratch, "badSeverity.csv", header + "X,Foo,,,,,,HUGE,SAFE,d\n", "line 2");
      checkLoadError(scratch, "badFixMode.csv", header + "X,Foo,,,,,,LOW,AUTO,d\n", "line 2");
      checkLoadError(scratch, "badTrigger.csv", header + "X,Foo Bar,,,,,,LOW,SAFE,d\n", "line 2");
      checkLoadError(scratch, "duplicate.csv",
                     header + "X,Foo,,,,,,LOW,SAFE,d\nX,Bar,,,,,,LOW,SAFE,d\n", "line 3");
      checkLoadError(scratch, "badHeader.csv", "id,trigger\nX,Foo\n", "line 1");
      checkLoadError(scratch, "unclosed.csv", header + "X,Foo,,,,,,LOW,SAFE,\"oops\n", "line 2");
   } // end testRuleLoader

   private static void printIssues(ListInterface<Issue> issues)
   {
      System.out.println("\n--- All issues in " + sample.getPath() + " (" + issues.getLength()
                         + ") ---");
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         System.out.printf("   %-26s %-14s %-6s %-6s %s%n",
                           shortName(issue.getFile()) + ":" + issue.getLine() + ":"
                           + issue.getColumn(), issue.getRuleId(), issue.getSeverity(),
                           issue.getFixMode(), issue.getMessage());
      } // end for
   } // end printIssues

   private static void printAccuracyTable(ListInterface<Issue> issues)
   {
      System.out.println("\n--- Accuracy against the answer key (counted by line) ---");
      System.out.println("   Category      Rule           Expected  Found  Missed  False  "
                         + "Import lines  Issues");
      ListInterface<String> notes = new AList<>();
      row("Vector", "VECTOR", VECTOR_LINES, issues, notes);
      row("Hashtable", "HASHTABLE", HASHTABLE_LINES, issues, notes);
      row("StringBuffer", "STRINGBUFFER", STRINGBUFFER_LINES, issues, notes);
      row("Stack", "STACK", STACK_LINES, issues, notes);
      row("Enumeration", "ENUMERATION", ENUMERATION_LINES, issues, notes);
      row("Raw types", "RAW_TYPE", RAW_TYPE_LINES, issues, notes);
      row("Date", "DATE", DATE_LINES, issues, notes);
      row("Calendar", "CALENDAR", CALENDAR_LINES, issues, notes);
      row("Index loops", "INDEX_FOR", INDEX_FOR_LINES, issues, notes);
      row("Finally close", "FINALLY_CLOSE", FINALLY_CLOSE_LINES, issues, notes);
      row("Long method", "LONG_METHOD", LONG_METHOD_LINES, issues, notes);
      row("Deep nesting", "DEEP_NESTING", DEEP_NESTING_LINES, issues, notes);
      row("Cycle", "CYCLE", CYCLE_LINES, issues, notes);
      row("High impact", "HIGH_IMPACT", HIGH_IMPACT_LINES, issues, notes);
      row("Dead class", "DEAD_CLASS", DEAD_CLASS_LINES, issues, notes);
      row("Duplicate", "DUPLICATE_CODE", DUPLICATE_CODE_LINES, issues, notes);
      System.out.println("   Totals: missed " + totalMissed + ", false alarms " + totalFalseAlarms);
      for (int position = 1; position <= notes.getLength(); position++)
         System.out.println("   " + notes.getEntry(position));

      System.out.println("\n   Counting conventions:");
      System.out.println("   - One Issue per matching token. \"private Vector customers = new"
                         + " Vector();\" gives 2 issues but is 1 line,");
      System.out.println("     so the Issues column can be larger than Found.");
      System.out.println("   - Import lines are flagged (the rewriter must change them) and"
                         + " the answer key lists them too;");
      System.out.println("     the Import lines column shows how many found lines are imports.");
      System.out.println("   - Raw types: RAW_TYPE checks only List, ArrayList, Map, HashMap, Set,"
                         + " HashSet, Collection, and Iterator.");
      System.out.println("     Raw uses of Vector, Hashtable, Stack, and Enumeration ("
                         + RAW_LEGACY_LINES.length + " lines) are counted under their own"
                         + " rule,");
      System.out.println("     because replacing Vector with ArrayList is when type arguments"
                         + " get added.");
      System.out.println("   - FINALLY_CLOSE is reported at the close() call (lines 46 and 58),"
                         + " not at the finally keyword.");
      System.out.println("   - Date/Calendar: the answer key lists exact lines, including"
                         + " DateUtil.java:11.");
      System.out.println("   - Structural issues are reported at the class or method start line.");
      System.out.println("     CYCLE gives one issue per class in the cycle (3 for one cycle).");
      System.out.println("   - HIGH_IMPACT uses in-degree >= 5, so Account (5) and DateUtil (5)"
                         + " qualify along with the planted DBUtil (7).");

      check("no false alarms in any category", totalFalseAlarms == 0);
      check("nothing missed in any category", totalMissed == 0);
      String uncategorized = "";
      for (int position = 1; position <= issues.getLength(); position++)
      {
         String rule = issues.getEntry(position).getRuleId();
         boolean inTable = false;
         for (int r = 0; r < TABLE_RULES.length; r++)
         {
            if (TABLE_RULES[r].equals(rule))
               inTable = true;
         } // end for
         if (!inTable)
            uncategorized = uncategorized + " " + rule;
      } // end for
      check("every issue belongs to a table category" + uncategorized, uncategorized.isEmpty());
      int rawCovered = 0;
      for (int index = 0; index < RAW_LEGACY_LINES.length; index++)
      {
         if (hasCsvIssueOnLine(issues, RAW_LEGACY_LINES[index]))
            rawCovered++;
      } // end for
      check("all " + RAW_LEGACY_LINES.length + " raw legacy-class lines carry their own rule's"
            + " issue (VECTOR/HASHTABLE/STACK/ENUMERATION)",
            rawCovered == RAW_LEGACY_LINES.length);
   } // end printAccuracyTable

   // Prints one table row and records details for missed and false-alarm lines.
   private static void row(String category, String ruleId, String[] expectedLines,
                           ListInterface<Issue> issues, ListInterface<String> notes)
   {
      DictionaryInterface<String, Boolean> expected = new HashedDictionary<>();
      for (int index = 0; index < expectedLines.length; index++)
         expected.add(expectedLines[index], Boolean.TRUE);

      DictionaryInterface<String, Boolean> found = new HashedDictionary<>();
      ListInterface<String> foundOrder = new AList<>();
      int issueCount = 0;
      int importLines = 0;
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         if (!issue.getRuleId().equals(ruleId))
            continue;
         issueCount++;
         String key = shortName(issue.getFile()) + ":" + issue.getLine();
         if (!found.contains(key))
         {
            found.add(key, Boolean.TRUE);
            foundOrder.add(key);
            if (issue.getMessage().startsWith("import "))
               importLines++;
         } // end if
      } // end for

      ListInterface<String> missed = new AList<>();
      int coveredByCsvRule = 0;
      for (int index = 0; index < expectedLines.length; index++)
      {
         if (!found.contains(expectedLines[index]))
         {
            missed.add(expectedLines[index]);
            if (ruleId.equals("RAW_TYPE") && hasCsvIssueOnLine(issues, expectedLines[index]))
               coveredByCsvRule++;
         } // end if
      } // end for
      ListInterface<String> falseAlarms = new AList<>();
      for (int position = 1; position <= foundOrder.getLength(); position++)
      {
         if (!expected.contains(foundOrder.getEntry(position)))
            falseAlarms.add(foundOrder.getEntry(position));
      } // end for

      totalMissed = totalMissed + missed.getLength();
      totalFalseAlarms = totalFalseAlarms + falseAlarms.getLength();
      System.out.printf("   %-13s %-14s %8d  %5d  %6d  %5d  %12d  %6d%n", category, ruleId,
                        expectedLines.length, found.getSize(), missed.getLength(),
                        falseAlarms.getLength(), importLines, issueCount);
      if (!missed.isEmpty())
      {
         String note = category + " missed: " + join(missed);
         if (coveredByCsvRule > 0)
            note = note + "\n     -> " + coveredByCsvRule + " of " + missed.getLength()
                   + " missed lines ARE flagged on the same line by VECTOR/HASHTABLE/STACK/"
                   + "ENUMERATION (raw use of a legacy class)";
         notes.add(note);
      } // end if
      if (!falseAlarms.isEmpty())
         notes.add(category + " FALSE ALARMS: " + join(falseAlarms));
   } // end row

   private static void testTraps(ListInterface<Issue> issues)
   {
      System.out.println("\n--- False-positive traps ---");
      check("Main.java: 0 issues of any kind (comment line 9, string line 10)",
            countIssues(issues, "Main.java", null, 0) == 0);
      check("ReportGenerator.java:14 string \"  Date: \": no DATE issue",
            countIssues(issues, "ReportGenerator.java", "DATE", 14) == 0);
      check("DateUtil.java:7 Javadoc \"Date helpers ...\": no DATE issue",
            countIssues(issues, "DateUtil.java", "DATE", 7) == 0);
      check("Transaction self-reference is not a rule issue",
            countIssues(issues, "Transaction.java", null, 14) == 0);
   } // end testTraps

   private static void testNameResolution(File scratch) throws IOException
   {
      System.out.println("\n--- Name resolution (triggerImport) ---");
      File root = new File(scratch, "shadow-project/src");
      write(new File(root, "shop/Date.java"), "package shop;\npublic class Date {\n}\n");
      write(new File(root, "shop/StringBuffer.java"),
            "package shop;\npublic class StringBuffer {\n}\n");
      write(new File(root, "shop/Scheduler.java"),
              "package shop;\n"                                       // 1
            + "\n"                                                    // 2
            + "import java.util.*;\n"                                 // 3
            + "\n"                                                    // 4
            + "public class Scheduler {\n"                            // 5
            + "    private Date when = new Date();\n"                 // 6
            + "    private StringBuffer notes = new StringBuffer();\n" // 7
            + "    private Vector<String> names = new Vector<>();\n"  // 8
            + "}\n");                                                 // 9
      write(new File(root, "other/Uses.java"),
              "package other;\n"                                              // 1
            + "\n"                                                            // 2
            + "import java.util.*;\n"                                         // 3
            + "import shop.Date;\n"                                           // 4
            + "\n"                                                            // 5
            + "public class Uses {\n"                                         // 6
            + "    private Date mine = new Date();\n"                         // 7
            + "    private java.util.Date theirs = new java.util.Date();\n"   // 8
            + "    private StringBuffer text = new StringBuffer();\n"         // 9
            + "}\n");                                                         // 10
      write(new File(root, "other/Imports.java"),
              "package other;\n"                          // 1
            + "\n"                                        // 2
            + "import java.util.Date;\n"                  // 3
            + "\n"                                        // 4
            + "public class Imports {\n"                  // 5
            + "    private Date d = new Date();\n"        // 6
            + "}\n");                                     // 7

      ListInterface<Issue> issues = scanProject(root, RULES);
      check("shop.Scheduler: own class Date + import java.util.*  ->  0 DATE issues",
            countIssues(issues, "Scheduler.java", "DATE", 0) == 0);
      check("shop.Scheduler: own class StringBuffer (java.lang name)  ->  0 STRINGBUFFER issues",
            countIssues(issues, "Scheduler.java", "STRINGBUFFER", 0) == 0);
      check("shop.Scheduler: Vector via java.util.* with no project Vector  ->  2 VECTOR (line 8)",
            countIssues(issues, "Scheduler.java", "VECTOR", 8) == 2
            && countIssues(issues, "Scheduler.java", "VECTOR", 0) == 2);
      check("other.Uses: import shop.Date beats java.util.*  ->  no DATE on line 7",
            countIssues(issues, "Uses.java", "DATE", 7) == 0);
      check("other.Uses: fully qualified java.util.Date  ->  2 DATE on line 8",
            countIssues(issues, "Uses.java", "DATE", 8) == 2);
      check("other.Uses: StringBuffer, no own class in package other  ->  2 STRINGBUFFER",
            countIssues(issues, "Uses.java", "STRINGBUFFER", 9) == 2);
      check("other.Imports: import java.util.Date  ->  DATE on line 3 (import) and 2 on line 6",
            countIssues(issues, "Imports.java", "DATE", 3) == 1
            && countIssues(issues, "Imports.java", "DATE", 6) == 2);
      check("project Date.java and StringBuffer.java declarations are not flagged",
            countIssues(issues, "Date.java", null, 0) == 0
            && countIssues(issues, "StringBuffer.java", null, 0) == 0);
   } // end testNameResolution

   private static void testDetectors(File scratch) throws IOException
   {
      System.out.println("\n--- Built-in detectors on a test file ---");
      File root = new File(scratch, "detector-project");
      write(new File(root, "Detectors.java"),
              "import java.util.*;\n"                                                     // 1
            + "public class Detectors {\n"                                                // 2
            + "    void a(List<String> xs, List<String> ys) {\n"                          // 3
            + "        for (int i = 0; i < xs.size(); i++) { System.out.println(xs.get(i)); }\n" // 4
            + "        for (int i = 0; i < xs.size(); i++) { System.out.println(i + xs.get(i)); }\n" // 5
            + "        for (int i = 0; i < xs.size(); i++) { System.out.println(ys.get(i)); }\n" // 6
            + "        for (int i = 0; i < xs.size(); i++) System.out.println(xs.get(i));\n" // 7
            + "        for (int i = 1; i < xs.size(); i++) { xs.get(i); }\n"              // 8
            + "        List<String> ok = new ArrayList<>();\n"                            // 9
            + "        List raw = new ArrayList();\n"                                     // 10
            + "        Map<String, List> half = null;\n"                                  // 11
            + "        List.of(\"a\");\n"                                                 // 12
            + "        Object o = (List) raw;\n"                                          // 13
            + "    }\n"                                                                   // 14
            + "    void b(java.io.Reader r) throws java.io.IOException {\n"               // 15
            + "        try { r.read(); } finally { r.close(); }\n"                        // 16
            + "        try { r.read(); } catch (Exception e) { r.close(); }\n"            // 17
            + "    }\n"                                                                   // 18
            + "}\n");                                                                     // 19
      ListInterface<Issue> issues = scanProject(root, RULES);
      check("INDEX_FOR on lines 4 and 7 only: " + lines(issues, "INDEX_FOR"),
            lines(issues, "INDEX_FOR").equals("4 7"));
      System.out.println("      (5: i used alone, 6: different list, 8: starts at 1)");
      check("RAW_TYPE on lines 10, 10, 11, 13 only: " + lines(issues, "RAW_TYPE"),
            lines(issues, "RAW_TYPE").equals("10 10 11 13"));
      System.out.println("      (3, 9: have <...>; 12: List.of call)");
      check("FINALLY_CLOSE on line 16 only (17 is in catch): " + lines(issues, "FINALLY_CLOSE"),
            lines(issues, "FINALLY_CLOSE").equals("16"));
   } // end testDetectors

   private static void testNeighborConditions(File scratch) throws IOException
   {
      System.out.println("\n--- prevToken / nextToken conditions ---");
      String header = "id,trigger,triggerImport,prevToken,nextToken,replacement,"
                      + "requiredImport,severity,fixMode,description\n";
      File rules = write(new File(scratch, "neighbor-rules.csv"), header
                         + "NEXT_PAREN,Foo,,,(,Bar,,LOW,SAFE,Foo only before (\n"
                         + "AFTER_NEW,Baz,,new,,Qux,,LOW,SAFE,Baz only after new\n");
      File root = new File(scratch, "neighbor-project");
      write(new File(root, "T.java"),
              "class T {\n"                      // 1
            + "    Foo a;\n"                     // 2
            + "    void m() { Foo(1); }\n"       // 3
            + "    Baz b = new Baz();\n"         // 4
            + "}\n");                            // 5
      ListInterface<Issue> issues = scanProject(root, rules);
      check("nextToken \"(\": Foo flagged on line 3, not line 2: " + lines(issues, "NEXT_PAREN"),
            lines(issues, "NEXT_PAREN").equals("3"));
      check("prevToken \"new\": one Baz flagged on line 4: " + lines(issues, "AFTER_NEW"),
            lines(issues, "AFTER_NEW").equals("4"));
   } // end testNeighborConditions

   // ---------------------------------------------------------------

   // Runs the full pipeline: walk, analyze, index classes, load rules, scan.
   private static ListInterface<Issue> scanProject(File root, File rulesFile) throws IOException
   {
      ListInterface<File> files = FileWalker.findJavaFiles(root);
      ListInterface<FileSummary> summaries = new AList<>();
      for (int position = 1; position <= files.getLength(); position++)
         summaries.add(FileAnalyzer.analyze(files.getEntry(position)));

      RuleEngine engine = new RuleEngine(RuleLoader.indexByTrigger(RuleLoader.load(rulesFile)),
                                         RuleEngine.indexDeclaredClasses(summaries));
      ListInterface<Issue> all = new AList<>();
      for (int position = 1; position <= summaries.getLength(); position++)
      {
         ListInterface<Issue> fileIssues = engine.scan(summaries.getEntry(position));
         for (int i = 1; i <= fileIssues.getLength(); i++)
            all.add(fileIssues.getEntry(i));
      } // end for
      return all;
   } // end scanProject

   // Counts issues in a file, optionally for one rule (null = any) and one line (0 = any).
   private static int countIssues(ListInterface<Issue> issues, String fileName, String ruleId,
                                  int line)
   {
      int count = 0;
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         if (shortName(issue.getFile()).equals(fileName)
             && ((ruleId == null) || issue.getRuleId().equals(ruleId))
             && ((line == 0) || (issue.getLine() == line)))
            count++;
      } // end for
      return count;
   } // end countIssues

   private static boolean hasCsvIssueOnLine(ListInterface<Issue> issues, String fileAndLine)
   {
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         String key = shortName(issue.getFile()) + ":" + issue.getLine();
         String rule = issue.getRuleId();
         boolean csvRule = rule.equals("VECTOR") || rule.equals("HASHTABLE")
                           || rule.equals("STACK") || rule.equals("ENUMERATION");
         if (csvRule && key.equals(fileAndLine))
            return true;
      } // end for
      return false;
   } // end hasCsvIssueOnLine

   // Returns the lines of a rule's issues, such as "4 7".
   private static String lines(ListInterface<Issue> issues, String ruleId)
   {
      String result = "";
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         if (issue.getRuleId().equals(ruleId))
            result = result + (result.isEmpty() ? "" : " ") + issue.getLine();
      } // end for
      return result;
   } // end lines

   private static void checkLoadError(File scratch, String fileName, String content,
                                      String expectedPlace) throws IOException
   {
      File csv = write(new File(scratch, fileName), content);
      String message = null;
      try
      {
         RuleLoader.load(csv);
      }
      catch (IllegalArgumentException e)
      {
         message = e.getMessage();
      } // end try
      check(fileName + " rejected at " + expectedPlace + ": " + message,
            (message != null) && message.contains(expectedPlace));
   } // end checkLoadError

   private static String shortName(String path)
   {
      return new File(path).getName();
   } // end shortName

   private static String join(ListInterface<String> aList)
   {
      String result = "";
      for (int position = 1; position <= aList.getLength(); position++)
         result = result + (position > 1 ? ", " : "") + aList.getEntry(position);
      return result;
   } // end join

   private static File write(File file, String content) throws IOException
   {
      file.getParentFile().mkdirs();
      Files.writeString(file.toPath(), content, StandardCharsets.UTF_8);
      return file;
   } // end write

   // Prints OK or ERROR for one check.
   private static void check(String description, boolean passed)
   {
      if (passed)
         System.out.println("OK    " + description);
      else
         System.out.println("ERROR " + description);
   } // end check
} // end AccuracyDemo
