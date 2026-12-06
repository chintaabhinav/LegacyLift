package legacylift.analyze;

import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.scan.Token;
import legacylift.scan.TokenType;

/** Detects index-based for loops that could be enhanced for loops:
        for (int i = 0; i &lt; x.size(); i++) body
    where every use of i in the body is exactly x.get(i).
    Matching streams token by token: a header matcher recognizes the loop
    header; then each candidate loop watches its body until the body ends,
    and is reported only if every use of i was x.get(i). Candidates can
    nest (a loop inside a loop). A body without braces that contains a
    block is skipped rather than guessed at, so the detector never reports
    a loop it is unsure about.
    Original (LegacyLift). */
final class IndexForDetector implements Detector
{
   // "$I" = the index variable, "$X" = the collection
   private static final String[] HEADER = {
      "for", "(", "int", "$I", "=", "0", ";", "$I", "<", "$X", ".", "size", "(", ")",
      ";", "$I", "+", "+", ")"
   };
   private static final int HISTORY_SIZE = 4; // Enough to see "x . get (" before i

   private final String file;
   private final ListInterface<Issue> issues;
   private final ListInterface<LoopCandidate> candidates;
   private final Token[] history; // history[0] = previous token, history[1] = one before...

   private int headerPosition; // Next HEADER element to match; 0 = not matching
   private Token forToken;
   private String indexName;
   private String collectionName;

   IndexForDetector(String file, ListInterface<Issue> issues)
   {
      this.file = file;
      this.issues = issues;
      candidates = new AList<>();
      history = new Token[HISTORY_SIZE];
      headerPosition = 0;
   } // end constructor

   public void process(TokenWindow window)
   {
      Token token = window.current;
      for (int position = candidates.getLength(); position >= 1; position--)
      {
         if (advance(candidates.getEntry(position), token, window.next))
            candidates.remove(position);
      } // end for
      matchHeader(token);
      remember(token);
   } // end process

   // Feeds one body token to a candidate. Returns true when the body ends.
   private boolean advance(LoopCandidate loop, Token token, Token next)
   {
      if (!loop.started)
      {
         loop.started = true;
         if (isSymbol(token, "{"))
         {
            loop.braced = true;
            loop.depth = 1;
            return false;
         } // end if
      } // end if

      if (loop.braced)
      {
         if (isSymbol(token, "{"))
         {
            loop.depth++;
         }
         else if (isSymbol(token, "}"))
         {
            loop.depth--;
            if (loop.depth == 0)
            {
               report(loop);
               return true;
            } // end if
         } // end if
      }
      else
      {
         if (isSymbol(token, "{"))
            return true; // Braceless body containing a block: skip, do not guess
         if (isSymbol(token, "("))
            loop.parens++;
         else if (isSymbol(token, ")"))
            loop.parens--;
      } // end if

      if ((token.getType() == TokenType.IDENTIFIER) && token.getText().equals(loop.indexName))
         loop.valid = loop.valid && isGetCall(loop, next);

      if (!loop.braced && isSymbol(token, ";") && (loop.parens == 0))
      {
         report(loop);
         return true;
      } // end if
      return false;
   } // end advance

   // True if the tokens around the index are exactly "x . get ( i )".
   private boolean isGetCall(LoopCandidate loop, Token next)
   {
      return isSymbol(history[0], "(")
             && isIdentifier(history[1], "get")
             && isSymbol(history[2], ".")
             && isIdentifier(history[3], loop.collectionName)
             && isSymbol(next, ")");
   } // end isGetCall

   private void report(LoopCandidate loop)
   {
      if (!loop.valid)
         return;
      issues.add(new Issue(file, loop.line, loop.column, "INDEX_FOR", Severity.LOW,
                           FixMode.MANUAL, "Index loop uses " + loop.indexName + " only in "
                           + loop.collectionName + ".get(" + loop.indexName
                           + "): use for (Type item : " + loop.collectionName + ")"));
   } // end report

   // Advances the header matcher; starts a candidate when a header completes.
   private void matchHeader(Token token)
   {
      if (headerPosition > 0)
      {
         if (matchesHeaderElement(HEADER[headerPosition], token))
         {
            headerPosition++;
            if (headerPosition == HEADER.length)
            {
               candidates.add(new LoopCandidate(indexName, collectionName,
                                                forToken.getLine(), forToken.getColumn()));
               headerPosition = 0;
            } // end if
            return;
         } // end if
         headerPosition = 0; // Mismatch; this token may still start a new header
      } // end if

      if ((token.getType() == TokenType.KEYWORD) && token.getText().equals("for"))
      {
         headerPosition = 1;
         forToken = token;
      } // end if
   } // end matchHeader

   private boolean matchesHeaderElement(String expected, Token token)
   {
      if (expected.equals("$I"))
      {
         if (token.getType() != TokenType.IDENTIFIER)
            return false;
         if (headerPosition == 3) // First appearance: capture the name
         {
            indexName = token.getText();
            return true;
         } // end if
         return token.getText().equals(indexName);
      } // end if
      if (expected.equals("$X"))
      {
         if (token.getType() != TokenType.IDENTIFIER)
            return false;
         collectionName = token.getText();
         return true;
      } // end if
      return (token.getType() != TokenType.STRING_LITERAL)
             && (token.getType() != TokenType.CHAR_LITERAL)
             && token.getText().equals(expected);
   } // end matchesHeaderElement

   private void remember(Token token)
   {
      for (int index = HISTORY_SIZE - 1; index > 0; index--)
         history[index] = history[index - 1];
      history[0] = token;
   } // end remember

   private static boolean isSymbol(Token token, String text)
   {
      return (token != null) && (token.getType() == TokenType.SYMBOL)
             && token.getText().equals(text);
   } // end isSymbol

   private static boolean isIdentifier(Token token, String text)
   {
      return (token != null) && (token.getType() == TokenType.IDENTIFIER)
             && token.getText().equals(text);
   } // end isIdentifier

   // One loop whose header matched, being checked until its body ends.
   private static class LoopCandidate
   {
      private final String indexName;
      private final String collectionName;
      private final int line;    // Of the "for" keyword
      private final int column;
      private boolean valid;     // Every use of the index so far was x.get(i)
      private boolean started;   // Has the first body token been seen?
      private boolean braced;    // Body is { ... }
      private int depth;         // Brace depth inside a braced body
      private int parens;        // Parenthesis depth inside a braceless body

      private LoopCandidate(String index, String collection, int forLine, int forColumn)
      {
         indexName = index;
         collectionName = collection;
         line = forLine;
         column = forColumn;
         valid = true;
      } // end constructor
   } // end LoopCandidate
} // end IndexForDetector
