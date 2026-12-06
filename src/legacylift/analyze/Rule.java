package legacylift.analyze;

import legacylift.scan.Token;

/** One rewrite rule loaded from rules/rules.csv. A rule fires on a single
    identifier token (the trigger), optionally only when the token before
    or after it has an exact text. Rules are immutable.
    Original (LegacyLift). */
public final class Rule
{
   private final String id;
   private final String trigger;
   private final String triggerImport;
   private final String prevToken;
   private final String nextToken;
   private final String replacement;
   private final String requiredImport;
   private final Severity severity;
   private final FixMode fixMode;
   private final String description;

   /** Creates a rule. Optional text fields are empty strings, never null.
       Precondition: no argument is null; id and trigger are not empty.
       Postcondition: the rule holds the given values.
       Time complexity: O(1).
       @param id              Unique rule id, such as "VECTOR".
       @param trigger         The identifier that triggers the rule.
       @param triggerImport   Fully qualified class the trigger must refer
                              to (such as "java.util.Vector"), or "" for a
                              java.lang class.
       @param prevToken       Exact text the previous token must have, or "".
       @param nextToken       Exact text the next token must have, or "".
       @param replacement     Replacement identifier, or "" if none.
       @param requiredImport  Import the replacement needs, or "".
       @param severity        How serious a match is.
       @param fixMode         How a match may be fixed.
       @param description     Why the trigger is legacy.
       @throws IllegalArgumentException  if any argument is null, or id or
               trigger is empty. */
   public Rule(String id, String trigger, String triggerImport, String prevToken,
               String nextToken, String replacement, String requiredImport,
               Severity severity, FixMode fixMode, String description)
   {
      if ((id == null) || (trigger == null) || (triggerImport == null)
          || (prevToken == null) || (nextToken == null) || (replacement == null)
          || (requiredImport == null) || (severity == null) || (fixMode == null)
          || (description == null))
         throw new IllegalArgumentException("Rule fields must not be null.");
      if (id.isEmpty() || trigger.isEmpty())
         throw new IllegalArgumentException("Rule id and trigger must not be empty.");
      this.id = id;
      this.trigger = trigger;
      this.triggerImport = triggerImport;
      this.prevToken = prevToken;
      this.nextToken = nextToken;
      this.replacement = replacement;
      this.requiredImport = requiredImport;
      this.severity = severity;
      this.fixMode = fixMode;
      this.description = description;
   } // end constructor

   /** Sees whether the neighbors of a trigger token satisfy this rule's
       prevToken and nextToken conditions. An empty condition matches
       anything, including no token.
       Precondition: None (either token may be null, meaning no token).
       Postcondition: unchanged.
       Time complexity: O(length of the condition text).
       @param previous  The token before the trigger, or null if none.
       @param next      The token after the trigger, or null if none.
       @return  True if both conditions hold. */
   public boolean neighborsMatch(Token previous, Token next)
   {
      boolean previousOK = prevToken.isEmpty()
                           || ((previous != null) && previous.getText().equals(prevToken));
      boolean nextOK = nextToken.isEmpty()
                       || ((next != null) && next.getText().equals(nextToken));
      return previousOK && nextOK;
   } // end neighborsMatch

   /** Gets the rule id.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The id. */
   public String getId()
   {
      return id;
   } // end getId

   /** Gets the trigger identifier.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The trigger. */
   public String getTrigger()
   {
      return trigger;
   } // end getTrigger

   /** Gets the fully qualified class the trigger must refer to.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The class name, or "" for a java.lang class. */
   public String getTriggerImport()
   {
      return triggerImport;
   } // end getTriggerImport

   /** Gets the required previous-token text.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The text, or "" if any token is allowed. */
   public String getPrevToken()
   {
      return prevToken;
   } // end getPrevToken

   /** Gets the required next-token text.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The text, or "" if any token is allowed. */
   public String getNextToken()
   {
      return nextToken;
   } // end getNextToken

   /** Gets the replacement identifier.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The replacement, or "" if the rule has none. */
   public String getReplacement()
   {
      return replacement;
   } // end getReplacement

   /** Gets the import the replacement needs.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The import, or "" if none is needed. */
   public String getRequiredImport()
   {
      return requiredImport;
   } // end getRequiredImport

   /** Gets the severity.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The severity. */
   public Severity getSeverity()
   {
      return severity;
   } // end getSeverity

   /** Gets the fix mode.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The fix mode. */
   public FixMode getFixMode()
   {
      return fixMode;
   } // end getFixMode

   /** Gets the explanation of why the trigger is legacy.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The description. */
   public String getDescription()
   {
      return description;
   } // end getDescription

   /** Describes this rule, such as: VECTOR: Vector -&gt; ArrayList (MEDIUM, CHECK).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  A one-line description. */
   @Override
   public String toString()
   {
      String target = replacement.isEmpty() ? "(manual)" : replacement;
      return id + ": " + trigger + " -> " + target + " (" + severity + ", " + fixMode + ")";
   } // end toString
} // end Rule
