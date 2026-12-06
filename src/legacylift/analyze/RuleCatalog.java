package legacylift.analyze;

import java.util.NoSuchElementException;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.ListInterface;
import legacylift.ds.HashedDictionary;

/** Explanations of every rule, for the Issues tab's "Why this matters"
    panel. Rules from rules.csv use their own description; the built-in rules
    (found by the detectors and the structural analyzer, not by the CSV) get
    plain-language descriptions here. Both are stored in one HashedDictionary
    keyed by rule id, so a lookup is O(1) on average.
    Original (LegacyLift). */
public final class RuleCatalog
{
   /** The rules that are not in rules.csv. */
   public static final String[] BUILT_IN_IDS = {"CYCLE", "HIGH_IMPACT", "DEAD_CLASS",
      "LONG_METHOD", "DEEP_NESTING", "DUPLICATE_CODE", "RAW_TYPE", "INDEX_FOR", "FINALLY_CLOSE"};

   private static final String DEFAULT_SHORT_NAME = "legacy pattern";

   private final DictionaryInterface<String, Entry> entries; // Rule id -> name and description
   private final DictionaryInterface<String, Rule> csvRules;  // Rule id -> CSV rule

   /** Creates a catalog of the built-in rules and the given CSV rules.
       Precondition: rules is not null.
       Postcondition: every built-in rule and every CSV rule has an entry.
       Time complexity: O(r) for r CSV rules.
       @param rules  The rules loaded from rules.csv (RuleLoader.load).
       @throws IllegalArgumentException  if rules is null. */
   public RuleCatalog(ListInterface<Rule> rules)
   {
      if (rules == null)
         throw new IllegalArgumentException("Rules must not be null.");
      entries = new HashedDictionary<>();
      csvRules = new HashedDictionary<>();
      addBuiltIns();
      for (int position = 1; position <= rules.getLength(); position++)
      {
         Rule rule = rules.getEntry(position);
         csvRules.add(rule.getId(), rule);
         entries.add(rule.getId(), new Entry(shortNameOfCsvRule(rule.getId()),
                                             rule.getDescription()));
      } // end for
   } // end constructor

   /** Sees whether a rule id has an explanation.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1) average.
       @param ruleId  A rule id such as "VECTOR".
       @return  True if the catalog knows the rule. */
   public boolean contains(String ruleId)
   {
      return (ruleId != null) && entries.contains(ruleId);
   } // end contains

   /** Gets a rule's short name, such as "legacy collection" for VECTOR.
       Precondition: contains(ruleId). Postcondition: unchanged.
       Time complexity: O(1) average.
       @param ruleId  A rule id.
       @return  The short name.
       @throws NoSuchElementException  if the rule is unknown. */
   public String getShortName(String ruleId)
   {
      return entryOf(ruleId).shortName;
   } // end getShortName

   /** Gets a rule's plain-language description of why it is a problem.
       Precondition: contains(ruleId). Postcondition: unchanged.
       Time complexity: O(1) average.
       @param ruleId  A rule id.
       @return  The description.
       @throws NoSuchElementException  if the rule is unknown. */
   public String getDescription(String ruleId)
   {
      return entryOf(ruleId).description;
   } // end getDescription

   /** Sees whether a rule comes from rules.csv (and so may have a replacement).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1) average.
       @param ruleId  A rule id.
       @return  True for a CSV rule; false for a built-in or unknown rule. */
   public boolean isCsvRule(String ruleId)
   {
      return (ruleId != null) && csvRules.contains(ruleId);
   } // end isCsvRule

   /** Gets a CSV rule (its trigger, replacement, and required import).
       Precondition: isCsvRule(ruleId). Postcondition: unchanged.
       Time complexity: O(1) average.
       @param ruleId  A rule id.
       @return  The rule.
       @throws NoSuchElementException  if the rule is not a CSV rule. */
   public Rule getCsvRule(String ruleId)
   {
      if (!isCsvRule(ruleId))
         throw new NoSuchElementException("Not a rules.csv rule: " + ruleId);
      return csvRules.getValue(ruleId);
   } // end getCsvRule

