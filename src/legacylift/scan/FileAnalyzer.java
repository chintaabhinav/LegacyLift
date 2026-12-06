package legacylift.scan;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.ListInterface;
import legacylift.adt.StackInterface;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;
import legacylift.ds.LinkedStack;

/** Reads one Java file through the Tokenizer, token by token, and builds
    a FileSummary.
    Scope tracking extends BalanceChecker's idea: push on '{', pop on '}',
    using our LinkedStack. Each stack entry records what the brace opened
    (class, method, or other block). A '}' with nothing to match, or a
    '{' never closed, is reported with its line number.
    A second LinkedStack tracks parentheses, remembering for each '(' whether
    it started a method's parameter list or a "new X(...)" expression.
    Method detection: an identifier, then a parenthesized parameter list,
    then optionally a throws clause, then '{', at class-body level.
    Keywords such as if, for, while, switch, catch, and synchronized are
    KEYWORD tokens, never identifiers, so they cannot be mistaken for
    methods. "new X(...) {" opens an anonymous class, not a method.
    Nesting depth of a method = stack size now minus stack size just
    inside the method's own '{'.
    Original (LegacyLift). */
public final class FileAnalyzer
{
   // What a '{' opened
   private static final int CLASS_SCOPE = 1;
   private static final int METHOD_SCOPE = 2;
   private static final int BLOCK_SCOPE = 3;

   // What a '(' started
   private static final Integer OTHER_GROUP = 0;
   private static final Integer METHOD_GROUP = 1; // A method's parameter list
   private static final Integer NEW_GROUP = 2;    // Arguments of "new X(...)"

   // What the tokens after "package" or "import" are being collected for
   private static final int NO_HEADER = 0;
   private static final int PACKAGE_HEADER = 1;
   private static final int IMPORT_HEADER = 2;

   private final FileSummary summary;
   private final StackInterface<Scope> scopes;         // One entry per open '{'
   private final StackInterface<Integer> parenGroups;  // One entry per open '('
   private final ListInterface<Scope> openMethods;     // Methods whose bodies are open
   private final DictionaryInterface<String, Boolean> seenIdentifiers;

   private Token previous;        // Token just before the current one
   private Token beforePrevious;  // Token before that
   private Integer closedGroup;   // Kind of the ')' group just closed, if still relevant
   private boolean inThrowsClause;
   private boolean newPending;    // Saw "new" and no '(' yet
   private String methodName;     // Candidate method name and line
   private int methodLine;
   private boolean expectClassName;
   private String pendingClassName; // Declared class waiting for its '{'
   private int pendingClassLine;
   private int headerMode;
   private StringBuilder headerText;

   private FileAnalyzer(String fileName)
   {
      summary = new FileSummary(fileName);
      scopes = new LinkedStack<>();
      parenGroups = new LinkedStack<>();
      openMethods = new AList<>();
      seenIdentifiers = new HashedDictionary<>();
      closedGroup = OTHER_GROUP;
      headerMode = NO_HEADER;
   } // end constructor

   /** Analyzes one Java source file.
       Precondition: file is not null and is readable.
       Postcondition: the file is unchanged; brace problems are listed in
       the summary's errors instead of being thrown.
       Time complexity: O(T x M) for T tokens and M methods open at once
       (M is almost always 1), so O(T) in practice.
       @param file  The Java source file.
       @return  A new summary of the file.
       @throws IllegalArgumentException  if file is null.
       @throws IOException  if the file cannot be read. */
   public static FileSummary analyze(File file) throws IOException
   {
      if (file == null)
         throw new IllegalArgumentException("File must not be null.");
      try (Tokenizer tokens = new Tokenizer(file))
      {
         return analyze(tokens, file.getPath());
      }
      catch (UncheckedIOException e)
      {
         throw e.getCause();
      } // end try
   } // end analyze

   /** Analyzes Java source read from any character source, such as a
       StringReader in tests. The source is closed afterward.
       Precondition: source and name are not null.
       Postcondition: brace problems are listed in the summary's errors.
       Time complexity: O(T) for T tokens in practice.
       @param source  The Java source characters.
       @param name    A name to record as the summary's file name.
       @return  A new summary of the source.
       @throws IllegalArgumentException  if source or name is null.
       @throws IOException  if reading fails. */
   public static FileSummary analyze(Reader source, String name) throws IOException
   {
      if ((source == null) || (name == null))
         throw new IllegalArgumentException("Source and name must not be null.");
      try (Tokenizer tokens = new Tokenizer(source))
      {
         return analyze(tokens, name);
      }
      catch (UncheckedIOException e)
      {
         throw e.getCause();
      } // end try
   } // end analyze

