package legacylift.analyze;

import java.io.File;
import java.io.IOException;
import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.scan.FileAnalyzer;
import legacylift.scan.FileSummary;
import legacylift.scan.FileWalker;

/** The single entry point for analyzing a project; this is what the GUI
    calls. Runs scan -&gt; rules -&gt; dependencies -&gt; structural checks.
    A file that cannot be read is recorded as a scan error and skipped, so
    one bad file does not stop the analysis.
    Call it on a background thread with a large stack (see CLAUDE.md),
    never on the Swing event thread.
    Original (LegacyLift). */
public final class ProjectAnalyzer
{
   private ProjectAnalyzer()
   {
   } // end private constructor (no objects; static methods only)

   /** Analyzes a project using the rules in AnalysisConfig.RULES_FILE.
       Precondition: root is an existing folder; the rules file exists.
       Postcondition: no project file is changed.
       Time complexity: O(T) average for T tokens, plus the structural
       checks (see StructuralAnalyzer).
       @param root  The project folder.
       @return  A new analysis result.
       @throws IllegalArgumentException  if root is not a folder or the
               rules file is malformed.
       @throws IOException  if the rules file cannot be read. */
   public static AnalysisResult analyze(File root) throws IOException
   {
      return analyze(root, new File(AnalysisConfig.RULES_FILE));
   } // end analyze

   /** Analyzes a project using a given rules file.
       Precondition: root is an existing folder; rulesFile exists.
       Postcondition: no project file is changed.
       Time complexity: as for analyze(File).
       @param root       The project folder.
       @param rulesFile  The rules CSV file.
       @return  A new analysis result.
       @throws IllegalArgumentException  if an argument is null, root is not
               a folder, or the rules file is malformed.
       @throws IOException  if the rules file cannot be read, or a file that
               was scanned cannot be read again. */
   public static AnalysisResult analyze(File root, File rulesFile) throws IOException
   {
      if ((root == null) || (rulesFile == null))
         throw new IllegalArgumentException("Root and rules file must not be null.");

      // 1. Scan
      ListInterface<File> files = FileWalker.findJavaFiles(root);
      ListInterface<FileSummary> summaries = new AList<>();
      ListInterface<String> scanErrors = new AList<>();
      for (int position = 1; position <= files.getLength(); position++)
      {
         File file = files.getEntry(position);
         try
         {
            FileSummary summary = FileAnalyzer.analyze(file);
            summaries.add(summary);
            ListInterface<String> errors = summary.getErrors();
            for (int e = 1; e <= errors.getLength(); e++)
               scanErrors.add(file.getPath() + ": " + errors.getEntry(e));
         }
         catch (IOException e)
         {
            scanErrors.add(file.getPath() + ": cannot read (" + e.getMessage() + ")");
         } // end try
      } // end for

      // 2. Rules
      RuleEngine engine = new RuleEngine(RuleLoader.indexByTrigger(RuleLoader.load(rulesFile)),
                                         RuleEngine.indexDeclaredClasses(summaries));
      ListInterface<Issue> issues = new AList<>();
      for (int position = 1; position <= summaries.getLength(); position++)
         addAll(issues, engine.scan(summaries.getEntry(position)));

      // 3. Dependencies
      DependencyExtractor extractor = new DependencyExtractor(summaries);
      GraphInterface<String> graph = extractor.extract();

      // 4. Structural checks
      addAll(issues, StructuralAnalyzer.analyze(summaries, graph, extractor));

      return new AnalysisResult(summaries, graph, extractor.getClassKeys(), issues, scanErrors);
   } // end analyze

   private static void addAll(ListInterface<Issue> target, ListInterface<Issue> source)
   {
      for (int position = 1; position <= source.getLength(); position++)
         target.add(source.getEntry(position));
   } // end addAll
} // end ProjectAnalyzer