   private Entry entryOf(String ruleId)
   {
      if (!contains(ruleId))
         throw new NoSuchElementException("Unknown rule: " + ruleId);
      return entries.getValue(ruleId);
   } // end entryOf

   private void addBuiltIns()
   {
      entries.add("CYCLE", new Entry("circular dependency",
         "These classes depend on each other in a loop, so none of them can be changed, tested,"
         + " or migrated on its own, and there is no safe order to migrate them in. Removing one"
         + " dependency turns the loop into a chain that can be migrated step by step."));
      entries.add("HIGH_IMPACT", new Entry("heavily used class",
         "At least " + AnalysisConfig.HIGH_IMPACT_IN_DEGREE + " other classes depend on this"
         + " class, so every change to it ripples out to all of them. A mistake here breaks more"
         + " code than a mistake anywhere else."));
      entries.add("DEAD_CLASS", new Entry("unused class",
         "No other class uses this class and it has no main method, so it is probably dead code."
         + " Dead code still has to be read, compiled, and migrated; if it is truly unused,"
         + " deleting it is the cheapest fix."));
      entries.add("LONG_METHOD", new Entry("long method",
         "This method is longer than " + AnalysisConfig.LONG_METHOD_LINES + " lines. A long"
         + " method usually does several jobs at once, which makes it hard to read, test, and"
         + " change safely. Splitting it into smaller, well-named methods helps."));
      entries.add("DEEP_NESTING", new Entry("deeply nested code",
         "Blocks here nest more than " + AnalysisConfig.MAX_NESTING_DEPTH + " levels deep. Each"
         + " level is one more condition the reader must keep in mind. Early returns or helper"
         + " methods make the code flatter and easier to follow."));
      entries.add("DUPLICATE_CODE", new Entry("duplicated code",
         "Another method has the same body (at least " + AnalysisConfig.MIN_DUPLICATE_TOKENS
         + " tokens). A bug fixed in one copy is easily forgotten in the other. Moving the shared"
         + " code into one method keeps the copies from drifting apart."));
      entries.add("RAW_TYPE", new Entry("raw generic type",
         "A generic class such as List or Map is used without a type argument, so the compiler"
         + " cannot check what goes into it and every read needs a cast that can fail at run"
         + " time. Adding the type, for example List<String>, lets the compiler check it."));
      entries.add("INDEX_FOR", new Entry("index-based loop",
         "The loop counts an index only to read each element in order. An enhanced for loop"
         + " (for (T item : list)) says the same thing more clearly, has no off-by-one risk, and"
         + " works with every kind of collection."));
      entries.add("FINALLY_CLOSE", new Entry("manual resource closing",
         "A resource is closed by hand in a finally block. That is easy to get wrong: a close can"
         + " be missed, or an exception from close() can hide the real error. Java 7's"
         + " try-with-resources closes the resource automatically."));
   } // end addBuiltIns

   private static String shortNameOfCsvRule(String ruleId)
   {
      switch (ruleId)
      {
         case "STRINGBUFFER": return "synchronized string builder";
         case "VECTOR":       return "legacy collection";
         case "HASHTABLE":    return "legacy map";
         case "STACK":        return "legacy stack";
         case "ENUMERATION":  return "legacy iteration";
         case "DATE":         return "legacy date class";
         case "CALENDAR":     return "legacy date math";
         default:             return DEFAULT_SHORT_NAME; // A rule added to rules.csv later
      } // end switch
   } // end shortNameOfCsvRule

   // A rule's short name and description.
   private static final class Entry
   {
      private final String shortName;
      private final String description;

      private Entry(String name, String text)
      {
         shortName = name;
         description = text;
      } // end constructor
   } // end Entry
} // end RuleCatalog
