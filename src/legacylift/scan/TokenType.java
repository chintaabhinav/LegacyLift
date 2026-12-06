package legacylift.scan;

/** The kinds of tokens the Tokenizer produces.
    KEYWORD includes Java's reserved words and the literals true, false,
    and null. Contextual words such as var, record, and yield are
    IDENTIFIERs. Each SYMBOL token is a single character.
    Original (LegacyLift). */
public enum TokenType
{
   IDENTIFIER,
   KEYWORD,
   SYMBOL,
   NUMBER,
   STRING_LITERAL,
   CHAR_LITERAL
} // end TokenType
