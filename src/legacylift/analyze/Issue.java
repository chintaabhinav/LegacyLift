package legacylift.analyze;

/** One detected problem in a source file: where it is, which rule found
    it, how serious it is, how it may be fixed, and a message for the
    report. Issues are immutable.
    Original (LegacyLift). */
public final class Issue
{
   private final String file;
   private final int line;
   private final int column;
   private final String ruleId;
   private final Severity severity;
   private final FixMode fixMode;
   private final String message;

   /** Creates an issue.
       Precondition: no argument is null; ruleId is not empty; line and
       column are at least 1.
       Postcondition: the issue holds the given values.
       Time complexity: O(1).
       @param file      Path of the file containing the issue.
       @param line      1-based line of the token that triggered it.
       @param column    1-based column of that token.
       @param ruleId    Id of the CSV rule or built-in detector, such as
                        "VECTOR" or "RAW_TYPE".
       @param severity  How serious the issue is.
       @param fixMode   How the issue may be fixed.
       @param message   A one-line explanation for the report.
       @throws IllegalArgumentException  if any argument is null, ruleId is
               empty, or line or column is less than 1. */
   public Issue(String file, int line, int column, String ruleId,
                Severity severity, FixMode fixMode, String message)
   {
      if ((file == null) || (ruleId == null) || (severity == null)
          || (fixMode == null) || (message == null))
         throw new IllegalArgumentException("Issue fields must not be null.");
      if (ruleId.isEmpty())
         throw new IllegalArgumentException("Rule id must not be empty.");
      if ((line < 1) || (column < 1))
         throw new IllegalArgumentException("Line and column must be at least 1.");
      this.file = file;
      this.line = line;
      this.column = column;
      this.ruleId = ruleId;
      this.severity = severity;
      this.fixMode = fixMode;
      this.message = message;
   } // end constructor

   /** Gets the path of the file containing this issue.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The file path. */
   public String getFile()
   {
      return file;
   } // end getFile

   /** Gets the 1-based line of the triggering token.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The line number. */
   public int getLine()
   {
      return line;
   } // end getLine

   /** Gets the 1-based column of the triggering token.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The column number. */
   public int getColumn()
   {
      return column;
   } // end getColumn

   /** Gets the id of the rule or detector that found this issue.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The rule id. */
   public String getRuleId()
   {
      return ruleId;
   } // end getRuleId

   /** Gets how serious this issue is.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The severity. */
   public Severity getSeverity()
   {
      return severity;
   } // end getSeverity

   /** Gets how this issue may be fixed.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The fix mode. */
   public FixMode getFixMode()
   {
      return fixMode;
   } // end getFixMode

   /** Gets the one-line explanation of this issue.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The message. */
   public String getMessage()
   {
      return message;
   } // end getMessage

   /** Describes this issue, such as:
       Bank.java:12:13 [VECTOR] MEDIUM CHECK - Vector -&gt; ArrayList ...
       Precondition: None. Postcondition: unchanged.
       Time complexity: O(length of the text).
       @return  A one-line description. */
   @Override
   public String toString()
   {
      return file + ":" + line + ":" + column + " [" + ruleId + "] " + severity
             + " " + fixMode + " - " + message;
   } // end toString
} // end Issue
