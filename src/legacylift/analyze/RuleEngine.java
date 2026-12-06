package legacylift.analyze;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;
import legacylift.scan.FileSummary;
import legacylift.scan.Token;
import legacylift.scan.TokenType;
import legacylift.scan.Tokenizer;

/** Finds issues in Java files: CSV rules plus three built-in detectors
    (raw types, index-based for loops, close() in finally).
    For each file it streams tokens with the Tokenizer, keeping the
    previous token and one token of lookahead. Only IDENTIFIER tokens are
    looked up in the rule index, so literals and comments can never match.
    Each lookup is one O(1) average dictionary access, however many rules
    there are. A rule fires only if its neighbor conditions hold and the
    name refers to the rule's triggerImport class (see FileContext).
    One Issue is produced per matching token, so a line with two uses
    gives two issues. Import lines are reported too (the rewriter must
    change them); their message starts with "import ".
    Original (LegacyLift). */
public class RuleEngine
{
   private final DictionaryInterface<String, ListInterface<Rule>> ruleIndex;
   private final DictionaryInterface<String, Boolean> declaredClasses;

   /** Creates an engine.
       Precondition: neither argument is null.
       Postcondition: the engine is ready to scan files.
       Time complexity: O(1).
       @param ruleIndex        Rules indexed by trigger (from
                               RuleLoader.indexByTrigger).
       @param declaredClasses  Classes declared in the project (from
                               indexDeclaredClasses).
       @throws IllegalArgumentException  if either argument is null. */
   public RuleEngine(DictionaryInterface<String, ListInterface<Rule>> ruleIndex,
                     DictionaryInterface<String, Boolean> declaredClasses)
   {
      if ((ruleIndex == null) || (declaredClasses == null))
         throw new IllegalArgumentException("Rule index and declared classes must not be null.");
      this.ruleIndex = ruleIndex;
      this.declaredClasses = declaredClasses;
   } // end constructor

   /** Collects every class declared in a project, keyed by
       "package.ClassName" ("ClassName" in the default package), from the
       summaries FileAnalyzer produced.
       Precondition: summaries is not null.
       Postcondition: summaries is unchanged.
       Time complexity: O(C) average for C declared classes.
       @param summaries  One summary per project file.
       @return  A new dictionary of declared class names.
       @throws IllegalArgumentException  if summaries is null. */
   public static DictionaryInterface<String, Boolean> indexDeclaredClasses(
                                                     ListInterface<FileSummary> summaries)
   {
      if (summaries == null)
         throw new IllegalArgumentException("Summaries must not be null.");
      DictionaryInterface<String, Boolean> declared = new HashedDictionary<>();
      for (int s = 1; s <= summaries.getLength(); s++)
      {
         FileSummary summary = summaries.getEntry(s);
         ListInterface<FileSummary.ClassInfo> classes = summary.getClasses();
         for (int c = 1; c <= classes.getLength(); c++)
         {
            String key = FileContext.qualify(summary.getPackageName(),
                                             classes.getEntry(c).getName());
            if (!declared.contains(key))
               declared.add(key, Boolean.TRUE);
         } // end for
      } // end for
      return declared;
   } // end indexDeclaredClasses

   /** Scans one file and returns its issues in the order they are
       detected: token order, except that an INDEX_FOR issue is added
       when its loop body ends (so an inner loop is listed before the
       loop around it). Sort the list if another order is needed.
       Precondition: summary is not null and names a readable file.
       Postcondition: the file is unchanged.
       Time complexity: O(T) average for T tokens (one dictionary lookup per
       identifier, constant work per detector per token).
       @param summary  The file's summary from FileAnalyzer (supplies the
                       file name, package, and imports).
       @return  A new list of the issues found; empty if none.
       @throws IllegalArgumentException  if summary is null.
       @throws IOException  if the file cannot be read. */
   public ListInterface<Issue> scan(FileSummary summary) throws IOException
   {
      if (summary == null)
         throw new IllegalArgumentException("Summary must not be null.");

      String file = summary.getFileName();
      FileContext context = new FileContext(summary, declaredClasses);
      ListInterface<Issue> issues = new AList<>();
      ListInterface<Detector> detectors = new AList<>();
      detectors.add(new RawTypeDetector(file, issues, context));
      detectors.add(new IndexForDetector(file, issues));
      detectors.add(new FinallyCloseDetector(file, issues));

      TokenWindow window = new TokenWindow();
      String chain = null; // Dotted name being built, such as "java.util"
      try (Tokenizer tokens = new Tokenizer(new File(file)))
      {
         Token lookahead = tokens.hasNext() ? tokens.next() : null;
         while (lookahead != null)
         {
            window.previous = window.current;
            window.current = lookahead;
            lookahead = tokens.hasNext() ? tokens.next() : null;
            window.next = lookahead;

            Token current = window.current;
            if ((current.getType() == TokenType.KEYWORD) && current.getText().equals("import"))
               window.inImport = true;
            chain = updateQualifiedName(window, chain);

            if (current.getType() == TokenType.IDENTIFIER)
               matchRules(window, context, file, issues);
            for (int d = 1; d <= detectors.getLength(); d++)
               detectors.getEntry(d).process(window);

            if (isSymbol(current, ";"))
               window.inImport = false;
         } // end while
      }
      catch (UncheckedIOException e)
      {
         throw e.getCause();
      } // end try
      return issues;
   } // end scan

   // Applies every rule whose trigger is the current identifier.
   private void matchRules(TokenWindow window, FileContext context, String file,
                           ListInterface<Issue> issues)
   {
      Token current = window.current;
      ListInterface<Rule> rules = ruleIndex.getValue(current.getText()); // One O(1) lookup
      if (rules == null)
         return; // Most tokens: no rule

      for (int position = 1; position <= rules.getLength(); position++)
      {
         Rule rule = rules.getEntry(position);
         if (rule.neighborsMatch(window.previous, window.next)
             && context.refersTo(current.getText(), window.qualifiedName,
                                 rule.getTriggerImport()))
         {
            issues.add(new Issue(file, current.getLine(), current.getColumn(), rule.getId(),
                                 rule.getSeverity(), rule.getFixMode(),
                                 describe(rule, window.inImport)));
         } // end if
      } // end for
   } // end matchRules

   // Tracks dotted names so java.util.Date is seen as one qualified name.
   // Sets window.qualifiedName for the current identifier and returns the
   // updated chain.
   private static String updateQualifiedName(TokenWindow window, String chain)
   {
      Token current = window.current;
      window.qualifiedName = null;
      if (current.getType() == TokenType.IDENTIFIER)
      {
         if (isSymbol(window.previous, "."))
         {
            // "?" marks a qualifier that is not a plain name, such as this.x
            String prefix = (chain == null) ? "?" : chain;
            window.qualifiedName = prefix + "." + current.getText();
            return window.qualifiedName;
         } // end if
         return current.getText();
      } // end if
      if (isSymbol(current, "."))
         return chain;
      return null;
   } // end updateQualifiedName

   private static String describe(Rule rule, boolean inImport)
   {
      String prefix = inImport ? "import " : "";
      if (rule.getReplacement().isEmpty())
         return prefix + rule.getTrigger() + ": manual migration needed (see rule "
                + rule.getId() + ")";
      return prefix + rule.getTrigger() + " -> " + rule.getReplacement();
   } // end describe

   private static boolean isSymbol(Token token, String text)
   {
      return (token != null) && (token.getType() == TokenType.SYMBOL)
             && token.getText().equals(text);
   } // end isSymbol
} // end RuleEngine
