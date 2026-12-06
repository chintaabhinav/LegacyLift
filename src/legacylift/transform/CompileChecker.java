package legacylift.transform;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.NoSuchElementException;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticListener;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import legacylift.adt.ListInterface;
import legacylift.scan.FileWalker;

/** Compiles a whole project in memory with the JDK's compiler
    (javax.tools), to check that a CHECK fix did not break the build.
    Class files are kept in memory and thrown away, so nothing is written to
    disk. Only the first error is kept, for the "needs manual review" reason.
    If no compiler is available (running on a JRE, not a JDK), isAvailable()
    is false.
    Original (LegacyLift). */
public final class CompileChecker
{
   private static final String[] OPTIONS = {"-proc:none", "-nowarn"};
   private final JavaCompiler compiler;

   /** Creates a checker.
       Precondition: None.
       Postcondition: ready. Time complexity: O(1).
       @param compiler  The compiler, such as ToolProvider.getSystemJavaCompiler(),
                        or null if none is available. */
   public CompileChecker(JavaCompiler compiler)
   {
      this.compiler = compiler;
   } // end constructor

   /** Sees whether a compiler is available.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  True if compile() can run. */
   public boolean isAvailable()
   {
      return compiler != null;
   } // end isAvailable

   /** Compiles every .java file under a folder, in memory.
       Precondition: isAvailable() is true; root is an existing folder.
       Postcondition: no file is written.
       Time complexity: that of the Java compiler on the whole project.
       @param root  The project folder.
       @return  Whether it compiled, the error count, and the first error.
       @throws IllegalStateException  if no compiler is available.
       @throws IOException  if the files cannot be read. */
   public CompileResult compile(File root) throws IOException
   {
      if (compiler == null)
         throw new IllegalStateException("No Java compiler available.");
      ListInterface<File> files = FileWalker.findJavaFiles(root);
      File[] fileArray = new File[files.getLength()];
      for (int index = 0; index < fileArray.length; index++)
         fileArray[index] = files.getEntry(index + 1);

      FirstErrorListener listener = new FirstErrorListener();
      try (StandardJavaFileManager standard = compiler.getStandardFileManager(listener, null,
                                                                              StandardCharsets.UTF_8);
           MemoryFileManager memory = new MemoryFileManager(standard))
      {
         Iterable<? extends JavaFileObject> units = standard.getJavaFileObjects(fileArray);
         boolean success = compiler.getTask(null, memory, listener, new ArrayIterable(OPTIONS),
                                            null, units).call();
         return new CompileResult(success && (listener.errors == 0), listener.errors,
                                  listener.firstError);
      } // end try
   } // end compile

   // Keeps the first compiler error and counts all of them.
   private static final class FirstErrorListener implements DiagnosticListener<JavaFileObject>
   {
      private int errors;
      private String firstError = "";

      public void report(Diagnostic<? extends JavaFileObject> diagnostic)
      {
         if (diagnostic.getKind() != Diagnostic.Kind.ERROR)
            return;
         errors++;
         if (errors == 1)
         {
            String where = (diagnostic.getSource() == null) ? ""
                           : new File(diagnostic.getSource().getName()).getName() + ":"
                             + diagnostic.getLineNumber() + ": ";
            String message = diagnostic.getMessage(null);
            int newline = message.indexOf('\n');
            firstError = where + ((newline < 0) ? message : message.substring(0, newline));
         } // end if
      } // end report
   } // end FirstErrorListener

   // Sends compiled classes to memory instead of disk.
   private static final class MemoryFileManager
      extends ForwardingJavaFileManager<StandardJavaFileManager>
   {
      private MemoryFileManager(StandardJavaFileManager standard)
      {
         super(standard);
      } // end constructor

      @Override
      public JavaFileObject getJavaFileForOutput(JavaFileManager.Location location,
                                                 String className, JavaFileObject.Kind kind,
                                                 FileObject sibling)
      {
         return new SimpleJavaFileObject(URI.create("mem:///" + className.replace('.', '/')
                                                    + kind.extension), kind)
         {
            @Override
            public OutputStream openOutputStream()
            {
               return new ByteArrayOutputStream(); // Discarded after compiling
            } // end openOutputStream
         };
      } // end getJavaFileForOutput
   } // end MemoryFileManager

   // The compiler API wants an Iterable of options; this wraps an array.
   private static final class ArrayIterable implements Iterable<String>
   {
      private final String[] items;

      private ArrayIterable(String[] array)
      {
         items = array;
      } // end constructor

      public Iterator<String> iterator()
      {
         return new Iterator<String>()
         {
            private int next = 0;

            public boolean hasNext()
            {
               return next < items.length;
            } // end hasNext

            public String next()
            {
               if (next >= items.length)
                  throw new NoSuchElementException();
               return items[next++];
            } // end next
         };
      } // end iterator
   } // end ArrayIterable
} // end CompileChecker
