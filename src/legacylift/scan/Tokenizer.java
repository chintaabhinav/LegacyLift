package legacylift.scan;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.NoSuchElementException;
import legacylift.adt.DictionaryInterface;
import legacylift.ds.HashedDictionary;

/** Streams the tokens of one Java source file, one at a time, through
    hasNext() and next(). It reads characters as it goes and keeps only
    the next token, never a list of all tokens (CLAUDE.md rule), so
    memory use does not grow with file size.
    Comments (line, block, and Javadoc) are skipped. String literals,
    text blocks, and char literals are single tokens, so a rule can never
    match a word inside them. Each symbol is one character; for example,
    "==" is two '=' tokens.
    Keyword lookup uses our HashedDictionary.
    Close the tokenizer when done (it implements AutoCloseable).
    Original (LegacyLift). */
public class Tokenizer implements Iterator<Token>, AutoCloseable
{
   private static final String[] KEYWORD_LIST = {
      "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char",
      "class", "const", "continue", "default", "do", "double", "else", "enum",
      "extends", "final", "finally", "float", "for", "goto", "if", "implements",
      "import", "instanceof", "int", "interface", "long", "native", "new",
      "package", "private", "protected", "public", "return", "short", "static",
      "strictfp", "super", "switch", "synchronized", "this", "throw", "throws",
      "transient", "try", "void", "volatile", "while", "true", "false", "null"
   };
   private static final DictionaryInterface<String, Boolean> KEYWORDS = createKeywordTable();

   private static final int END = -1;    // No more characters
   private static final int BOM = 0xFEFF; // Byte-order mark some editors add

   private final Reader reader;
   private int current;   // Character being examined, or END
   private int lookahead; // Character after current, or END
   private int line;      // Line of current
   private int column;    // Column of current
   private Token nextToken; // Token next() will return; null at end of input

   /** Creates a tokenizer that reads a file as UTF-8.
       Precondition: file is not null and is readable.
       Postcondition: the tokenizer is positioned before the first token.
       Time complexity: O(1) plus the cost of reading the first token.
       @param file  The Java source file to read.
       @throws IllegalArgumentException  if file is null.
       @throws IOException  if the file cannot be opened or read. */
   public Tokenizer(File file) throws IOException
   {
      this(openFile(file));
   } // end constructor

   /** Creates a tokenizer that reads from any character source,
       such as a StringReader in tests.
       Precondition: source is not null.
       Postcondition: the tokenizer is positioned before the first token.
       Time complexity: O(1) plus the cost of reading the first token.
       @param source  The characters to tokenize.
       @throws IllegalArgumentException  if source is null.
       @throws UncheckedIOException  if reading fails. */
   public Tokenizer(Reader source)
   {
      if (source == null)
         throw new IllegalArgumentException("Source must not be null.");
      reader = source;
      line = 1;
      column = 1;
      current = readChar();
      lookahead = (current == END) ? END : readChar();
      nextToken = readToken();
   } // end constructor

   /** Sees whether another token is available.
       Precondition: None.
       Postcondition: the tokenizer is unchanged.
       Time complexity: O(1).
       @return  True if next() will return a token. */
   public boolean hasNext()
   {
      return nextToken != null;
   } // end hasNext

   /** Returns the next token and reads ahead to the one after it.
       Precondition: hasNext() is true.
       Postcondition: the returned token is consumed.
       Time complexity: O(length of the following token, plus any
       whitespace and comments before it).
       @return  The next token.
       @throws NoSuchElementException  if there are no more tokens.
       @throws UncheckedIOException  if reading fails. */
   public Token next()
   {
      if (nextToken == null)
         throw new NoSuchElementException("No more tokens.");
      Token result = nextToken;
      nextToken = readToken();
      return result;
   } // end next

   /** Closes the underlying reader.
       Precondition: None.
       Postcondition: no more characters can be read.
       Time complexity: O(1).
       @throws IOException  if closing fails. */
   public void close() throws IOException
   {
      reader.close();
   } // end close

   // Reads the token starting at current, or returns null at end of input.
   // (null is private to this class; callers use hasNext().)
   private Token readToken()
   {
      skipWhitespaceAndComments();
      if (current == END)
         return null;

      int startLine = line;
      int startColumn = column;
      if (Character.isJavaIdentifierStart(current))
         return readWord(startLine, startColumn);
      if (isDigit(current) || ((current == '.') && isDigit(lookahead)))
         return readNumber(startLine, startColumn);
      if (current == '"')
         return readString(startLine, startColumn);
      if (current == '\'')
         return readCharLiteral(startLine, startColumn);

      String symbol = String.valueOf((char) current);
      advance();
      return new Token(TokenType.SYMBOL, symbol, startLine, startColumn);
   } // end readToken

   // Skips spaces, tabs, newlines, a byte-order mark, and all comments.
   private void skipWhitespaceAndComments()
   {
      boolean skipping = true;
      while (skipping)
      {
         if ((current != END) && (Character.isWhitespace(current) || (current == BOM)))
         {
            advance();
         }
         else if ((current == '/') && (lookahead == '/')) // Line comment
         {
            while ((current != END) && (current != '\n'))
               advance();
         }
         else if ((current == '/') && (lookahead == '*')) // Block or Javadoc comment
         {
            advance();
            advance();
            while ((current != END) && !((current == '*') && (lookahead == '/')))
               advance();
            if (current != END)
            {
               advance(); // '*'
               advance(); // '/'
            } // end if
         }
         else
         {
            skipping = false;
         } // end if
      } // end while
   } // end skipWhitespaceAndComments

