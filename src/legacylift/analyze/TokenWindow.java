package legacylift.analyze;

import legacylift.scan.Token;

/** The engine's view of the token stream at one moment: the current token,
    the one before it, one token of lookahead, the full dotted name if the
    current identifier is qualified, and whether it is inside an import
    statement. RuleEngine updates one window per token and hands it to the
    CSV matcher and each detector.
    Package-private data holder (fields are set only by RuleEngine).
    Original (LegacyLift). */
final class TokenWindow
{
   Token previous;        // null at the start of the file
   Token current;
   Token next;            // null at the end of the file
   String qualifiedName;  // "java.util.Date" for java.util.Date; null if not qualified
   boolean inImport;      // True between "import" and its ';'
} // end TokenWindow
