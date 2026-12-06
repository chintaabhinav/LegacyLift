package legacylift.test;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.scan.FileAnalyzer;
import legacylift.scan.FileSummary;
import legacylift.scan.FileWalker;
import legacylift.scan.Token;
import legacylift.scan.TokenType;
import legacylift.scan.Tokenizer;

/** A demo driver for the scan layer (FileWalker, Tokenizer, FileAnalyzer),
    in the style of LinkedBagDemo1. Runs FileAnalyzer on every file in
    the legacy-bank sample (found by SampleLocator), prints a summary per file, and checks the results
    against the issues planted in the sample. Also tests the tokenizer
    on tricky input, the folder-skipping rules, and unbalanced braces.
    Usage: java legacylift.test.FileAnalyzerDemo [scratch-folder]
    Test files are written to scratch-folder (default: a folder in the
    system temp directory). Run from the LegacyLift project folder.
    Original (LegacyLift). */
public class FileAnalyzerDemo
{
   private static File sample; // Set in main by SampleLocator.find()

   public static void main(String[] args) throws IOException
   {
      File scratch = (args.length > 0) ? new File(args[0])
                     : new File(System.getProperty("java.io.tmpdir"), "legacylift-scan-test");
      scratch.mkdirs();
      sample = SampleLocator.find();

      ListInterface<FileSummary> summaries = testWalkerOnSample();
      printSummaries(summaries);
      testPlantedIssues(summaries);
      testTokenizer();
      testTrickyStructure();
      testWalkerSkipping(scratch);
      testUnbalancedBraces(scratch);
      System.out.println("\nDone.");
   } // end main

   // ---------------------------------------------------------------

   private static ListInterface<FileSummary> testWalkerOnSample() throws IOException
   {
      System.out.println("--- FileWalker on " + sample.getPath() + " ---");
      ListInterface<File> files = FileWalker.findJavaFiles(sample);
      check("found 11 .java files", files.getLength() == 11);

      ListInterface<FileSummary> summaries = new AList<>();
      for (int position = 1; position <= files.getLength(); position++)
         summaries.add(FileAnalyzer.analyze(files.getEntry(position)));

      boolean noErrors = true;
      for (int position = 1; position <= summaries.getLength(); position++)
      {
         if (!summaries.getEntry(position).getErrors().isEmpty())
            noErrors = false;
      } // end for
      check("no brace errors in any sample file", noErrors);
      return summaries;
   } // end testWalkerOnSample

   private static void printSummaries(ListInterface<FileSummary> summaries)
   {
      System.out.println("\n--- Summary per file ---");
      for (int position = 1; position <= summaries.getLength(); position++)
      {
         FileSummary summary = summaries.getEntry(position);
         System.out.println(new File(summary.getFileName()).getName()
                            + "  package " + summary.getPackageName()
                            + "  identifiers " + summary.getIdentifiers().getLength()
                            + "  errors " + summary.getErrors().getLength());
         if (!summary.getImports().isEmpty())
            System.out.println("   imports " + join(summary.getImports()));
         ListInterface<FileSummary.ClassInfo> classes = summary.getClasses();
         for (int c = 1; c <= classes.getLength(); c++)
         {
            FileSummary.ClassInfo info = classes.getEntry(c);
            System.out.println("   class " + info.getName() + " (lines "
                               + info.getStartLine() + "-" + info.getEndLine() + ")");
         } // end for
         ListInterface<FileSummary.MethodInfo> methods = summary.getMethods();
         for (int m = 1; m <= methods.getLength(); m++)
         {
            FileSummary.MethodInfo info = methods.getEntry(m);
            System.out.println("      " + info.getMethodName() + "  lines "
                               + info.getStartLine() + "-" + info.getEndLine()
                               + " (" + info.getLineCount() + ")  depth "
                               + info.getMaxNestingDepth());
         } // end for
      } // end for
   } // end printSummaries

