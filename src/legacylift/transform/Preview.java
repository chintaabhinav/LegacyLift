package legacylift.transform;

import java.io.File;
import legacylift.adt.ListInterface;

/** What a task would change in one file: the text before and after, and the
    changed line numbers on each side (they can differ by one when an import
    line is added). Immutable; the lists belong to the preview.
    Original (LegacyLift). */
public final class Preview
{
   private final File file;
   private final String before;
   private final String after;
   private final ListInterface<Integer> beforeLines;
   private final ListInterface<Integer> afterLines;

   // Created by Rewriter.
   Preview(File file, String before, String after, ListInterface<Integer> beforeLines,
           ListInterface<Integer> afterLines)
   {
      this.file = file;
      this.before = before;
      this.after = after;
      this.beforeLines = beforeLines;
      this.afterLines = afterLines;
   } // end constructor

   /** Gets the working-copy file.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The file. */
   public File getFile()
   {
      return file;
   } // end getFile

   /** Gets the text before the change.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The text. */
   public String getBefore()
   {
      return before;
   } // end getBefore

   /** Gets the text after the change.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The text. */
   public String getAfter()
   {
      return after;
   } // end getAfter

   /** Gets the changed lines in the before text (1-based, ascending).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The line numbers. */
   public ListInterface<Integer> getBeforeLines()
   {
      return beforeLines;
   } // end getBeforeLines

   /** Gets the changed lines in the after text (1-based, ascending).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The line numbers. */
   public ListInterface<Integer> getAfterLines()
   {
      return afterLines;
   } // end getAfterLines

   /** Sees whether the task would change anything.
       Precondition: None. Postcondition: unchanged. Time complexity: O(n).
       @return  True if before and after differ. */
   public boolean hasChanges()
   {
      return !before.equals(after);
   } // end hasChanges
} // end Preview
