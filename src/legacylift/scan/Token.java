package legacylift.scan;

/** One token read from a Java source file: its type, exact text, and
    the line and column where it starts (both 1-based).
    Original (LegacyLift). */
public final class Token
{
   private final TokenType type;
   private final String text;
   private final int line;
   private final int column;

   /** Creates a token.
       Precondition: type and text are not null; line and column are at least 1.
       Postcondition: the token holds the given values.
       Time complexity: O(1).
       @param type    The kind of token.
       @param text    The token's exact text from the source.
       @param line    The 1-based line where the token starts.
       @param column  The 1-based column where the token starts.
       @throws IllegalArgumentException  if type or text is null, or
               line or column is less than 1. */
   public Token(TokenType type, String text, int line, int column)
   {
      if ((type == null) || (text == null))
         throw new IllegalArgumentException("Token type and text must not be null.");
      if ((line < 1) || (column < 1))
         throw new IllegalArgumentException("Line and column must be at least 1.");
      this.type = type;
      this.text = text;
      this.line = line;
      this.column = column;
   } // end constructor

   /** Gets this token's type.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The token type. */
   public TokenType getType()
   {
      return type;
   } // end getType

   /** Gets this token's exact text. String and char literals include
       their quotes.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The token text. */
   public String getText()
   {
      return text;
   } // end getText

   /** Gets the 1-based line where this token starts.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The line number. */
   public int getLine()
   {
      return line;
   } // end getLine

   /** Gets the 1-based column where this token starts.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The column number. */
   public int getColumn()
   {
      return column;
   } // end getColumn

   /** Describes this token, such as: IDENTIFIER 'Vector' at 12:13.
       Precondition: None. Postcondition: unchanged. Time complexity: O(length of text).
       @return  A description of the token. */
   @Override
   public String toString()
   {
      return type + " '" + text + "' at " + line + ":" + column;
   } // end toString
} // end Token