   // Reads an identifier or keyword.
   private Token readWord(int startLine, int startColumn)
   {
      StringBuilder text = new StringBuilder();
      while ((current != END) && Character.isJavaIdentifierPart(current))
      {
         text.append((char) current);
         advance();
      } // end while
      String word = text.toString();
      TokenType type = KEYWORDS.contains(word) ? TokenType.KEYWORD : TokenType.IDENTIFIER;
      return new Token(type, word, startLine, startColumn);
   } // end readWord

   // Reads a number such as 42, 3.14, 1.5e-3, 0xFF, 10_000L, or .5f.
   private Token readNumber(int startLine, int startColumn)
   {
      StringBuilder text = new StringBuilder();
      boolean hex = (current == '0') && ((lookahead == 'x') || (lookahead == 'X'));
      int previous = 0;
      boolean reading = true;
      while (reading && (current != END))
      {
         boolean exponentSign = ((current == '+') || (current == '-')) && !hex
                                && ((previous == 'e') || (previous == 'E'));
         if (Character.isLetterOrDigit(current) || (current == '_') || (current == '.')
             || exponentSign)
         {
            text.append((char) current);
            previous = current;
            advance();
         }
         else
         {
            reading = false;
         } // end if
      } // end while
      return new Token(TokenType.NUMBER, text.toString(), startLine, startColumn);
   } // end readNumber

   // Reads a string literal or a text block ("""...""") as one token.
   // An ordinary string that is not closed ends at the end of its line.
   private Token readString(int startLine, int startColumn)
   {
      StringBuilder text = new StringBuilder();
      text.append('"');
      advance();

      if ((current == '"') && (lookahead == '"')) // Text block
      {
         text.append("\"\"");
         advance();
         advance();
         readTextBlockBody(text);
      }
      else
      {
         while ((current != END) && (current != '"') && (current != '\n'))
         {
            if (current == '\\') // Escape: keep the next character too
            {
               text.append('\\');
               advance();
               if ((current == END) || (current == '\n'))
                  break;
            } // end if
            text.append((char) current);
            advance();
         } // end while
         if (current == '"')
         {
            text.append('"');
            advance();
         } // end if
      } // end if
      return new Token(TokenType.STRING_LITERAL, text.toString(), startLine, startColumn);
   } // end readString

   // Reads the rest of a text block, through its closing """.
   private void readTextBlockBody(StringBuilder text)
   {
      while (current != END)
      {
         if (current == '\\')
         {
            text.append('\\');
            advance();
            if (current != END)
            {
               text.append((char) current);
               advance();
            } // end if
         }
         else if ((current == '"') && (lookahead == '"'))
         {
            text.append("\"\"");
            advance();
            advance();
            if (current == '"')
            {
               text.append('"');
               advance();
               return; // Closing """
            } // end if
         }
         else
         {
            text.append((char) current);
            advance();
         } // end if
      } // end while
   } // end readTextBlockBody

   // Reads a char literal such as 'a', '{', or '\''.
   private Token readCharLiteral(int startLine, int startColumn)
   {
      StringBuilder text = new StringBuilder();
      text.append('\'');
      advance();
      while ((current != END) && (current != '\'') && (current != '\n'))
      {
         if (current == '\\')
         {
            text.append('\\');
            advance();
            if ((current == END) || (current == '\n'))
               break;
         } // end if
         text.append((char) current);
         advance();
      } // end while
      if (current == '\'')
      {
         text.append('\'');
         advance();
      } // end if
      return new Token(TokenType.CHAR_LITERAL, text.toString(), startLine, startColumn);
   } // end readCharLiteral

   // Moves to the next character, updating line and column.
   private void advance()
   {
      if (current == '\n')
      {
         line++;
         column = 1;
      }
      else if (current != END)
      {
         column++;
      } // end if
      current = lookahead;
      lookahead = (current == END) ? END : readChar();
   } // end advance

   private int readChar()
   {
      try
      {
         return reader.read();
      }
      catch (IOException e)
      {
         throw new UncheckedIOException(e);
      } // end try
   } // end readChar

   private static boolean isDigit(int character)
   {
      return (character >= '0') && (character <= '9');
   } // end isDigit

   private static Reader openFile(File file) throws IOException
   {
      if (file == null)
         throw new IllegalArgumentException("File must not be null.");
      return new BufferedReader(new FileReader(file, StandardCharsets.UTF_8));
   } // end openFile

   private static DictionaryInterface<String, Boolean> createKeywordTable()
   {
      DictionaryInterface<String, Boolean> table = new HashedDictionary<>(KEYWORD_LIST.length);
      for (int index = 0; index < KEYWORD_LIST.length; index++)
         table.add(KEYWORD_LIST[index], Boolean.TRUE);
      return table;
   } // end createKeywordTable
} // end Tokenizer
