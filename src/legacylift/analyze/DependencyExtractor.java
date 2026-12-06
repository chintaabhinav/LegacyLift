package legacylift.analyze;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.NoSuchElementException;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.GraphInterface;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.ds.DirectedGraph;
import legacylift.ds.HashedDictionary;
import legacylift.scan.FileSummary;
import legacylift.scan.Token;
import legacylift.scan.TokenType;
import legacylift.scan.Tokenizer;

/** Builds the class dependency graph of a project.
    Vertices are the project's top-level classes, keyed "package.ClassName"
    ("ClassName" in the default package). A nested class counts as its
    top-level class. An edge A -&gt; B means "A uses B".
    Each file is streamed with the Tokenizer (so names in comments and
    string literals never create edges). Every identifier is resolved with
    the same rules as RuleEngine (FileContext): a qualified name such as
    com.bank.DBUtil is looked up directly; a simple name is resolved by
    single-type import, then the file's own package, then wildcard imports.
    A token belongs to the top-level class whose line range contains it;
    tokens outside every class (package and import lines) belong to every
    top-level class in the file. Self-references are ignored by the graph.
    Original (LegacyLift). */
public class DependencyExtractor
{
   private final ListInterface<FileSummary> summaries;
   private final DictionaryInterface<String, Boolean> declaredClasses; // "pkg.Name" -> true
   private final DictionaryInterface<String, String> classToVertex;    // "pkg.Name" -> "pkg.Top"
   private final ListInterface<String> classKeys;                      // Top-level, file order
   private final DictionaryInterface<String, FileSummary> summaryOf;   // Top-level key -> file
   private final DictionaryInterface<String, FileSummary.ClassInfo> infoOf; // Top-level key

   /** Indexes the classes declared in a project.
       Precondition: summaries is not null.
       Postcondition: summaries is unchanged.
       Time complexity: O(C^2 / F) for C classes in F files (each class is
       checked against the others in its file to find top-level ones);
       about O(C) in practice.
       @param summaries  One summary per project file, from FileAnalyzer.
       @throws IllegalArgumentException  if summaries is null. */
   public DependencyExtractor(ListInterface<FileSummary> summaries)
   {
      if (summaries == null)
         throw new IllegalArgumentException("Summaries must not be null.");
      this.summaries = summaries;
      declaredClasses = RuleEngine.indexDeclaredClasses(summaries);
      classToVertex = new HashedDictionary<>();
      classKeys = new AList<>();
      summaryOf = new HashedDictionary<>();
      infoOf = new HashedDictionary<>();

      for (int s = 1; s <= summaries.getLength(); s++)
      {
         FileSummary summary = summaries.getEntry(s);
         ListInterface<FileSummary.ClassInfo> classes = summary.getClasses();
         for (int c = 1; c <= classes.getLength(); c++)
         {
            FileSummary.ClassInfo info = classes.getEntry(c);
            FileSummary.ClassInfo top = topLevelOf(info, classes);
            String key = FileContext.qualify(summary.getPackageName(), info.getName());
            String topKey = FileContext.qualify(summary.getPackageName(), top.getName());
            if (!classToVertex.contains(key))
               classToVertex.add(key, topKey);
            if ((top == info) && !summaryOf.contains(topKey))
            {
               classKeys.add(topKey);
               summaryOf.add(topKey, summary);
               infoOf.add(topKey, info);
            } // end if
         } // end for
      } // end for
   } // end constructor

   /** Builds a new dependency graph by streaming every project file.
       Precondition: the files named by the summaries are readable.
       Postcondition: the files are unchanged.
       Time complexity: O(T) average for T tokens in the project.
       @return  A new graph with one vertex per top-level class.
       @throws IOException  if a file cannot be read. */
   public GraphInterface<String> extract() throws IOException
   {
      GraphInterface<String> graph = new DirectedGraph<>();
      for (int position = 1; position <= classKeys.getLength(); position++)
         graph.addVertex(classKeys.getEntry(position));

      for (int s = 1; s <= summaries.getLength(); s++)
      {
         FileSummary summary = summaries.getEntry(s);
         ListInterface<String> owners = topLevelKeysIn(summary);
         if (!owners.isEmpty())
            addEdgesFrom(summary, owners, graph);
      } // end for
      return graph;
   } // end extract

   /** Gets the keys of all top-level classes, in file order.
       The list belongs to this extractor; read it, do not change it.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The class keys ("package.ClassName"). */
   public ListInterface<String> getClassKeys()
   {
      return classKeys;
   } // end getClassKeys

   /** Gets the summary of the file that declares a top-level class.
       Precondition: classKey is one of getClassKeys().
       Postcondition: unchanged. Time complexity: O(1) average.
       @param classKey  A top-level class key.
       @return  The file's summary.
       @throws NoSuchElementException  if classKey is not a top-level class. */
   public FileSummary getSummary(String classKey)
   {
      FileSummary summary = summaryOf.getValue(classKey);
      if (summary == null)
         throw new NoSuchElementException("Not a top-level class: " + classKey);
      return summary;
   } // end getSummary

