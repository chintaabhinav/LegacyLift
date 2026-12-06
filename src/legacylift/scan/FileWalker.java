package legacylift.scan;

import java.io.File;
import java.nio.file.Files;
import java.util.Comparator;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.ds.MergeSort;

/** Finds every .java file under a project folder, however deeply the
    folders nest, using recursion: a folder's files are the .java files
    directly in it plus the files of each of its subfolders.
    Skips hidden folders (names starting with '.') and build output
    folders (build, out, bin, target). Does not follow symbolic links,
    so a link that points back up the tree cannot cause endless recursion.
    Children are visited in name order (sorted with our MergeSort), so
    results are the same on every computer.
    Original (LegacyLift). */
public final class FileWalker
{
   private static final String[] SKIPPED_FOLDERS = {"build", "out", "bin", "target"};
   private static final Comparator<File> BY_NAME =
      (first, second) -> first.getName().compareTo(second.getName());

   private FileWalker()
   {
   } // end private constructor (no objects; static methods only)

   /** Collects all .java files under a folder.
       Precondition: root is not null and is an existing folder.
       Postcondition: the folder tree is unchanged.
       Time complexity: O(F log F) for F files and folders (each folder's
       children are sorted).
       @param root  The project folder to search. It is searched even if
                    its own name would normally be skipped.
       @return  A new list of the .java files found, in folder-then-name
                order; empty if there are none.
       @throws IllegalArgumentException  if root is null or not a folder. */
   public static ListInterface<File> findJavaFiles(File root)
   {
      if (root == null)
         throw new IllegalArgumentException("Root folder must not be null.");
      if (!root.isDirectory())
         throw new IllegalArgumentException("Not a folder: " + root);

      ListInterface<File> javaFiles = new AList<>();
      collect(root, javaFiles);
      return javaFiles;
   } // end findJavaFiles

   // Recursive case: adds the .java files in folder, then searches each
   // subfolder that is not skipped. Base case: a folder with no subfolders.
   private static void collect(File folder, ListInterface<File> javaFiles)
   {
      File[] children = folder.listFiles();
      if (children == null)
         return; // Unreadable folder: nothing to add

      MergeSort.sort(children, children.length, BY_NAME);
      for (int index = 0; index < children.length; index++)
      {
         File child = children[index];
         if (Files.isSymbolicLink(child.toPath()))
            continue; // Never follow links
         if (child.isDirectory())
         {
            if (!isSkipped(child))
               collect(child, javaFiles);
         }
         else if (child.getName().endsWith(".java"))
         {
            javaFiles.add(child);
         } // end if
      } // end for
   } // end collect

   // Returns true for hidden folders and build output folders.
   private static boolean isSkipped(File folder)
   {
      String name = folder.getName();
      if (name.startsWith(".") || folder.isHidden())
         return true;
      for (int index = 0; index < SKIPPED_FOLDERS.length; index++)
      {
         if (name.equals(SKIPPED_FOLDERS[index]))
            return true;
      } // end for
      return false;
   } // end isSkipped
} // end FileWalker
