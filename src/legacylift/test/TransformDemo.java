package legacylift.test;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.ListInterface;
import legacylift.analyze.AnalysisResult;
import legacylift.analyze.FixMode;
import legacylift.analyze.ProjectAnalyzer;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;
import legacylift.plan.MigrationPlan;
import legacylift.plan.MigrationPlanner;
import legacylift.plan.RankedTask;
import legacylift.scan.FileWalker;
import legacylift.transform.CompileResult;
import legacylift.transform.FileEdit;
import legacylift.transform.Preview;
import legacylift.transform.TaskStatus;
import legacylift.transform.TransformSession;

/** A demo driver for the rewriter and undo/redo (TransformSession), in the
    style of LinkedBagDemo1. On the legacy-bank sample (found by SampleLocator) it applies every SAFE fix
    and checks the copy still compiles, applies each CHECK fix and checks
    which are kept and which are reverted, checks that undo restores the
    exact original text and redo reapplies it, checks the no-compiler (JRE)
    case, exports the result, and checks the original project is unchanged
    byte for byte.
    Usage: java legacylift.test.TransformDemo [scratch-folder]
    Run from the LegacyLift project folder (with a JDK, for the compiler).
    Original (LegacyLift). */
public class TransformDemo
{
   private static File SAMPLE; // Set in main by SampleLocator.find()
   private static final File RULES = new File("rules/rules.csv");
   private static final String PKG = "com.legacybank.";

   public static void main(String[] args) throws IOException
   {
      File scratch = (args.length > 0) ? new File(args[0])
                     : new File(System.getProperty("java.io.tmpdir"), "legacylift-transform-test");
      scratch.mkdirs();
      SAMPLE = SampleLocator.find();

      DictionaryInterface<String, byte[]> originalBytes = snapshot(SAMPLE);
      AnalysisResult result = ProjectAnalyzer.analyze(SAMPLE, RULES);
      MigrationPlan plan = MigrationPlanner.plan(result);
      TransformSession session = new TransformSession(plan, SAMPLE, RULES);

      testTasksAndPreview(session);
      DictionaryInterface<String, String> before = readAll(session.getWorkingRoot());
      testSafe(session);
      testCheck(session);
      testUndoRedo(session, before);
      testNoCompiler(plan);
      testExport(session, scratch);
      System.out.println("\n--- Original project ---");
      check("every file of " + SAMPLE.getPath() + " is unchanged byte for byte ("
            + originalBytes.getSize() + " files)", sameBytes(originalBytes, snapshot(SAMPLE)));
      System.out.println("\nDone.");
   } // end main