   private static FileSummary analyze(Tokenizer tokens, String name)
   {
      FileAnalyzer analyzer = new FileAnalyzer(name);
      while (tokens.hasNext())
         analyzer.process(tokens.next());
      analyzer.finish();
      return analyzer.summary;
   } // end analyze

   // Handles one token.
   private void process(Token token)
   {
      if (token.getType() == TokenType.IDENTIFIER)
         recordIdentifier(token.getText());

      if (headerMode != NO_HEADER)
      {
         collectHeader(token);
      }
      else if (scopes.isEmpty() && isKeyword(token, "package"))
      {
         startHeader(PACKAGE_HEADER);
      }
      else if (scopes.isEmpty() && isKeyword(token, "import"))
      {
         startHeader(IMPORT_HEADER);
      }
      else
      {
         noticeClassDeclaration(token);
         processStructure(token);
      } // end if

      beforePrevious = previous;
      previous = token;
   } // end process

   // Tracks braces, parentheses, method bodies, and method detection.
   private void processStructure(Token token)
   {
      if (isSymbol(token, "}"))
      {
         closeScope(token);
         appendToOpenMethods(token); // Belongs to any enclosing method's body
         closedGroup = OTHER_GROUP;
         return;
      } // end if

      appendToOpenMethods(token);

      if (isSymbol(token, "{"))
      {
         openScope(token);
         closedGroup = OTHER_GROUP;
         newPending = false;
      }
      else if (isSymbol(token, "("))
      {
         parenGroups.push(classifyGroup());
         newPending = false;
         closedGroup = OTHER_GROUP;
      }
      else if (isSymbol(token, ")"))
      {
         closedGroup = parenGroups.isEmpty() ? OTHER_GROUP : parenGroups.pop();
         inThrowsClause = false;
      }
      else if (isKeyword(token, "new"))
      {
         newPending = true;
         closedGroup = OTHER_GROUP;
      }
      else if (isSymbol(token, "["))
      {
         newPending = false; // Array creation, not an object
         closedGroup = OTHER_GROUP;
      }
      else if (closedGroup.equals(METHOD_GROUP) && isKeyword(token, "throws"))
      {
         inThrowsClause = true;
      }
      else if (closedGroup.equals(METHOD_GROUP) && inThrowsClause && isThrowsPart(token))
      {
         // Still inside "throws A, b.C" - keep waiting for '{'
      }
      else
      {
         closedGroup = OTHER_GROUP; // Anything else ends a pending method header
      } // end if
   } // end processStructure

   // Decides what a '(' starts, from the tokens just before it.
   private Integer classifyGroup()
   {
      if (newPending)
         return NEW_GROUP;
      boolean methodShape = parenGroups.isEmpty() && atClassBodyLevel()
                            && (pendingClassName == null)
                            && (previous != null) && (previous.getType() == TokenType.IDENTIFIER)
                            && !isSymbol(beforePrevious, ".")
                            && !isSymbol(beforePrevious, "@");
      if (methodShape)
      {
         methodName = previous.getText();
         methodLine = previous.getLine();
         return METHOD_GROUP;
      } // end if
      return OTHER_GROUP;
   } // end classifyGroup

   // Pushes a scope for '{' and updates nesting depths.
   private void openScope(Token brace)
   {
      String enclosingClass = scopes.isEmpty() ? "" : scopes.peek().className;
      Scope scope;
      if (pendingClassName != null)
      {
         scope = new Scope(CLASS_SCOPE, brace.getLine(), pendingClassName);
         scope.classInfo = new FileSummary.ClassInfo(pendingClassName, pendingClassLine);
         summary.addClass(scope.classInfo);
         pendingClassName = null;
      }
      else if (closedGroup.equals(METHOD_GROUP))
      {
         scope = new Scope(METHOD_SCOPE, brace.getLine(), enclosingClass);
         scope.methodInfo = new FileSummary.MethodInfo(enclosingClass, methodName, methodLine);
         scope.body = new StringBuilder();
         summary.addMethod(scope.methodInfo);
      }
      else if (closedGroup.equals(NEW_GROUP))
      {
         scope = new Scope(CLASS_SCOPE, brace.getLine(), enclosingClass); // Anonymous class
      }
      else
      {
         scope = new Scope(BLOCK_SCOPE, brace.getLine(), enclosingClass);
      } // end if

      scopes.push(scope);
      scope.baseSize = scopes.size();

      for (int position = 1; position <= openMethods.getLength(); position++)
      {
         Scope method = openMethods.getEntry(position);
         int depth = scopes.size() - method.baseSize;
         if (depth > method.methodInfo.getMaxNestingDepth())
            method.methodInfo.setMaxNestingDepth(depth);
      } // end for

      if (scope.kind == METHOD_SCOPE)
         openMethods.add(scope);
   } // end openScope

