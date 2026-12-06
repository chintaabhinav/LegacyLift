package legacylift.analyze;

import legacylift.adt.DictionaryInterface;
import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;
import legacylift.scan.FileSummary;

/** Produces structural issues (all MANUAL) from the scan summaries and the
    dependency graph. Thresholds come from AnalysisConfig.
    LONG_METHOD (MEDIUM), DEEP_NESTING (MEDIUM): per method, at its start line.
    CYCLE (HIGH): one issue per class in each cycle found, at the class's
      start line, with the full path. Cycles come from CycleFinder (found one
      at a time, removing each one's closing edge from a working copy).
    HIGH_IMPACT (HIGH): in-degree at least the threshold; lists dependents.
    DEAD_CLASS (LOW): in-degree 0 and no main method.
    DUPLICATE_CODE (MEDIUM): one pass groups methods by normalized body in a
      HashedDictionary; bodies under the token threshold are ignored. One
      issue per copy, naming the other copies.
    Original (LegacyLift). */
public final class StructuralAnalyzer
{
   private StructuralAnalyzer()
   {
   } // end private constructor (no objects; static methods only)

   /** Runs every structural check.
       Precondition: no argument is null; graph and classes were built from
       summaries.
       Postcondition: no argument is changed.
       Time complexity: O(M + V + E) for the method, duplicate, impact, and
       dead-class checks (M methods, V classes, E edges), plus
       O(K x (V + E)) for K cycles found.
       @param summaries  One summary per project file.
       @param graph      The dependency graph from DependencyExtractor.
       @param classes    The extractor that built graph (class locations).
       @return  A new list of structural issues.
       @throws IllegalArgumentException  if any argument is null. */
   public static ListInterface<Issue> analyze(ListInterface<FileSummary> summaries,
                                              GraphInterface<String> graph,
                                              DependencyExtractor classes)
   {
      if ((summaries == null) || (graph == null) || (classes == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      ListInterface<Issue> issues = new AList<>();
      checkMethods(summaries, issues);
      checkCycles(graph, classes, issues);
      checkImpactAndDeadClasses(graph, classes, issues);
      checkDuplicates(summaries, issues);
      return issues;
   } // end analyze

   // LONG_METHOD and DEEP_NESTING.
   private static void checkMethods(ListInterface<FileSummary> summaries,
                                    ListInterface<Issue> issues)
   {
      for (int s = 1; s <= summaries.getLength(); s++)
      {
         FileSummary summary = summaries.getEntry(s);
         ListInterface<FileSummary.MethodInfo> methods = summary.getMethods();
         for (int m = 1; m <= methods.getLength(); m++)
         {
            FileSummary.MethodInfo method = methods.getEntry(m);
            if (method.getLineCount() > AnalysisConfig.LONG_METHOD_LINES)
               issues.add(new Issue(summary.getFileName(), method.getStartLine(), 1,
                                    "LONG_METHOD", Severity.MEDIUM, FixMode.MANUAL,
                                    method.getMethodName() + " is " + method.getLineCount()
                                    + " lines (limit " + AnalysisConfig.LONG_METHOD_LINES
                                    + "): split it into smaller methods"));
            if (method.getMaxNestingDepth() > AnalysisConfig.MAX_NESTING_DEPTH)
               issues.add(new Issue(summary.getFileName(), method.getStartLine(), 1,
                                    "DEEP_NESTING", Severity.MEDIUM, FixMode.MANUAL,
                                    method.getMethodName() + " nests "
                                    + method.getMaxNestingDepth() + " blocks deep (limit "
                                    + AnalysisConfig.MAX_NESTING_DEPTH
                                    + "): use early returns or helper methods"));
         } // end for
      } // end for
   } // end checkMethods

   // CYCLE: one issue per class in each cycle CycleFinder finds.
   private static void checkCycles(GraphInterface<String> graph, DependencyExtractor classes,
                                   ListInterface<Issue> issues)
   {
      ListInterface<ListInterface<String>> cycles =
         new CycleFinder(graph, classes.getClassKeys()).getCycles();
      for (int c = 1; c <= cycles.getLength(); c++)
      {
         ListInterface<String> cycle = cycles.getEntry(c);
         String path = describePath(cycle);
         for (int position = 1; position <= cycle.getLength(); position++)
            addClassIssue(cycle.getEntry(position), classes, "CYCLE", Severity.HIGH,
                          "Circular dependency " + path + ": break it before migrating",
                          issues);
      } // end for
   } // end checkCycles

   // HIGH_IMPACT and DEAD_CLASS.
   private static void checkImpactAndDeadClasses(GraphInterface<String> graph,
                                                 DependencyExtractor classes,
                                                 ListInterface<Issue> issues)
   {
      ListInterface<String> keys = classes.getClassKeys();
      for (int position = 1; position <= keys.getLength(); position++)
      {
         String key = keys.getEntry(position);
         int inDegree = graph.getInDegree(key);
         if (inDegree >= AnalysisConfig.HIGH_IMPACT_IN_DEGREE)
         {
            addClassIssue(key, classes, "HIGH_IMPACT", Severity.HIGH,
                          "Used by " + inDegree + " classes (" + simpleNames(graph.getDependents(key))
                          + "): change it carefully and test every dependent", issues);
         }
         else if ((inDegree == 0) && !hasMainMethod(key, classes))
         {
            addClassIssue(key, classes, "DEAD_CLASS", Severity.LOW,
                          "No class uses " + simpleName(key)
                          + " and it has no main method: it may be dead code", issues);
         } // end if
      } // end for
   } // end checkImpactAndDeadClasses

   // DUPLICATE_CODE: one pass to group, one ordered pass to report.
   private static void checkDuplicates(ListInterface<FileSummary> summaries,
                                       ListInterface<Issue> issues)
   {
      DictionaryInterface<String, ListInterface<MethodLocation>> byBody = new HashedDictionary<>();
      ListInterface<MethodLocation> candidates = new AList<>();
      for (int s = 1; s <= summaries.getLength(); s++)
      {
         FileSummary summary = summaries.getEntry(s);
         ListInterface<FileSummary.MethodInfo> methods = summary.getMethods();
         for (int m = 1; m <= methods.getLength(); m++)
         {
            FileSummary.MethodInfo method = methods.getEntry(m);
            if (method.getBodyTokenCount() < AnalysisConfig.MIN_DUPLICATE_TOKENS)
               continue; // Too small to matter (getters, setters)
            MethodLocation location = new MethodLocation(summary.getFileName(), method);
            ListInterface<MethodLocation> group = byBody.getValue(method.getNormalizedBody());
            if (group == null)
            {
               group = new AList<>();
               byBody.add(method.getNormalizedBody(), group);
            } // end if
            group.add(location);
            candidates.add(location);
         } // end for
      } // end for

      for (int position = 1; position <= candidates.getLength(); position++)
      {
         MethodLocation copy = candidates.getEntry(position);
         ListInterface<MethodLocation> group = byBody.getValue(copy.method.getNormalizedBody());
         if (group.getLength() < 2)
            continue;
         String others = "";
         for (int g = 1; g <= group.getLength(); g++)
         {
            MethodLocation other = group.getEntry(g);
            if (other != copy)
               others = others + (others.isEmpty() ? "" : ", ") + other.describe();
         } // end for
         issues.add(new Issue(copy.file, copy.method.getStartLine(), 1, "DUPLICATE_CODE",
                              Severity.MEDIUM, FixMode.MANUAL,
                              copy.method.getMethodName() + " has the same body as " + others
                              + ": move it to one shared place"));
      } // end for
   } // end checkDuplicates

   // Adds an issue at a class's declaration line.
   private static void addClassIssue(String classKey, DependencyExtractor classes,
                                     String ruleId, Severity severity, String message,
                                     ListInterface<Issue> issues)
   {
      FileSummary summary = classes.getSummary(classKey);
      FileSummary.ClassInfo info = classes.getClassInfo(classKey);
      issues.add(new Issue(summary.getFileName(), info.getStartLine(), 1, ruleId, severity,
                           FixMode.MANUAL, message));
   } // end addClassIssue

   // True if a method named main is declared inside the class's line range.
   private static boolean hasMainMethod(String classKey, DependencyExtractor classes)
   {
      FileSummary.ClassInfo info = classes.getClassInfo(classKey);
      ListInterface<FileSummary.MethodInfo> methods = classes.getSummary(classKey).getMethods();
      for (int m = 1; m <= methods.getLength(); m++)
      {
         FileSummary.MethodInfo method = methods.getEntry(m);
         if (method.getMethodName().equals("main")
             && (method.getStartLine() >= info.getStartLine())
             && ((info.getEndLine() == 0) || (method.getStartLine() <= info.getEndLine())))
            return true;
      } // end for
      return false;
   } // end hasMainMethod

   // "A -> B -> C -> A" using simple class names.
   private static String describePath(ListInterface<String> cycle)
   {
      String path = "";
      for (int position = 1; position <= cycle.getLength(); position++)
         path = path + simpleName(cycle.getEntry(position)) + " -> ";
      return path + simpleName(cycle.getEntry(1));
   } // end describePath

   private static String simpleNames(ListInterface<String> keys)
   {
      String result = "";
      for (int position = 1; position <= keys.getLength(); position++)
         result = result + (position > 1 ? ", " : "") + simpleName(keys.getEntry(position));
      return result;
   } // end simpleNames

   private static String simpleName(String key)
   {
      return key.substring(key.lastIndexOf('.') + 1);
   } // end simpleName

   // A method together with the file it is in.
   private static class MethodLocation
   {
      private final String file;
      private final FileSummary.MethodInfo method;

      private MethodLocation(String fileName, FileSummary.MethodInfo methodInfo)
      {
         file = fileName;
         method = methodInfo;
      } // end constructor

      // Such as "ReportGenerator.formatAmount (ReportGenerator.java:69)".
      private String describe()
      {
         String shortFile = file.substring(Math.max(file.lastIndexOf('/'),
                                                    file.lastIndexOf('\\')) + 1);
         return method.getClassName() + "." + method.getMethodName() + " (" + shortFile + ":"
                + method.getStartLine() + ")";
      } // end describe
   } // end MethodLocation
} // end StructuralAnalyzer
