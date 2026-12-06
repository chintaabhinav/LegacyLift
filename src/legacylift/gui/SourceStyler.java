package legacylift.gui;

import java.io.IOException;
import java.io.StringReader;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.scan.Token;
import legacylift.scan.TokenType;
import legacylift.scan.Tokenizer;

/** The calculations behind the Issues tab's source view, with no Swing:
    which character ranges to color (keywords and literals, found with our
    Tokenizer, so a keyword inside a string or comment is never colored),
    converting a line and column to a character offset, finding the extent
    of the token to underline, and where to scroll so a line sits one third
    of the way down the view.
    Original (LegacyLift). */
public final class SourceStyler
{
   /** Span kind: a keyword (bold dark blue). */
   public static final int KEYWORD = 1;
   /** Span kind: a string or char literal (green). */
   public static final int LITERAL = 2;

   private SourceStyler()
   {
   } // end private constructor (static methods only)

   /** Finds the ranges of text to color.
       Precondition: text is not null and uses "\n" line endings.
       Postcondition: text is unchanged.
       Time complexity: O(length of text).
       @param text  The source text.
       @return  A new list of spans in text order. */
   public static ListInterface<Span> spans(String text)
   {
      if (text == null)
         throw new IllegalArgumentException("Text must not be null.");
      ListInterface<Integer> lineStarts = lineStarts(text);
      ListInterface<Span> spans = new AList<>();
      try (Tokenizer tokens = new Tokenizer(new StringReader(text)))
      {
         while (tokens.hasNext())
         {
            Token token = tokens.next();
            int kind = 0;
            if (token.getType() == TokenType.KEYWORD)
               kind = KEYWORD;
            else if ((token.getType() == TokenType.STRING_LITERAL)
                     || (token.getType() == TokenType.CHAR_LITERAL))
               kind = LITERAL;
            if (kind != 0)
               spans.add(new Span(offsetOf(lineStarts, token.getLine(), token.getColumn()),
                                  token.getText().length(), kind));
         } // end while
      }
      catch (IOException e)
      {
         // A StringReader never throws on close
      } // end try
      return spans;
   } // end spans

   /** Gets the offset where each line starts (entry k is line k's start).
       Precondition: text is not null. Postcondition: unchanged.
       Time complexity: O(length of text).
       @param text  The source text.
       @return  A new list of start offsets, one per line. */
   public static ListInterface<Integer> lineStarts(String text)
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

   /** Converts a 1-based line and column to a character offset, clamped to
       the text.
       Precondition: text is not null. Postcondition: unchanged.
       Time complexity: O(length of text).
       @param text    The source text.
       @param line    The 1-based line.
       @param column  The 1-based column.
       @return  The offset, between 0 and text.length(). */
   public static int offsetOf(String text, int line, int column)
   {
      return Math.min(offsetOf(lineStarts(text), line, column), text.length());
   } // end offsetOf

   /** Finds the token to underline at an offset: skips spaces and tabs, then
       covers an identifier (or a single other character).
       Precondition: text is not null; 0 &lt;= offset &lt;= text.length().
       Postcondition: unchanged. Time complexity: O(length of the token).
       @param text    The source text.
       @param offset  Where the issue's column points.
       @return  A two-element array {start, end} (end exclusive); start == end
                if there is nothing to underline on that line. */
   public static int[] tokenExtent(String text, int offset)
   {
      int start = offset;
      while ((start < text.length()) && ((text.charAt(start) == ' ')
                                         || (text.charAt(start) == '\t')))
         start++;
      if ((start >= text.length()) || (text.charAt(start) == '\n'))
         return new int[] {start, start};
      int end = start;
      if (Character.isJavaIdentifierStart(text.charAt(start)))
      {
         while ((end < text.length()) && Character.isJavaIdentifierPart(text.charAt(end)))
            end++;
      }
      else
      {
         end = start + 1;
      } // end if
      return new int[] {start, end};
   } // end tokenExtent

   /** Computes the scroll position that puts a line about one third of the
       way down the view, without scrolling past the top or bottom.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @param lineTop         The line's y position in the text.
       @param viewportHeight  The visible height.
       @param contentHeight   The full text height.
       @return  The y position to scroll to. */
   public static int scrollTarget(int lineTop, int viewportHeight, int contentHeight)
   {
      int target = lineTop - viewportHeight / 3;
      int maximum = Math.max(0, contentHeight - viewportHeight);
      return Math.max(0, Math.min(target, maximum));
   } // end scrollTarget

   private static int offsetOf(ListInterface<Integer> lineStarts, int line, int column)
   {
      int safeLine = Math.max(1, Math.min(line, lineStarts.getLength()));
      return lineStarts.getEntry(safeLine) + Math.max(0, column - 1);
   } // end offsetOf

   /** A range of text to color. */
   public static final class Span
   {
      private final int offset;
      private final int length;
      private final int kind;

      private Span(int spanOffset, int spanLength, int spanKind)
      {
         offset = spanOffset;
         length = spanLength;
         kind = spanKind;
      } // end constructor

      /** Gets the start offset.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The offset. */
      public int getOffset()
      {
         return offset;
      } // end getOffset

      /** Gets the length in characters.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The length. */
      public int getLength()
      {
         return length;
      } // end getLength

      /** Gets the kind: KEYWORD or LITERAL.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The kind. */
      public int getKind()
      {
         return kind;
      } // end getKind
   } // end Span
} // end SourceStyler
