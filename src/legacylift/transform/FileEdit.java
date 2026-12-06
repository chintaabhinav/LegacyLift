package legacylift.transform;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/** One applied change to one file of the working copy: the file's whole text
    before and after. Undo writes the old text back; redo writes the new text
    again. Immutable.
    Original (LegacyLift). */
public final class FileEdit
{
   private final File file;
   private final String oldText;
   private final String newText;
   private final String taskKey;

   /** Creates an edit.
       Precondition: no argument is null.
       Postcondition: the edit holds the given values.
       Time complexity: O(1).
       @param file     The working-copy file.
       @param oldText  Its text before the change.
       @param newText  Its text after the change.
       @param taskKey  The task that made the change ("class|rule").
       @throws IllegalArgumentException  if an argument is null. */
   public FileEdit(File file, String oldText, String newText, String taskKey)
   {
      if ((file == null) || (oldText == null) || (newText == null) || (taskKey == null))
         throw new IllegalArgumentException("Edit fields must not be null.");
      this.file = file;
      this.oldText = oldText;
      this.newText = newText;
      this.taskKey = taskKey;
   } // end constructor

   /** Writes the new text to the file.
       Precondition: None. Postcondition: the file holds the new text.
       Time complexity: O(length of the text).
       @throws IOException  if writing fails. */
   public void writeNew() throws IOException
   {
      Files.writeString(file.toPath(), newText, StandardCharsets.UTF_8);
   } // end writeNew

   /** Writes the old text back to the file.
       Precondition: None. Postcondition: the file holds the old text.
       Time complexity: O(length of the text).
       @throws IOException  if writing fails. */
   public void writeOld() throws IOException
   {
      Files.writeString(file.toPath(), oldText, StandardCharsets.UTF_8);
   } // end writeOld

   /** Gets the working-copy file.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The file. */
   public File getFile()
   {
      return file;
   } // end getFile

   /** Gets the text before the change.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The old text. */
   public String getOldText()
   {
      return oldText;
   } // end getOldText

   /** Gets the text after the change.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The new text. */
   public String getNewText()
   {
      return newText;
   } // end getNewText

   /** Gets the key of the task that made the change.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The task key ("class|rule"). */
   public String getTaskKey()
   {
      return taskKey;
   } // end getTaskKey
} // end FileEdit
