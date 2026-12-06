package legacylift.transform;

import java.io.File;
import legacylift.adt.ListInterface;
import legacylift.analyze.Issue;
import legacylift.analyze.Rule;
import legacylift.ds.AList;
import legacylift.plan.RankedTask;

/** Computes the rewrite for one grouped task (one rule in one class): every
    trigger token is replaced at its exact line and column, last to first so
    earlier positions stay valid. An import of the trigger (such as
    import java.util.Vector;) is itself a trigger token, so it becomes the
    replacement's import (import java.util.ArrayList;). If the new code uses
    the replacement by its simple name and nothing imports it, the rule's
    requiredImport is added after the package line.
    If a token is not exactly at its recorded column (an earlier fix on the
    same line moved it), the nearest whole-word occurrence on that line is
    used. Nothing is written to disk here.
    Original (LegacyLift). */
public final class Rewriter
{
   private Rewriter()
   {
   } // end private constructor (static methods only)

   /** Computes a task's rewrite of one file's text.
       Precondition: no argument is null; rule is the task's rule and has a
       replacement; text is the current text of the task's file.
       Postcondition: nothing is changed.
       Time complexity: O(n + k x L) for text length n, k tokens, line length L.
       @param file  The working-copy file (recorded in the preview).
       @param text  The file's current text.
       @param task  The grouped task.
       @param rule  The task's rule.
       @return  The before and after text with changed lines.
       @throws IllegalArgumentException  if an argument is null, the rule has
               no replacement, or a trigger token cannot be found on its line. */
   public static Preview rewrite(File file, String text, RankedTask task, Rule rule)
   {
      if ((file == null) || (text == null) || (task == null) || (rule == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      if (rule.getReplacement().isEmpty())
         throw new IllegalArgumentException("Rule " + rule.getId() + " has no replacement.");

      ListInterface<Integer> lineStarts = lineStarts(text);
      String trigger = rule.getTrigger();
      String result = text;
      ListInterface<Issue> issues = task.getIssues();
      for (int position = issues.getLength(); position >= 1; position--) // Last to first
      {
         Issue issue = issues.getEntry(position);
         int offset = locate(result, lineStarts, issue.getLine(), issue.getColumn(), trigger);
         if (offset < 0)
            throw new IllegalArgumentException("Cannot find " + trigger + " on line "
                                               + issue.getLine() + " of " + file.getName());
         result = result.substring(0, offset) + rule.getReplacement()
                  + result.substring(offset + trigger.length());
      } // end for

      int insertedLine = 0; // Line number of an added import, 0 if none
      if (needsImport(result, rule))
      {
         int insertAt = importInsertOffset(result);
         result = result.substring(0, insertAt) + "import " + rule.getRequiredImport() + ";\n"
                  + result.substring(insertAt);
         insertedLine = lineOf(result, insertAt);
      } // end if

      ListInterface<Integer> beforeLines = task.getLineNumbers();
      ListInterface<Integer> afterLines = new AList<>();
      boolean importAdded = false;
      for (int position = 1; position <= beforeLines.getLength(); position++)
      {
         int line = beforeLines.getEntry(position);
         if ((insertedLine > 0) && !importAdded && (line >= insertedLine))
         {
            afterLines.add(insertedLine);
            importAdded = true;
         } // end if
         afterLines.add(((insertedLine > 0) && (line >= insertedLine)) ? line + 1 : line);
      } // end for
      if ((insertedLine > 0) && !importAdded)
         afterLines.add(insertedLine);
      return new Preview(file, text, result, beforeLines, afterLines);
   } // end rewrite

   // Offset of the trigger on the given line: exactly at the column if it is
   // there, else the nearest whole-word occurrence on the line; -1 if none.
   private static int locate(String text, ListInterface<Integer> lineStarts, int line, int column,
                             String trigger)
   {
      if ((line < 1) || (line > lineStarts.getLength()))
         return -1;
      int lineStart = lineStarts.getEntry(line);
      int lineEnd = text.indexOf('\n', lineStart);
      if (lineEnd < 0)
         lineEnd = text.length();
      int exact = lineStart + column - 1;
      if (isWordAt(text, exact, trigger) && (exact + trigger.length() <= lineEnd))
         return exact;
      int best = -1;
      int index = text.indexOf(trigger, lineStart);
      while ((index >= 0) && (index + trigger.length() <= lineEnd))
      {
         if (isWordAt(text, index, trigger)
             && ((best < 0) || (Math.abs(index - exact) < Math.abs(best - exact))))
            best = index;
         index = text.indexOf(trigger, index + 1);
      } // end while
      return best;
   } // end locate

   // True if word starts at index and is not part of a longer identifier.
   private static boolean isWordAt(String text, int index, String word)
   {
      if ((index < 0) || !text.startsWith(word, index))
         return false;
      int end = index + word.length();
      boolean startOK = (index == 0) || !Character.isJavaIdentifierPart(text.charAt(index - 1));
      boolean endOK = (end >= text.length()) || !Character.isJavaIdentifierPart(text.charAt(end));
      return startOK && endOK;
   } // end isWordAt

   // True if the text uses the replacement by simple name but nothing imports it.
   private static boolean needsImport(String text, Rule rule)
   {
      String required = rule.getRequiredImport();
      if (required.isEmpty())
         return false;
      int lastDot = required.lastIndexOf('.');
      String packageName = required.substring(0, lastDot);
      if (text.contains("import " + required + ";") || text.contains("import " + packageName + ".*;"))
         return false;
      String simple = rule.getReplacement();
      int index = text.indexOf(simple);
      while (index >= 0)
      {
         boolean qualified = (index > 0) && (text.charAt(index - 1) == '.');
         if (isWordAt(text, index, simple) && !qualified)
            return true; // Used by simple name
         index = text.indexOf(simple, index + 1);
      } // end while
      return false;
   } // end needsImport

   // Just after the package line, or at the very top if there is none.
   private static int importInsertOffset(String text)
   {
      int packageIndex = text.indexOf("package ");
      if (packageIndex < 0)
         return 0;
      int lineEnd = text.indexOf('\n', packageIndex);
      return (lineEnd < 0) ? text.length() : lineEnd + 1;
   } // end importInsertOffset

   private static ListInterface<Integer> lineStarts(String text)
   {
      ListInterface<Integer> starts = new AList<>();
      starts.add(0);
      for (int index = 0; index < text.length(); index++)
      {
         if (text.charAt(index) == '\n')
            starts.add(index + 1);
      } // end for
      return starts;
   } // end lineStarts

   private static int lineOf(String text, int offset)
   {
      int line = 1;
      for (int index = 0; index < offset; index++)
      {
         if (text.charAt(index) == '\n')
            line++;
      } // end for
      return line;
   } // end lineOf
} // end Rewriter