   private static void testPlantedIssues(ListInterface<FileSummary> summaries)
   {
      System.out.println("\n--- Checks against the planted issues ---");
      FileSummary main = find(summaries, "Main.java");
      check("Main: \"Vector\" (comment line 9, string line 10) is NOT an identifier",
            !main.getIdentifiers().contains("Vector"));
      check("Main: has no imports", main.getImports().isEmpty());

      FileSummary.MethodInfo fees = findMethod(find(summaries, "Bank.java"), "applyMonthlyFees");
      check("Bank.applyMonthlyFees: nesting depth 6 (got " + fees.getMaxNestingDepth() + ")",
            fees.getMaxNestingDepth() == 6);
      check("Bank.applyMonthlyFees: lines 65-85",
            fees.getStartLine() == 65 && fees.getEndLine() == 85);

      FileSummary.MethodInfo report =
         findMethod(find(summaries, "ReportGenerator.java"), "generateFullReport");
      check("ReportGenerator.generateFullReport: 58 lines (got " + report.getLineCount() + ")",
            report.getLineCount() == 58);
      check("ReportGenerator.generateFullReport: lines 10-67",
            report.getStartLine() == 10 && report.getEndLine() == 67);

      FileSummary.MethodInfo formatLog =
         findMethod(find(summaries, "TransactionLog.java"), "formatAmount");
      FileSummary.MethodInfo formatReport =
         findMethod(find(summaries, "ReportGenerator.java"), "formatAmount");
      check("formatAmount: identical normalized bodies in TransactionLog and ReportGenerator",
            formatLog.getNormalizedBody().equals(formatReport.getNormalizedBody()));
      check("formatAmount: TransactionLog lines 55-66, ReportGenerator lines 69-80",
            formatLog.getStartLine() == 55 && formatLog.getEndLine() == 66
            && formatReport.getStartLine() == 69 && formatReport.getEndLine() == 80);
      System.out.println("      normalized body starts: \""
                         + formatLog.getNormalizedBody().substring(0, 60) + "...\"");
      FileSummary.MethodInfo summaryMethod =
         findMethod(find(summaries, "TransactionLog.java"), "summary");
      check("a different method (TransactionLog.summary) has a different body",
            !summaryMethod.getNormalizedBody().equals(formatLog.getNormalizedBody()));

      FileSummary transaction = find(summaries, "Transaction.java");
      check("Transaction: identifiers include \"Transaction\" (self-reference visible)",
            transaction.getIdentifiers().contains("Transaction"));

      FileSummary bank = find(summaries, "Bank.java");
      check("Bank: package com.legacybank, imports [java.util.Date, java.util.Vector]",
            bank.getPackageName().equals("com.legacybank")
            && join(bank.getImports()).equals("java.util.Date, java.util.Vector"));
      check("Bank: identifiers include Vector, DBUtil, DateUtil",
            bank.getIdentifiers().contains("Vector") && bank.getIdentifiers().contains("DBUtil")
            && bank.getIdentifiers().contains("DateUtil"));
      FileSummary.MethodInfo constructor = findMethod(bank, "Bank");
      check("Bank: constructor detected as method Bank, lines 16-20",
            constructor != null && constructor.getStartLine() == 16
            && constructor.getEndLine() == 20);
      check("Bank: 9 methods (constructor + 8)", bank.getMethods().getLength() == 9);
      check("Bank: class Bank spans lines 9-86 (closing brace is the last line)",
            bank.getClasses().getLength() == 1
            && bank.getClasses().getEntry(1).getStartLine() == 9
            && bank.getClasses().getEntry(1).getEndLine() == 86);
   } // end testPlantedIssues

