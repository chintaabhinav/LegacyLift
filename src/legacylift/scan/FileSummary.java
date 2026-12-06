package legacylift.scan;

import legacylift.adt.ListInterface;
import legacylift.ds.AList;

/** What FileAnalyzer learned about one Java source file: its package,
    imports, declared classes, methods, the distinct identifiers it uses,
    and any brace errors. Lists returned by the getters belong to this
    summary; callers should read them, not change them.
    Original (LegacyLift). */
public class FileSummary
{
   private final String fileName;
   private String packageName;
   private final ListInterface<String> imports;
   private final ListInterface<ClassInfo> classes;
   private final ListInterface<MethodInfo> methods;
   private final ListInterface<String> identifiers;
   private final ListInterface<String> errors;

   // Created only by FileAnalyzer.
   FileSummary(String fileName)
   {
      this.fileName = fileName;
      packageName = "";
      imports = new AList<>();
      classes = new AList<>();
      methods = new AList<>();
      identifiers = new AList<>();
      errors = new AList<>();
   } // end constructor

   /** Gets the path of the file this summary describes.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The file path (or the name given for non-file sources). */
   public String getFileName()
   {
      return fileName;
   } // end getFileName

   /** Gets the package declared in the file.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The package name, or "" for the default package. */
   public String getPackageName()
   {
      return packageName;
   } // end getPackageName

   /** Gets the imports, such as "java.util.Vector" or
       "static java.lang.Math.max", in file order.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The list of imports. */
   public ListInterface<String> getImports()
   {
      return imports;
   } // end getImports

   /** Gets the named classes, interfaces, enums, and records declared in
       the file (including nested ones), in the order they start.
       Anonymous classes are not listed.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The list of declared classes. */
   public ListInterface<ClassInfo> getClasses()
   {
      return classes;
   } // end getClasses

   /** Gets the methods and constructors that have bodies, in the order
       they start. Abstract and interface methods without a body are not
       listed.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The list of methods. */
   public ListInterface<MethodInfo> getMethods()
   {
      return methods;
   } // end getMethods

   /** Gets each distinct identifier used in the file (outside comments
       and literals), in order of first use.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The list of distinct identifiers. */
   public ListInterface<String> getIdentifiers()
   {
      return identifiers;
   } // end getIdentifiers

   /** Gets brace errors, such as "Line 7: unmatched '}'".
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The list of errors; empty if braces are balanced. */
   public ListInterface<String> getErrors()
   {
      return errors;
   } // end getErrors

   // ----- Used by FileAnalyzer while building the summary -----

   void setPackageName(String name)
   {
      packageName = name;
   } // end setPackageName

   void addImport(String importName)
   {
      imports.add(importName);
   } // end addImport

   void addClass(ClassInfo info)
   {
      classes.add(info);
   } // end addClass

   void addMethod(MethodInfo info)
   {
      methods.add(info);
   } // end addMethod

   void addIdentifier(String identifier)
   {
      identifiers.add(identifier);
   } // end addIdentifier

   void addError(String message)
   {
      errors.add(message);
   } // end addError

   /** A declared class, interface, enum, or record and its line range. */
   public static class ClassInfo
   {
      private final String name;
      private final int startLine;
      private int endLine; // 0 until the closing brace is found

      ClassInfo(String name, int startLine)
      {
         this.name = name;
         this.startLine = startLine;
         endLine = 0;
      } // end constructor

      /** Gets the class name.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The simple class name. */
      public String getName()
      {
         return name;
      } // end getName

      /** Gets the line of the class, interface, enum, or record keyword.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The start line. */
      public int getStartLine()
      {
         return startLine;
      } // end getStartLine

      /** Gets the line of the closing brace.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The end line, or 0 if the class is never closed. */
      public int getEndLine()
      {
         return endLine;
      } // end getEndLine

      void setEndLine(int line)
      {
         endLine = line;
      } // end setEndLine
   } // end ClassInfo

   /** A method or constructor with a body: where it is, how deeply its
       blocks nest, and its body as normalized text. */
   public static class MethodInfo
   {
      private final String className;
      private final String methodName;
      private final int startLine;
      private int endLine;          // 0 until the closing brace is found
      private int maxNestingDepth;
      private String normalizedBody;
      private int bodyTokenCount;

      MethodInfo(String className, String methodName, int startLine)
      {
         this.className = className;
         this.methodName = methodName;
         this.startLine = startLine;
         endLine = 0;
         maxNestingDepth = 0;
         normalizedBody = "";
         bodyTokenCount = 0;
      } // end constructor

      /** Gets the number of tokens in the body (without the outer braces).
          Counted token by token, so a string literal containing spaces is
          still one token.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The body's token count. */
      public int getBodyTokenCount()
      {
         return bodyTokenCount;
      } // end getBodyTokenCount

      void incrementBodyTokenCount()
      {
         bodyTokenCount++;
      } // end incrementBodyTokenCount

      /** Gets the name of the nearest enclosing named class.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The class name. */
      public String getClassName()
      {
         return className;
      } // end getClassName

      /** Gets the method name (the class name, for a constructor).
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The method name. */
      public String getMethodName()
      {
         return methodName;
      } // end getMethodName

      /** Gets the line of the method name.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The start line. */
      public int getStartLine()
      {
         return startLine;
      } // end getStartLine

      /** Gets the line of the method's closing brace.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The end line, or 0 if the method is never closed. */
      public int getEndLine()
      {
         return endLine;
      } // end getEndLine

      /** Gets the number of lines from the method name to the closing
          brace, inclusive.
          Precondition: the method was closed (getEndLine() &gt; 0).
          Postcondition: unchanged. Time complexity: O(1).
          @return  endLine - startLine + 1, or 0 if never closed. */
      public int getLineCount()
      {
         return (endLine == 0) ? 0 : endLine - startLine + 1;
      } // end getLineCount

      /** Gets how many braced blocks deep the method's body goes. A body
          with no inner blocks has depth 0; one if-block gives depth 1.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The maximum nesting depth. */
      public int getMaxNestingDepth()
      {
         return maxNestingDepth;
      } // end getMaxNestingDepth

      /** Gets the body's tokens (without the outer braces) joined by single
          spaces. Layout, comments, and blank lines do not affect it, so
          copy-pasted methods have identical normalized bodies.
          Precondition: None. Postcondition: unchanged. Time complexity: O(1).
          @return  The normalized body text. */
      public String getNormalizedBody()
      {
         return normalizedBody;
      } // end getNormalizedBody

      void setEndLine(int line)
      {
         endLine = line;
      } // end setEndLine

      void setMaxNestingDepth(int depth)
      {
         maxNestingDepth = depth;
      } // end setMaxNestingDepth

      void setNormalizedBody(String body)
      {
         normalizedBody = body;
      } // end setNormalizedBody
   } // end MethodInfo
} // end FileSummary