   /** Gets the declaration (name and line range) of a top-level class.
       Precondition: classKey is one of getClassKeys().
       Postcondition: unchanged. Time complexity: O(1) average.
       @param classKey  A top-level class key.
       @return  The class's information.
       @throws NoSuchElementException  if classKey is not a top-level class. */
   public FileSummary.ClassInfo getClassInfo(String classKey)
   {
      FileSummary.ClassInfo info = infoOf.getValue(classKey);
      if (info == null)
         throw new NoSuchElementException("Not a top-level class: " + classKey);
      return info;
   } // end getClassInfo

   // Streams one file and adds an edge for every identifier that resolves
   // to another project class.
   private void addEdgesFrom(FileSummary summary, ListInterface<String> owners,
                             GraphInterface<String> graph) throws IOException
   {
      FileContext context = new FileContext(summary, declaredClasses);
      try (Tokenizer tokens = new Tokenizer(new File(summary.getFileName())))
      {
         Token previous = null;
         String chain = null; // Dotted name being built, such as "com.bank"
         while (tokens.hasNext())
         {
            Token token = tokens.next();
            String target = null;
            if (token.getType() == TokenType.IDENTIFIER)
            {
               if (isSymbol(previous, "."))
               {
                  chain = (chain == null) ? null : chain + "." + token.getText();
                  if ((chain != null) && declaredClasses.contains(chain))
                     target = chain; // Fully qualified project class
               }
               else
               {
                  chain = token.getText();
                  target = context.resolveProjectClass(token.getText());
               } // end if
            }
            else if (!isSymbol(token, "."))
            {
               chain = null;
            } // end if

            if (target != null)
               addEdges(owners, summary, token.getLine(), classToVertex.getValue(target), graph);
            previous = token;
         } // end while
      }
      catch (UncheckedIOException e)
      {
         throw e.getCause();
      } // end try
   } // end addEdgesFrom

   // Adds an edge to target from the class that owns the given line.
   private void addEdges(ListInterface<String> owners, FileSummary summary, int line,
                         String target, GraphInterface<String> graph)
   {
      for (int position = 1; position <= owners.getLength(); position++)
      {
         String owner = owners.getEntry(position);
         FileSummary.ClassInfo info = infoOf.getValue(owner);
         boolean inside = (line >= info.getStartLine())
                          && ((info.getEndLine() == 0) || (line <= info.getEndLine()));
         if (inside)
         {
            graph.addEdge(owner, target);
            return;
         } // end if
      } // end for
      // Outside every class (package or import line): belongs to all of them
      for (int position = 1; position <= owners.getLength(); position++)
         graph.addEdge(owners.getEntry(position), target);
   } // end addEdges

   // Returns the keys of the top-level classes declared in one file.
   private ListInterface<String> topLevelKeysIn(FileSummary summary)
   {
      ListInterface<String> keys = new AList<>();
      ListInterface<FileSummary.ClassInfo> classes = summary.getClasses();
      for (int c = 1; c <= classes.getLength(); c++)
      {
         FileSummary.ClassInfo info = classes.getEntry(c);
         String key = FileContext.qualify(summary.getPackageName(), info.getName());
         if ((topLevelOf(info, classes) == info) && (summaryOf.getValue(key) == summary))
            keys.add(key);
      } // end for
      return keys;
   } // end topLevelKeysIn

   // Returns the outermost class in the same file whose line range
   // contains info (info itself if it is top-level).
   private static FileSummary.ClassInfo topLevelOf(FileSummary.ClassInfo info,
                                                   ListInterface<FileSummary.ClassInfo> classes)
   {
      FileSummary.ClassInfo outermost = info;
      for (int c = 1; c <= classes.getLength(); c++)
      {
         FileSummary.ClassInfo other = classes.getEntry(c);
         if ((other != info) && contains(other, info)
             && (other.getStartLine() <= outermost.getStartLine()))
            outermost = other;
      } // end for
      return outermost;
   } // end topLevelOf

   // True if outer's line range strictly contains inner's.
   private static boolean contains(FileSummary.ClassInfo outer, FileSummary.ClassInfo inner)
   {
      int outerEnd = (outer.getEndLine() == 0) ? Integer.MAX_VALUE : outer.getEndLine();
      return (outer.getStartLine() <= inner.getStartLine()) && (inner.getEndLine() <= outerEnd)
             && (outer.getStartLine() < inner.getStartLine() || inner.getEndLine() < outerEnd);
   } // end contains

   private static boolean isSymbol(Token token, String text)
   {
      return (token != null) && (token.getType() == TokenType.SYMBOL)
             && token.getText().equals(text);
   } // end isSymbol
} // end DependencyExtractor