   private static void testTasksAndPreview(TransformSession session) throws IOException
   {
      System.out.println("--- Fixable tasks and preview ---");
      ListInterface<RankedTask> tasks = session.getFixableTasks();
      int safe = 0;
      int checkTasks = 0;
      for (int t = 1; t <= tasks.getLength(); t++)
      {
         RankedTask task = tasks.getEntry(t);
         if (task.getFixMode() == FixMode.SAFE)
            safe++;
         else if (task.getFixMode() == FixMode.CHECK)
            checkTasks++;
         System.out.printf("   %-6s %-16s %-12s x%d  %s%n", task.getFixMode(), simple(task),
                           task.getRuleId(), task.getOccurrences(),
                           session.getStatus(task).getLabel());
      } // end for
      check("4 SAFE tasks (StringBuffer in 4 classes) and 5 CHECK tasks", safe == 4
            && checkTasks == 5 && tasks.getLength() == 9);
      check("compiler available (running on a JDK)", session.isCompilerAvailable());
      check("no working copy until first use", !session.hasWorkingCopy());

      RankedTask oldReportSafe = find(session, "OldReport", "STRINGBUFFER");
      Preview preview = session.preview(oldReportSafe);
      String working = session.getWorkingRoot().getCanonicalPath();
      String temp = new File(System.getProperty("java.io.tmpdir")).getCanonicalPath();
      check("first preview makes the working copy, in the temp folder (not the project): "
            + working, session.hasWorkingCopy() && working.startsWith(temp)
            && !working.startsWith(SAMPLE.getCanonicalPath()));
      check("preview OldReport STRINGBUFFER: line 9 becomes StringBuilder; changed line [9]",
            preview.getBefore().contains("StringBuffer sb = new StringBuffer();")
            && preview.getAfter().contains("StringBuilder sb = new StringBuilder();")
            && !preview.getAfter().contains("StringBuffer")
            && preview.getBeforeLines().getLength() == 1 && preview.getBeforeLines().getEntry(1) == 9);
      check("preview does not change the file",
            read(preview.getFile()).equals(preview.getBefore()));

      Preview vector = session.preview(find(session, "Customer", "VECTOR"));
      check("preview Customer VECTOR rewrites the import line too (import java.util.ArrayList;)",
            vector.getAfter().contains("import java.util.ArrayList;")
            && !vector.getAfter().contains("java.util.Vector")
            && vector.getAfter().contains("private ArrayList accounts = new ArrayList();"));
      Preview qualified = session.preview(find(session, "OldReport", "VECTOR"));
      check("preview OldReport VECTOR rewrites the full name and adds no import",
            qualified.getAfter().contains("java.util.ArrayList sections = new java.util.ArrayList();")
            && !qualified.getAfter().contains("import java.util.ArrayList;"));
   } // end testTasksAndPreview

   private static void testSafe(TransformSession session) throws IOException
   {
      System.out.println("\n--- SAFE fixes ---");
      int applied = session.applyAllSafe();
      check("Apply All Safe applied 4 tasks", applied == 4);
      check("no StringBuffer left anywhere in the working copy",
            !anyFileContains(session.getWorkingRoot(), "StringBuffer"));
      CompileResult compiled = session.compileWorkingCopy();
      check("the working copy compiles after all SAFE fixes", compiled.isSuccess());
      check("Apply All Safe again applies nothing", session.applyAllSafe() == 0);
   } // end testSafe

   private static void testCheck(TransformSession session) throws IOException
   {
      System.out.println("\n--- CHECK fixes (compile after each) ---");
      ListInterface<RankedTask> tasks = session.getFixableTasks();
      int kept = 0;
      int reverted = 0;
      boolean revertsExact = true;
      for (int t = 1; t <= tasks.getLength(); t++)
      {
         RankedTask task = tasks.getEntry(t);
         if (task.getFixMode() != FixMode.CHECK)
            continue;
         File file = session.preview(task).getFile();
         String beforeApply = read(file);
         TaskStatus status = session.apply(task);
         System.out.printf("   %-16s %-10s -> %-9s %s%n", simple(task), task.getRuleId(),
                           status.getLabel(), session.getReason(task));
         if (status == TaskStatus.APPLIED)
            kept++;
         else if (status == TaskStatus.REVERTED)
         {
            reverted++;
            revertsExact = revertsExact && read(file).equals(beforeApply);
         } // end if
      } // end for
      check("kept: OldReport VECTOR (java.util.Vector -> java.util.ArrayList compiles)",
            session.getStatus(find(session, "OldReport", "VECTOR")) == TaskStatus.APPLIED);
      check("reverted: Customer VECTOR, Bank VECTOR, ReportGenerator VECTOR, DBUtil HASHTABLE",
            session.getStatus(find(session, "Customer", "VECTOR")) == TaskStatus.REVERTED
            && session.getStatus(find(session, "Bank", "VECTOR")) == TaskStatus.REVERTED
            && session.getStatus(find(session, "ReportGenerator", "VECTOR")) == TaskStatus.REVERTED
            && session.getStatus(find(session, "DBUtil", "HASHTABLE")) == TaskStatus.REVERTED);
      check("1 kept, 4 reverted", kept == 1 && reverted == 4);
      check("each reverted file is exactly as before the attempt", revertsExact);
      check("revert reasons quote the first compiler error (File.java:line: message)",
            session.getReason(find(session, "Customer", "VECTOR")).startsWith("Needs manual review: ")
            && session.getReason(find(session, "Customer", "VECTOR")).contains(".java:")
            && session.getReason(find(session, "DBUtil", "HASHTABLE")).contains(".java:"));
      check("the working copy still compiles", session.compileWorkingCopy().isSuccess());
   } // end testCheck

