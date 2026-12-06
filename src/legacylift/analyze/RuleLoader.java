package legacylift.analyze;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;

/** Loads rules from a CSV file and indexes them by trigger.
    CSV format: a header line, then one rule per line with 10 fields:
    id,trigger,triggerImport,prevToken,nextToken,replacement,requiredImport,
    severity,fixMode,description. Fields may be double-quoted to contain
    commas; "" inside quotes is one quote. Blank lines are ignored.
    Every problem is reported with the file name and line number.
    Original (LegacyLift). */
public final class RuleLoader
{
   private static final String HEADER = "id,trigger,triggerImport,prevToken,nextToken,"
                                         + "replacement,requiredImport,severity,fixMode,"
                                         + "description";
   private static final int FIELD_COUNT = 10;

   private RuleLoader()
   {
   } // end private constructor (no objects; static methods only)

   /** Reads all rules from a CSV file, in file order.
       Precondition: csvFile is not null and is a readable rules file.
       Postcondition: the file is unchanged.
       Time complexity: O(total characters in the file).
       @param csvFile  The rules file.
       @return  A new list of the rules; empty if the file has only a header.
       @throws IllegalArgumentException  if csvFile is null, or the file is
               malformed (wrong header, wrong field count, unknown severity
               or fix mode, invalid trigger, duplicate id, unclosed quote).
       @throws IOException  if the file cannot be read. */
   public static ListInterface<Rule> load(File csvFile) throws IOException
   {
      if (csvFile == null)
         throw new IllegalArgumentException("Rules file must not be null.");

      ListInterface<Rule> rules = new AList<>();
      DictionaryInterface<String, Boolean> ids = new HashedDictionary<>();
      String name = csvFile.getName();
      try (BufferedReader reader = new BufferedReader(
                                      new FileReader(csvFile, StandardCharsets.UTF_8)))
      {
         String line = reader.readLine();
         int lineNumber = 1;
         if ((line == null) || !line.trim().equals(HEADER))
            throw new IllegalArgumentException(name + " line 1: expected header \""
                                               + HEADER + "\"");
         line = reader.readLine();
         while (line != null)
         {
            lineNumber++;
            if (!line.trim().isEmpty())
            {
               Rule rule = parseRule(line, name, lineNumber);
               if (ids.contains(rule.getId()))
                  throw new IllegalArgumentException(name + " line " + lineNumber
                                                     + ": duplicate rule id " + rule.getId());
               ids.add(rule.getId(), Boolean.TRUE);
               rules.add(rule);
            } // end if
            line = reader.readLine();
         } // end while
      } // end try
      return rules;
   } // end load

   /** Indexes rules by trigger, so a token needs one dictionary lookup
       instead of a check against every rule.
       Precondition: rules is not null.
       Postcondition: rules is unchanged.
       Time complexity: O(R) average for R rules.
       @param rules  The rules to index.
       @return  A new dictionary from trigger to the list of rules with that
                trigger, in their original order.
       @throws IllegalArgumentException  if rules is null. */
   public static DictionaryInterface<String, ListInterface<Rule>> indexByTrigger(
                                                               ListInterface<Rule> rules)
   {
      if (rules == null)
         throw new IllegalArgumentException("Rules must not be null.");
      DictionaryInterface<String, ListInterface<Rule>> index = new HashedDictionary<>();
      for (int position = 1; position <= rules.getLength(); position++)
      {
         Rule rule = rules.getEntry(position);
         ListInterface<Rule> sameTrigger = index.getValue(rule.getTrigger());
         if (sameTrigger == null)
         {
            sameTrigger = new AList<>();
            index.add(rule.getTrigger(), sameTrigger);
         } // end if
         sameTrigger.add(rule);
      } // end for
      return index;
   } // end indexByTrigger

   // Builds one rule from a CSV line, checking every field.
   private static Rule parseRule(String line, String name, int lineNumber)
   {
      String where = name + " line " + lineNumber + ": ";
      ListInterface<String> fields = splitCsvLine(line, where);
      if (fields.getLength() != FIELD_COUNT)
         throw new IllegalArgumentException(where + "expected " + FIELD_COUNT
                                            + " fields, found " + fields.getLength());

      String id = fields.getEntry(1);
      String trigger = fields.getEntry(2);
      if (id.isEmpty())
         throw new IllegalArgumentException(where + "id must not be empty");
      if (!isIdentifier(trigger))
         throw new IllegalArgumentException(where + "trigger must be one identifier (found \""
                                            + trigger + "\")");
      Severity severity = parseSeverity(fields.getEntry(8), where);
      FixMode fixMode = parseFixMode(fields.getEntry(9), where);
      return new Rule(id, trigger, fields.getEntry(3), fields.getEntry(4), fields.getEntry(5),
                      fields.getEntry(6), fields.getEntry(7), severity, fixMode,
                      fields.getEntry(10));
   } // end parseRule

   // Splits a CSV line into trimmed fields, honoring double quotes.
   private static ListInterface<String> splitCsvLine(String line, String where)
   {
      ListInterface<String> fields = new AList<>();
      StringBuilder field = new StringBuilder();
      boolean inQuotes = false;
      int index = 0;
      while (index < line.length())
      {
         char character = line.charAt(index);
         if (inQuotes)
         {
            if ((character == '"') && (index + 1 < line.length())
                && (line.charAt(index + 1) == '"'))
            {
               field.append('"'); // "" inside quotes is one quote
               index++;
            }
            else if (character == '"')
            {
               inQuotes = false;
            }
            else
            {
               field.append(character);
            } // end if
         }
         else if ((character == '"') && field.toString().trim().isEmpty())
         {
            inQuotes = true;
            field.setLength(0);
         }
         else if (character == ',')
         {
            fields.add(field.toString().trim());
            field.setLength(0);
         }
         else
         {
            field.append(character);
         } // end if
         index++;
      } // end while
      if (inQuotes)
         throw new IllegalArgumentException(where + "unclosed quote");
      fields.add(field.toString().trim());
      return fields;
   } // end splitCsvLine

   private static Severity parseSeverity(String text, String where)
   {
      if (text.equals("LOW"))
         return Severity.LOW;
      if (text.equals("MEDIUM"))
         return Severity.MEDIUM;
      if (text.equals("HIGH"))
         return Severity.HIGH;
      throw new IllegalArgumentException(where + "severity must be LOW, MEDIUM, or HIGH (found \""
                                         + text + "\")");
   } // end parseSeverity

   private static FixMode parseFixMode(String text, String where)
   {
      if (text.equals("SAFE"))
         return FixMode.SAFE;
      if (text.equals("CHECK"))
         return FixMode.CHECK;
      if (text.equals("MANUAL"))
         return FixMode.MANUAL;
      throw new IllegalArgumentException(where + "fixMode must be SAFE, CHECK, or MANUAL (found \""
                                         + text + "\")");
   } // end parseFixMode

   private static boolean isIdentifier(String text)
   {
      if (text.isEmpty() || !Character.isJavaIdentifierStart(text.charAt(0)))
         return false;
      for (int index = 1; index < text.length(); index++)
      {
         if (!Character.isJavaIdentifierPart(text.charAt(index)))
            return false;
      } // end for
      return true;
   } // end isIdentifier
} // end RuleLoader