   // Pops the scope for '}', or reports an unmatched '}'.
   private void closeScope(Token brace)
   {
      if (scopes.isEmpty())
      {
         summary.addError("Line " + brace.getLine() + ": unmatched '}' (no open '{')");
         return;
      } // end if

      Scope scope = scopes.pop();
      if (scope.classInfo != null)
         scope.classInfo.setEndLine(brace.getLine());
      if (scope.kind == METHOD_SCOPE)
      {
         scope.methodInfo.setEndLine(brace.getLine());
         scope.methodInfo.setNormalizedBody(scope.body.toString());
         openMethods.remove(openMethods.getLength()); // The innermost open method
      } // end if
   } // end closeScope

   // At end of input, reports every '{' that was never closed.
   private void finish()
   {
      while (!scopes.isEmpty())
      {
         Scope scope = scopes.pop();
         summary.addError("Line " + scope.line + ": '{' is never closed");
      } // end while
   } // end finish

   // Remembers a class, interface, enum, or record declaration until its '{'.
   private void noticeClassDeclaration(Token token)
   {
      boolean typeKeyword = isKeyword(token, "class") || isKeyword(token, "interface")
                            || isKeyword(token, "enum");
      if (typeKeyword && !isSymbol(previous, ".")) // Not "Foo.class"
      {
         expectClassName = true;
         pendingClassLine = token.getLine();
      }
      else if (expectClassName && (token.getType() == TokenType.IDENTIFIER))
      {
         pendingClassName = token.getText();
         expectClassName = false;
      }
      else if ((token.getType() == TokenType.IDENTIFIER) && (previous != null)
               && (previous.getType() == TokenType.IDENTIFIER)
               && previous.getText().equals("record") && atTypeLevel())
      {
         pendingClassName = token.getText();
         pendingClassLine = previous.getLine();
      } // end if
   } // end noticeClassDeclaration

   private void startHeader(int mode)
   {
      headerMode = mode;
      headerText = new StringBuilder();
   } // end startHeader

   // Collects "a.b.C" after package or import, up to ';'.
   private void collectHeader(Token token)
   {
      if (isSymbol(token, ";"))
      {
         if (headerMode == PACKAGE_HEADER)
            summary.setPackageName(headerText.toString());
         else
            summary.addImport(headerText.toString());
         headerMode = NO_HEADER;
      }
      else if (isKeyword(token, "static"))
      {
         headerText.append("static ");
      }
      else
      {
         headerText.append(token.getText());
      } // end if
   } // end collectHeader

   private void recordIdentifier(String identifier)
   {
      if (!seenIdentifiers.contains(identifier))
      {
         seenIdentifiers.add(identifier, Boolean.TRUE);
         summary.addIdentifier(identifier);
      } // end if
   } // end recordIdentifier

   // Adds the token's text to the body of every open method.
   private void appendToOpenMethods(Token token)
   {
      for (int position = 1; position <= openMethods.getLength(); position++)
      {
         Scope method = openMethods.getEntry(position);
         if (method.body.length() > 0)
            method.body.append(' ');
         method.body.append(token.getText());
         method.methodInfo.incrementBodyTokenCount();
      } // end for
   } // end appendToOpenMethods

   // True when the innermost open brace is a class body.
   private boolean atClassBodyLevel()
   {
      return !scopes.isEmpty() && (scopes.peek().kind == CLASS_SCOPE);
   } // end atClassBodyLevel

   // True at top level or directly in a class body.
   private boolean atTypeLevel()
   {
      return scopes.isEmpty() || (scopes.peek().kind == CLASS_SCOPE);
   } // end atTypeLevel

   private static boolean isThrowsPart(Token token)
   {
      return (token.getType() == TokenType.IDENTIFIER) || isSymbol(token, ".")
             || isSymbol(token, ",");
   } // end isThrowsPart

   private static boolean isSymbol(Token token, String text)
   {
      return (token != null) && (token.getType() == TokenType.SYMBOL)
             && token.getText().equals(text);
   } // end isSymbol

   private static boolean isKeyword(Token token, String text)
   {
      return (token != null) && (token.getType() == TokenType.KEYWORD)
             && token.getText().equals(text);
   } // end isKeyword

   // One open '{': what it opened and, for methods, the body so far.
   private static class Scope
   {
      private final int kind;
      private final int line;          // Line of the '{'
      private final String className;  // Nearest enclosing named class
      private int baseSize;            // Stack size just after this '{' was pushed
      private FileSummary.ClassInfo classInfo;   // For named classes
      private FileSummary.MethodInfo methodInfo; // For methods
      private StringBuilder body;                // For methods

      private Scope(int scopeKind, int braceLine, String enclosingClassName)
      {
         kind = scopeKind;
         line = braceLine;
         className = enclosingClassName;
      } // end constructor
   } // end Scope
} // end FileAnalyzer