   private static void testTokenizer() throws IOException
   {
      System.out.println("\n--- Tokenizer ---");
      int line9Tokens = 0;
      Token line10String = null;
      try (Tokenizer tokens = new Tokenizer(new File(sample,
                                                     "src/com/legacybank/Main.java")))
      {
         while (tokens.hasNext())
         {
            Token token = tokens.next();
            if (token.getLine() == 9)
               line9Tokens++;
            if ((token.getLine() == 10) && (token.getType() == TokenType.STRING_LITERAL))
               line10String = token;
         } // end while
      } // end try
      check("Main.java line 9 (a comment) produces 0 tokens", line9Tokens == 0);
      check("Main.java line 10: the string is ONE token: " + line10String,
            (line10String != null) && line10String.getText().contains("Vector"));

      String source = "x = \"a { } // not a comment\"; char c = '}'; char q = '\\''; /* { */\n"
                      + "String t = \"\"\"\n  text { block\n  \"\"\"; n = 1.5e-3 + 0xFF + 10_000L;\n"
                      + "s = \"esc \\\" quote\"; if (a == b) return;";
      String expected = "IDENTIFIER:x SYMBOL:= STRING_LITERAL:\"a { } // not a comment\" SYMBOL:; "
                      + "KEYWORD:char IDENTIFIER:c SYMBOL:= CHAR_LITERAL:'}' SYMBOL:; "
                      + "KEYWORD:char IDENTIFIER:q SYMBOL:= CHAR_LITERAL:'\\'' SYMBOL:; "
                      + "IDENTIFIER:String IDENTIFIER:t SYMBOL:= "
                      + "STRING_LITERAL:\"\"\"\n  text { block\n  \"\"\" SYMBOL:; "
                      + "IDENTIFIER:n SYMBOL:= NUMBER:1.5e-3 SYMBOL:+ NUMBER:0xFF SYMBOL:+ "
                      + "NUMBER:10_000L SYMBOL:; "
                      + "IDENTIFIER:s SYMBOL:= STRING_LITERAL:\"esc \\\" quote\" SYMBOL:; "
                      + "KEYWORD:if SYMBOL:( IDENTIFIER:a SYMBOL:= SYMBOL:= IDENTIFIER:b "
                      + "SYMBOL:) KEYWORD:return SYMBOL:;";
      String actual = describeTokens(source);
      check("tricky input: strings, chars, text block, escapes, numbers, comments",
            actual.equals(expected));
      if (!actual.equals(expected))
         System.out.println("      got: " + actual);

      Token last = lastToken("a\n  bb\n\tccc");
      check("line and column of the last token are 3:2", last.getLine() == 3
            && last.getColumn() == 2);
      try (Tokenizer empty = new Tokenizer(new StringReader(""));
           Tokenizer onlyComments = new Tokenizer(new StringReader("// one\n/* two\n three */")))
      {
         check("empty source has no tokens", !empty.hasNext());
         check("only comments has no tokens", !onlyComments.hasNext());
      } // end try
   } // end testTokenizer

