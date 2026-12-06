package legacylift.gui;

import java.io.File;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.ListInterface;
import legacylift.analyze.Issue;
import legacylift.analyze.Severity;
import legacylift.ds.HashedDictionary;

/** Issue count and highest severity for each file, for the badges on the
    Project tab's file tree, such as "DBUtil.java (10)" with a red dot.
    Built in one pass over the issues with two HashedDictionaries keyed by
    normalized absolute path, so "samples/x/A.java" and "/full/path/x/A.java"
    are the same file. No Swing, so it can be tested.
    Original (LegacyLift). */
public class FileIssueIndex
{
   private final DictionaryInterface<String, Integer> countOf;
   private final DictionaryInterface<String, Severity> highestOf;

   /** Indexes issues by file.
       Precondition: issues is not null.
       Postcondition: every file with issues has a count and highest severity.
       Time complexity: O(n) average for n issues.
       @param issues  The issues.
       @throws IllegalArgumentException  if issues is null. */
   public FileIssueIndex(ListInterface<Issue> issues)
   {
      if (issues == null)
         throw new IllegalArgumentException("Issues must not be null.");
      countOf = new HashedDictionary<>();
      highestOf = new HashedDictionary<>();
      for (int position = 1; position <= issues.getLength(); position++)
      {
         Issue issue = issues.getEntry(position);
         String key = key(issue.getFile());
         Integer count = countOf.getValue(key);
         countOf.add(key, (count == null) ? 1 : count + 1);
         Severity highest = highestOf.getValue(key);
         if ((highest == null) || (issue.getSeverity().getWeight() > highest.getWeight()))
            highestOf.add(key, issue.getSeverity());
      } // end for
   } // end constructor

   /** Gets how many issues a file has.
       Precondition: file is not null. Postcondition: unchanged.
       Time complexity: O(1) average.
       @param file  A file.
       @return  The issue count; 0 if none. */
   public int getCount(File file)
   {
      Integer count = countOf.getValue(key(file.getPath()));
      return (count == null) ? 0 : count;
   } // end getCount

   /** Gets the highest severity among a file's issues.
       Precondition: getCount(file) &gt; 0.
       Postcondition: unchanged. Time complexity: O(1) average.
       @param file  A file with issues.
       @return  HIGH, MEDIUM, or LOW.
       @throws java.util.NoSuchElementException  if the file has no issues. */
   public Severity getHighestSeverity(File file)
   {
      Severity highest = highestOf.getValue(key(file.getPath()));
      if (highest == null)
         throw new java.util.NoSuchElementException("No issues in " + file);
      return highest;
   } // end getHighestSeverity

   /** Gets the tree label for a file: "Name.java (n)", or just the name if
       the file has no issues.
       Precondition: file is not null. Postcondition: unchanged.
       Time complexity: O(1) average.
       @param file  A file.
       @return  The label. */
   public String labelFor(File file)
   {
      int count = getCount(file);
      return (count == 0) ? file.getName() : file.getName() + " (" + count + ")";
   } // end labelFor

   /** Normalizes a path so different spellings of the same file match.
       Precondition: path is not null. Postcondition: unchanged.
       Time complexity: O(length of path).
       @param path  A file path, relative or absolute.
       @return  The normalized absolute path. */
   public static String key(String path)
   {
      return new File(path).getAbsoluteFile().toPath().normalize().toString();
   } // end key
} // end FileIssueIndex