   private static void testUndoRedo(TransformSession session,
                                    DictionaryInterface<String, String> original) throws IOException
   {
      System.out.println("\n--- Undo / redo ---");
      DictionaryInterface<String, String> afterAll = readAll(session.getWorkingRoot());
      FileEdit last = session.undo();
      check("undo the last edit (OldReport VECTOR): file has its exact old text",
            last.getTaskKey().equals(PKG + "OldReport|VECTOR")
            && read(last.getFile()).equals(last.getOldText()));
      check("its task is Pending again; redo is possible",
            session.getStatus(find(session, "OldReport", "VECTOR")) == TaskStatus.PENDING
            && session.canRedo());
      FileEdit again = session.redo();
      check("redo writes the exact new text again", again == last
            && read(last.getFile()).equals(last.getNewText()));

      int undone = 0;
      while (session.canUndo())
      {
         session.undo();
         undone++;
      } // end while
      check("undo all 5 edits: every working file equals the original text",
            undone == 5 && sameText(original, readAll(session.getWorkingRoot())));
      int redone = 0;
      while (session.canRedo())
      {
         session.redo();
         redone++;
      } // end while
      check("redo all 5 edits: every working file equals the fixed text",
            redone == 5 && sameText(afterAll, readAll(session.getWorkingRoot())));

      session.undo();
      session.undo();
      check("after two undos, redo is possible", session.canRedo());
      session.apply(find(session, "OldReport", "STRINGBUFFER")); // undone above; apply anew
      check("a new apply clears the redo stack", !session.canRedo());
      check("undo with nothing left throws EmptyStackException",
            throwsEmpty(session));
   } // end testUndoRedo

   private static void testNoCompiler(MigrationPlan plan) throws IOException
   {
      System.out.println("\n--- No compiler (JRE) ---");
      TransformSession jre = new TransformSession(plan, SAMPLE, RULES, null);
      RankedTask check = find(jre, "OldReport", "VECTOR");
      check("CHECK tasks are Manual review, with the reason",
            jre.getStatus(check) == TaskStatus.MANUAL
            && jre.getReason(check).contains("No Java compiler available"));
      check("applying a CHECK task without a compiler changes nothing",
            jre.apply(check) == TaskStatus.MANUAL && !jre.hasWorkingCopy());
      check("SAFE tasks still work without a compiler",
            jre.apply(find(jre, "OldReport", "STRINGBUFFER")) == TaskStatus.APPLIED);
   } // end testNoCompiler

   private static void testExport(TransformSession session, File scratch) throws IOException
   {
      System.out.println("\n--- Export Modernized Project ---");
      File parent = new File(scratch, "export-" + System.currentTimeMillis());
      parent.mkdirs();
      File exported = session.exportTo(parent);
      DictionaryInterface<String, String> working = readAll(session.getWorkingRoot());
      DictionaryInterface<String, String> copy = readAll(exported);
      check("exported to " + exported.getName() + " with the same files and text as the working copy",
            exported.getName().equals("legacy-bank-modernized") && sameText(working, copy));
      check("exporting to the same place again fails (no overwrite)", exportFails(session, parent));
   } // end testExport

   // ---------------------------------------------------------------

   private static RankedTask find(TransformSession session, String className, String ruleId)
   {
      ListInterface<RankedTask> tasks = session.getFixableTasks();
      for (int t = 1; t <= tasks.getLength(); t++)
      {
         RankedTask task = tasks.getEntry(t);
         if (task.getClassKey().equals(PKG + className) && task.getRuleId().equals(ruleId))
            return task;
      } // end for
      throw new IllegalStateException("No task " + className + " " + ruleId);
   } // end find