   private static void testTrickyStructure() throws IOException
   {
      System.out.println("\n--- FileAnalyzer on tricky structure ---");
      String source =
           "package demo.tricky;\n"                                                    // 1
         + "\n"                                                                        // 2
         + "import java.util.Comparator;\n"                                            // 3
         + "import static java.lang.Math.max;\n"                                       // 4
         + "\n"                                                                        // 5
         + "public abstract class Tricky {\n"                                          // 6
         + "    private String s = \"not { a brace\";\n"                               // 7
         + "    private char c = '{';\n"                                               // 8
         + "    private Class<?> k = Tricky.class;   // not a class declaration\n"     // 9
         + "    @SuppressWarnings(\"unchecked\")\n"                                    // 10
         + "    public Tricky(int x) throws IllegalStateException, java.io.IOException {\n" // 11
         + "        Runnable r = () -> { System.out.println(\"}\"); };\n"              // 12
         + "    }\n"                                                                   // 13
         + "    public abstract void noBody(int y);\n"                                 // 14
         + "    public <T> T pick(T a, T b) {\n"                                       // 15
         + "        Comparator<String> byLength = new Comparator<String>() {\n"        // 16
         + "            public int compare(String p, String q) {\n"                    // 17
         + "                return p.length() - q.length();\n"                         // 18
         + "            }\n"                                                           // 19
         + "        };\n"                                                              // 20
         + "        return a;\n"                                                       // 21
         + "    }\n"                                                                   // 22
         + "    interface Inner {\n"                                                   // 23
         + "        void m();\n"                                                       // 24
         + "        default int twice(int v) { return v * 2; }\n"                      // 25
         + "    }\n"                                                                   // 26
         + "}\n";                                                                      // 27
      FileSummary summary = FileAnalyzer.analyze(new StringReader(source), "Tricky.java");

      check("no brace errors (braces in strings/chars ignored)", summary.getErrors().isEmpty());
      check("package demo.tricky", summary.getPackageName().equals("demo.tricky"));
      check("imports: java.util.Comparator, static java.lang.Math.max",
            join(summary.getImports()).equals("java.util.Comparator, static java.lang.Math.max"));
      check("classes: Tricky 6-27, Inner 23-26 (Tricky.class and anonymous class not listed): "
            + describeClasses(summary),
            describeClasses(summary).equals("Tricky 6-27, Inner 23-26"));
      check("methods: Tricky.Tricky 11-13 d1, Tricky.pick 15-22 d2, Tricky.compare 17-19 d0, "
            + "Inner.twice 25-25 d0", describeMethods(summary).equals(
            "Tricky.Tricky 11-13 d1, Tricky.pick 15-22 d2, Tricky.compare 17-19 d0, "
            + "Inner.twice 25-25 d0"));
      if (!describeMethods(summary).equals("Tricky.Tricky 11-13 d1, Tricky.pick 15-22 d2, "
                                           + "Tricky.compare 17-19 d0, Inner.twice 25-25 d0"))
         System.out.println("      got: " + describeMethods(summary));
      check("abstract method noBody and interface method m (no body) are not listed",
            findMethod(summary, "noBody") == null && findMethod(summary, "m") == null);
      check("annotation SuppressWarnings(...) is not a method",
            findMethod(summary, "SuppressWarnings") == null);
   } // end testTrickyStructure

   private static void testWalkerSkipping(File scratch) throws IOException
   {
      System.out.println("\n--- FileWalker skipping rules ---");
      File root = new File(scratch, "walker-test");
      write(new File(root, "A.java"), "class A {}");
      write(new File(root, "notes.txt"), "not java");
      write(new File(root, ".hidden/H.java"), "class H {}");
      write(new File(root, "bin/B.java"), "class B {}");
      write(new File(root, "build/C.java"), "class C {}");
      write(new File(root, "out/D.java"), "class D {}");
      write(new File(root, "target/E.java"), "class E {}");
      write(new File(root, "deep/a/b/c/d/Deep.java"), "class Deep {}");
      write(new File(root, "deep/a/b/c/d/readme.md"), "not java");

      ListInterface<File> found = FileWalker.findJavaFiles(root);
      String names = "";
      for (int position = 1; position <= found.getLength(); position++)
         names = names + (position > 1 ? ", " : "") + found.getEntry(position).getName();
      check("finds only A.java and deep/a/b/c/d/Deep.java (got " + names + ")",
            names.equals("A.java, Deep.java"));
      check("not a folder throws IllegalArgumentException",
            throwsException(() -> FileWalker.findJavaFiles(new File(root, "A.java")),
                            IllegalArgumentException.class));
      check("null throws IllegalArgumentException",
            throwsException(() -> FileWalker.findJavaFiles(null), IllegalArgumentException.class));
   } // end testWalkerSkipping

