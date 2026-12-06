package legacylift.analyze;

import legacylift.adt.ListInterface;
import legacylift.scan.Token;
import legacylift.scan.TokenType;

/** Detects raw types: List, ArrayList, Map, HashMap, Set, HashSet,
    Collection, or Iterator used as a type with no type arguments.
    A name counts as "used as a type" when it is followed by
    - an identifier (List items, List getItems()),
    - '[' (List[] arrays, except new List[n], which Java requires raw),
    - '>' or ',' (inside type arguments, such as Map&lt;String, List&gt;),
    - '(' after new (new ArrayList()),
    - ')' after '(' (a cast, (List) x), or
    - '{' or ',' after extends or implements.
    Not flagged: a following '&lt;', calls such as List.of(...), import lines,
    and project classes that happen to share a name (FileContext decides
    whether the name means java.util's class).
    Original (LegacyLift). */
final class RawTypeDetector implements Detector
{
   private static final String[] RAW_TYPE_NAMES = {
      "List", "ArrayList", "Map", "HashMap", "Set", "HashSet", "Collection", "Iterator"
   };

   private final String file;
   private final ListInterface<Issue> issues;
   private final FileContext context;

   RawTypeDetector(String file, ListInterface<Issue> issues, FileContext context)
   {
      this.file = file;
      this.issues = issues;
      this.context = context;
   } // end constructor

   public void process(TokenWindow window)
   {
      Token current = window.current;
      if ((current.getType() != TokenType.IDENTIFIER) || window.inImport
          || !isRawTypeName(current.getText()) || !isTypeUse(window.previous, window.next))
         return;
      if (!context.refersTo(current.getText(), window.qualifiedName,
                            "java.util." + current.getText()))
         return;

      issues.add(new Issue(file, current.getLine(), current.getColumn(), "RAW_TYPE",
                           Severity.MEDIUM, FixMode.MANUAL,
                           "Raw type " + current.getText() + ": add type arguments, such as "
                           + current.getText() + "<String>"));
   } // end process

   private static boolean isTypeUse(Token previous, Token next)
   {
      if (next == null)
         return false;
      boolean afterNew = isKeyword(previous, "new");
      boolean afterExtends = isKeyword(previous, "extends") || isKeyword(previous, "implements");
      return (next.getType() == TokenType.IDENTIFIER)
             || (isSymbol(next, "[") && !afterNew)
             || isSymbol(next, ">")
             || isSymbol(next, ",")
             || (isSymbol(next, "(") && afterNew)
             || (isSymbol(next, ")") && isSymbol(previous, "("))
             || (isSymbol(next, "{") && afterExtends);
   } // end isTypeUse

   private static boolean isRawTypeName(String text)
   {
      for (int index = 0; index < RAW_TYPE_NAMES.length; index++)
      {
         if (RAW_TYPE_NAMES[index].equals(text))
            return true;
      } // end for
      return false;
   } // end isRawTypeName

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
} // end RawTypeDetector