   private static String simple(RankedTask task)
   {
      return task.getClassKey().substring(task.getClassKey().lastIndexOf('.') + 1);
   } // end simple

   private static String read(File file) throws IOException
   {
      return Files.readString(file.toPath(), StandardCharsets.UTF_8);
   } // end read

   // Relative path -> text of every .java file under root.
   private static DictionaryInterface<String, String> readAll(File root) throws IOException
   {
      DictionaryInterface<String, String> texts = new HashedDictionary<>();
      ListInterface<File> files = FileWalker.findJavaFiles(root);
      for (int f = 1; f <= files.getLength(); f++)
      {
         File file = files.getEntry(f);
         texts.add(root.toPath().relativize(file.toPath()).toString(), read(file));
      } // end for
      return texts;
   } // end readAll

   // Relative path -> bytes of every file (any type) under root.
   private static DictionaryInterface<String, byte[]> snapshot(File root) throws IOException
   {
      DictionaryInterface<String, byte[]> bytes = new HashedDictionary<>();
      ListInterface<File> files = new AList<>();
      collectFiles(root, files);
      for (int f = 1; f <= files.getLength(); f++)
      {
         File file = files.getEntry(f);
         bytes.add(root.toPath().relativize(file.toPath()).toString(),
                   Files.readAllBytes(file.toPath()));
      } // end for
      return bytes;
   } // end snapshot

   private static void collectFiles(File folder, ListInterface<File> files)
   {
      File[] children = folder.listFiles();
      if (children == null)
         return;
      for (int c = 0; c < children.length; c++)
      {
         if (children[c].isDirectory())
            collectFiles(children[c], files);
         else
            files.add(children[c]);
      } // end for
   } // end collectFiles

   private static boolean sameBytes(DictionaryInterface<String, byte[]> first,
                                    DictionaryInterface<String, byte[]> second)
   {
      if (first.getSize() != second.getSize())
         return false;
      java.util.Iterator<String> keys = first.getKeyIterator();
      while (keys.hasNext())
      {
         String key = keys.next();
         byte[] a = first.getValue(key);
         byte[] b = second.getValue(key);
         if ((b == null) || (a.length != b.length))
            return false;
         for (int i = 0; i < a.length; i++)
         {
            if (a[i] != b[i])
               return false;
         } // end for
      } // end while
      return true;
   } // end sameBytes

   private static boolean sameText(DictionaryInterface<String, String> first,
                                   DictionaryInterface<String, String> second)
   {
      if (first.getSize() != second.getSize())
         return false;
      java.util.Iterator<String> keys = first.getKeyIterator();
      while (keys.hasNext())
      {
         String key = keys.next();
         if (!first.getValue(key).equals(second.getValue(key)))
            return false;
      } // end while
      return true;
   } // end sameText

   private static boolean anyFileContains(File root, String text) throws IOException
   {
      DictionaryInterface<String, String> texts = readAll(root);
      java.util.Iterator<String> values = texts.getValueIterator();
      while (values.hasNext())
      {
         if (values.next().contains(text))
            return true;
      } // end while
      return false;
   } // end anyFileContains

   private static boolean throwsEmpty(TransformSession session) throws IOException
   {
      while (session.canUndo())
         session.undo();
      try
      {
         session.undo();
         return false;
      }
      catch (java.util.EmptyStackException e)
      {
         return true;
      } // end try
   } // end throwsEmpty

   private static boolean exportFails(TransformSession session, File parent)
   {
      try
      {
         session.exportTo(parent);
         return false;
      }
      catch (IOException e)
      {
         return true;
      } // end try
   } // end exportFails

   // Prints OK or ERROR for one check.
   private static void check(String description, boolean passed)
   {
      if (passed)
         System.out.println("OK    " + description);
      else
         System.out.println("ERROR " + description);
   } // end check
} // end TransformDemo