   private static void testUnbalancedBraces(File scratch) throws IOException
   {
      System.out.println("\n--- Unbalanced braces (files in " + scratch + ") ---");
      File extra = new File(scratch, "Unbalanced1.java");
      write(extra, "public class Unbalanced1 {\n"   // 1
                 + "    void a() {\n"               // 2
                 + "        if (true) {\n"          // 3
                 + "        }\n"                    // 4
                 + "    }\n"                        // 5
                 + "}\n"                            // 6
                 + "}\n");                          // 7 extra
      FileSummary first = FileAnalyzer.analyze(extra);
      check("extra '}' reported at line 7: " + join(first.getErrors()),
            first.getErrors().getLength() == 1
            && first.getErrors().getEntry(1).startsWith("Line 7:"));
      check("the rest of the file is still analyzed (method a, lines 2-5)",
            findMethod(first, "a") != null && findMethod(first, "a").getEndLine() == 5);

      File truncated = new File(scratch, "Unbalanced2.java");
      write(truncated, "public class Unbalanced2 {\n"  // 1
                     + "    void a() {\n"              // 2
                     + "        if (true) {\n"         // 3
                     + "            int x = 1;\n");    // 4 (file ends early)
      FileSummary second = FileAnalyzer.analyze(truncated);
      check("3 unclosed '{' reported, innermost first: lines 3, 2, 1: " + join(second.getErrors()),
            second.getErrors().getLength() == 3
            && second.getErrors().getEntry(1).startsWith("Line 3:")
            && second.getErrors().getEntry(2).startsWith("Line 2:")
            && second.getErrors().getEntry(3).startsWith("Line 1:"));
      check("unclosed method a has end line 0", findMethod(second, "a").getEndLine() == 0);
   } // end testUnbalancedBraces

   // ---------------------------------------------------------------

   private static FileSummary find(ListInterface<FileSummary> summaries, String fileName)
   {
      for (int position = 1; position <= summaries.getLength(); position++)
      {
         FileSummary summary = summaries.getEntry(position);
         if (new File(summary.getFileName()).getName().equals(fileName))
            return summary;
      } // end for
      throw new IllegalStateException("No summary for " + fileName);
   } // end find

   // Returns the first method with the given name, or null if none.
   private static FileSummary.MethodInfo findMethod(FileSummary summary, String name)
   {
      ListInterface<FileSummary.MethodInfo> methods = summary.getMethods();
      for (int position = 1; position <= methods.getLength(); position++)
      {
         if (methods.getEntry(position).getMethodName().equals(name))
            return methods.getEntry(position);
      } // end for
      return null;
   } // end findMethod

   private static String describeTokens(String source) throws IOException
   {
      StringBuilder result = new StringBuilder();
      try (Tokenizer tokens = new Tokenizer(new StringReader(source)))
      {
         while (tokens.hasNext())
         {
            Token token = tokens.next();
            if (result.length() > 0)
               result.append(' ');
            result.append(token.getType()).append(':').append(token.getText());
         } // end while
      } // end try
      return result.toString();
   } // end describeTokens

   private static Token lastToken(String source) throws IOException
   {
      Token last = null;
      try (Tokenizer tokens = new Tokenizer(new StringReader(source)))
      {
         while (tokens.hasNext())
            last = tokens.next();
      } // end try
      return last;
   } // end lastToken

   private static String describeClasses(FileSummary summary)
   {
      String result = "";
      ListInterface<FileSummary.ClassInfo> classes = summary.getClasses();
      for (int position = 1; position <= classes.getLength(); position++)
      {
         FileSummary.ClassInfo info = classes.getEntry(position);
         result = result + (position > 1 ? ", " : "") + info.getName() + " "
                  + info.getStartLine() + "-" + info.getEndLine();
      } // end for
      return result;
   } // end describeClasses

   private static String describeMethods(FileSummary summary)
   {
      String result = "";
      ListInterface<FileSummary.MethodInfo> methods = summary.getMethods();
      for (int position = 1; position <= methods.getLength(); position++)
      {
         FileSummary.MethodInfo info = methods.getEntry(position);
         result = result + (position > 1 ? ", " : "") + info.getClassName() + "."
                  + info.getMethodName() + " " + info.getStartLine() + "-"
                  + info.getEndLine() + " d" + info.getMaxNestingDepth();
      } // end for
      return result;
   } // end describeMethods

   private static String join(ListInterface<String> aList)
   {
      String result = "";
      for (int position = 1; position <= aList.getLength(); position++)
         result = result + (position > 1 ? ", " : "") + aList.getEntry(position);
      return result;
   } // end join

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
} // end FileAnalyzerDemo
