package legacylift.transform;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;

/** A copy of a project in the system temp directory. Every fix is applied to
    the copy, so the original project is never modified. The copy can be
    exported to a folder the user chooses.
    Original (LegacyLift). */
public final class WorkingCopy
{
   private final File originalRoot;
   private final File workingRoot;

   private WorkingCopy(File original, File working)
   {
      originalRoot = original;
      workingRoot = working;
   } // end constructor

   /** Copies a project into a new folder in the system temp directory.
       Precondition: originalRoot is an existing folder.
       Postcondition: the copy holds every file of the project; the original
       is unchanged.
       Time complexity: O(total size of the project).
       @param originalRoot  The project folder.
       @return  The working copy.
       @throws IllegalArgumentException  if originalRoot is null or not a folder.
       @throws IOException  if copying fails. */
   public static WorkingCopy create(File originalRoot) throws IOException
   {
      if ((originalRoot == null) || !originalRoot.isDirectory())
         throw new IllegalArgumentException("Not a project folder: " + originalRoot);
      Path temp = Files.createTempDirectory("legacylift-");
      Path working = temp.resolve(originalRoot.getAbsoluteFile().getName());
      copyTree(originalRoot.toPath(), working);
      return new WorkingCopy(originalRoot.getAbsoluteFile(), working.toFile());
   } // end create

   /** Gets the original project folder.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The original folder. */
   public File getOriginalRoot()
   {
      return originalRoot;
   } // end getOriginalRoot

   /** Gets the working copy's folder.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The working folder. */
   public File getWorkingRoot()
   {
      return workingRoot;
   } // end getWorkingRoot

   /** Maps a file of the original project to the same file in the copy.
       Precondition: originalPath is inside the original project.
       Postcondition: unchanged. Time complexity: O(length of the path).
       @param originalPath  A path (relative or absolute) in the original project.
       @return  The corresponding file in the working copy.
       @throws IllegalArgumentException  if the path is outside the project. */
   public File toWorking(String originalPath)
   {
      Path root = originalRoot.toPath().toAbsolutePath().normalize();
      Path file = new File(originalPath).toPath().toAbsolutePath().normalize();
      if (!file.startsWith(root))
         throw new IllegalArgumentException("Not in the project: " + originalPath);
      return workingRoot.toPath().resolve(root.relativize(file)).toFile();
   } // end toWorking

   /** Copies the working folder to a new destination folder.
       Precondition: destination does not exist yet.
       Postcondition: destination holds a copy of the working folder.
       Time complexity: O(total size of the project).
       @param destination  The folder to create.
       @throws IllegalArgumentException  if destination is null.
       @throws IOException  if destination exists or copying fails. */
   public void exportTo(File destination) throws IOException
   {
      if (destination == null)
         throw new IllegalArgumentException("Destination must not be null.");
      if (destination.exists())
         throw new IOException("Already exists: " + destination);
      copyTree(workingRoot.toPath(), destination.toPath());
   } // end exportTo

   // Copies every folder and file under from into to (recursively, by the
   // file system's own tree walk).
   private static void copyTree(Path from, Path to) throws IOException
   {
      Files.walkFileTree(from, new SimpleFileVisitor<Path>()
      {
         @Override
         public FileVisitResult preVisitDirectory(Path folder, BasicFileAttributes attributes)
            throws IOException
         {
            Files.createDirectories(to.resolve(from.relativize(folder)));
            return FileVisitResult.CONTINUE;
         } // end preVisitDirectory

         @Override
         public FileVisitResult visitFile(Path file, BasicFileAttributes attributes)
            throws IOException
         {
            Files.copy(file, to.resolve(from.relativize(file)), StandardCopyOption.COPY_ATTRIBUTES);
            return FileVisitResult.CONTINUE;
         } // end visitFile
      });
   } // end copyTree
} // end WorkingCopy
