package legacylift.transform;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Comparator;
import legacylift.adt.ListInterface;
import legacylift.analyze.Issue;
import legacylift.analyze.Severity;
import legacylift.ds.AList;
import legacylift.ds.MergeSort;

/** Writes the issue report as Markdown, sorted by file and then by severity
    with our stable MergeSort in two passes:
    pass 1 by severity (HIGH first), then line and column;
    pass 2 by file. Because pass 2 is stable, each file's issues stay in
    severity order (and line order within a severity).
    Original (LegacyLift). */
public final class ReportExporter
{
   private static final Comparator<Issue> BY_SEVERITY_THEN_LINE = (first, second) ->
   {
      int bySeverity = Integer.compare(second.getSeverity().getWeight(),
                                       first.getSeverity().getWeight());
      if (bySeverity != 0)
         return bySeverity;
      if (first.getLine() != second.getLine())
         return Integer.compare(first.getLine(), second.getLine());
      return Integer.compare(first.getColumn(), second.getColumn());
   };
   private static final Comparator<Issue> BY_FILE =
      (first, second) -> first.getFile().compareTo(second.getFile());

   private ReportExporter()
   {
   } // end private constructor (no objects; static methods only)

   /** Sorts issues for the report: by file, then severity (HIGH first),
       then line.
       Precondition: issues is not null. Postcondition: issues is unchanged.
       Time complexity: O(n log n).
       @param issues  The issues.
       @return  A new sorted list.
       @throws IllegalArgumentException  if issues is null. */
   public static ListInterface<Issue> sortForReport(ListInterface<Issue> issues)
   {
      if (issues == null)
         throw new IllegalArgumentException("Issues must not be null.");
      Issue[] array = new Issue[issues.getLength()];
      for (int index = 0; index < array.length; index++)
         array[index] = issues.getEntry(index + 1);
      MergeSort.sort(array, array.length, BY_SEVERITY_THEN_LINE); // Pass 1
      MergeSort.sort(array, array.length, BY_FILE);               // Pass 2 (stable)
      ListInterface<Issue> sorted = new AList<>();
      for (int index = 0; index < array.length; index++)
         sorted.add(array[index]);
      return sorted;
   } // end sortForReport

   /** Builds the Markdown report.
       Precondition: no argument is null.
       Postcondition: no argument is changed.
       Time complexity: O(n log n) for n issues.
       @param projectName  Name shown in the title.
       @param issues       All issues.
       @param scanErrors   Scan errors (listed at the end if any).
       @return  The report text.
       @throws IllegalArgumentException  if an argument is null. */
   public static String toMarkdown(String projectName, ListInterface<Issue> issues,
                                   ListInterface<String> scanErrors)
   {
      if ((projectName == null) || (issues == null) || (scanErrors == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      StringBuilder report = new StringBuilder();
      report.append("# LegacyLift report: ").append(projectName).append("\n\n");
      report.append("| Severity | Issues |\n|---|---|\n");
      Severity[] severities = {Severity.HIGH, Severity.MEDIUM, Severity.LOW};
      for (int s = 0; s < severities.length; s++)
         report.append("| ").append(severities[s]).append(" | ")
               .append(count(issues, severities[s])).append(" |\n");
      report.append("| **Total** | **").append(issues.getLength()).append("** |\n\n");

      ListInterface<Issue> sorted = sortForReport(issues);
      String currentFile = null;
      for (int position = 1; position <= sorted.getLength(); position++)
      {
         Issue issue = sorted.getEntry(position);
         if (!issue.getFile().equals(currentFile))
         {
            currentFile = issue.getFile();
            report.append("\n## ").append(new File(currentFile).getName()).append("\n\n");
            report.append("`").append(currentFile).append("`\n\n");
            report.append("| Line | Severity | Rule | Fix | Message |\n|---|---|---|---|---|\n");
         } // end if
         report.append("| ").append(issue.getLine()).append(" | ").append(issue.getSeverity())
               .append(" | ").append(issue.getRuleId()).append(" | ").append(issue.getFixMode())
               .append(" | ").append(escape(issue.getMessage())).append(" |\n");
      } // end for

      if (!scanErrors.isEmpty())
      {
         report.append("\n## Scan errors\n\n");
         for (int position = 1; position <= scanErrors.getLength(); position++)
            report.append("- ").append(escape(scanErrors.getEntry(position))).append("\n");
      } // end if
      return report.toString();
   } // end toMarkdown

   /** Writes the Markdown report to a file (UTF-8), replacing it if it exists.
       Precondition: no argument is null.
       Postcondition: the file holds the report.
       Time complexity: O(n log n) for n issues.
       @param output       The file to write.
       @param projectName  Name shown in the title.
       @param issues       All issues.
       @param scanErrors   Scan errors.
       @throws IllegalArgumentException  if an argument is null.
       @throws IOException  if the file cannot be written. */
   public static void write(File output, String projectName, ListInterface<Issue> issues,
                            ListInterface<String> scanErrors) throws IOException
   {
      if (output == null)
         throw new IllegalArgumentException("Output file must not be null.");
      Files.writeString(output.toPath(), toMarkdown(projectName, issues, scanErrors),
                        StandardCharsets.UTF_8);
   } // end write

   private static int count(ListInterface<Issue> issues, Severity severity)
   {
      int total = 0;
      for (int position = 1; position <= issues.getLength(); position++)
      {
         if (issues.getEntry(position).getSeverity() == severity)
            total++;
      } // end for
      return total;
   } // end count

   // Keeps Markdown tables intact: escapes '|' and stops "<String>" being read as HTML.
   private static String escape(String text)
   {
      return text.replace("|", "\\|").replace("<", "&lt;").replace(">", "&gt;");
   } // end escape
} // end ReportExporter
