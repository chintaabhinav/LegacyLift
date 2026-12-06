package legacylift.analyze;

import legacylift.adt.DictionaryInterface;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;
import legacylift.scan.FileSummary;

/** Decides which class a simple name in one file refers to, following
    Java's name-resolution order:
    1. a fully qualified name means exactly that class;
    2. a single-type import (import java.util.Vector;) wins;
    3. a class with that name declared in the file's own package wins over
       a wildcard import and over java.lang;
    4. a wildcard import (import java.util.*;) supplies the class;
    5. java.lang classes are visible without an import.
    Package-private helper for RuleEngine and its detectors.
    Original (LegacyLift). */
final class FileContext
{
   private final String packageName;
   private final DictionaryInterface<String, String> singleImports;    // simple name -> full
   private final DictionaryInterface<String, Boolean> wildcardPackages; // "java.util" -> true
   private final ListInterface<String> wildcardList;                    // Same, in file order
   private final DictionaryInterface<String, Boolean> declaredClasses;  // "pkg.Name" -> true

   /** Builds the context for one file.
       Precondition: summary and declaredClasses are not null.
       Postcondition: neither argument is changed.
       Time complexity: O(number of imports).
       @param summary          The file's summary (package and imports).
       @param declaredClasses  Every class declared in the project, keyed by
                               "package.ClassName" (just "ClassName" in the
                               default package). */
   FileContext(FileSummary summary, DictionaryInterface<String, Boolean> declaredClasses)
   {
      packageName = summary.getPackageName();
      this.declaredClasses = declaredClasses;
      singleImports = new HashedDictionary<>();
      wildcardPackages = new HashedDictionary<>();
      wildcardList = new AList<>();

      ListInterface<String> imports = summary.getImports();
      for (int position = 1; position <= imports.getLength(); position++)
      {
         String importName = imports.getEntry(position);
         if (importName.startsWith("static "))
            continue; // Static imports bring in members, not classes
         if (importName.endsWith(".*"))
         {
            String packageName = importName.substring(0, importName.length() - 2);
            if (!wildcardPackages.contains(packageName))
            {
               wildcardPackages.add(packageName, Boolean.TRUE);
               wildcardList.add(packageName);
            } // end if
         }
         else
         {
            singleImports.add(simpleName(importName), importName);
         } // end if
      } // end for
   } // end constructor

   /** Finds which project class a simple name refers to, using the same
       order as refersTo: single-type import, then the file's own package,
       then wildcard imports. Not finding one is a normal outcome (most
       names are JDK classes, variables, or methods).
       Precondition: simpleName is not null.
       Postcondition: unchanged.
       Time complexity: O(W) average for W wildcard imports.
       @param simpleName  The name as written, such as "DBUtil".
       @return  The declared class key ("package.ClassName"), or null if the
                name does not refer to a project class. */
   String resolveProjectClass(String simpleName)
   {
      String imported = singleImports.getValue(simpleName);
      if (imported != null)
         return declaredClasses.contains(imported) ? imported : null;

      String samePackage = qualify(packageName, simpleName);
      if (declaredClasses.contains(samePackage))
         return samePackage;

      for (int position = 1; position <= wildcardList.getLength(); position++)
      {
         String candidate = qualify(wildcardList.getEntry(position), simpleName);
         if (declaredClasses.contains(candidate))
            return candidate;
      } // end for
      return null;
   } // end resolveProjectClass

   /** Sees whether a use of a simple name refers to a given class.
       Precondition: simpleName and targetClass are not null.
       Postcondition: unchanged.
       Time complexity: O(1) average.
       @param simpleName     The name as written, such as "Date".
       @param qualifiedName  The full dotted name if the use was qualified
                             (such as "java.util.Date"), or null if it was
                             written alone.
       @param targetClass    The fully qualified class to test for, or ""
                             for java.lang.simpleName.
       @return  True if the use refers to targetClass. */
   boolean refersTo(String simpleName, String qualifiedName, String targetClass)
   {
      String target = targetClass.isEmpty() ? "java.lang." + simpleName : targetClass;
      if (qualifiedName != null)
         return qualifiedName.equals(target);                  // Rule 1

      String imported = singleImports.getValue(simpleName);
      if (imported != null)
         return imported.equals(target);                       // Rule 2

      boolean ownClass = declaredClasses.contains(qualify(packageName, simpleName));
      if (packageOf(target).equals("java.lang"))
         return !ownClass;                                     // Rules 3 and 5

      if (wildcardPackages.contains(packageOf(target)))
         return !ownClass;                                     // Rules 3 and 4
      return false; // No import makes this name refer to the target
   } // end refersTo

   /** Builds a "package.Name" key (just "Name" in the default package).
       Precondition: arguments are not null. Postcondition: unchanged.
       Time complexity: O(length of the names).
       @param packageName  The package, or "".
       @param className    The simple class name.
       @return  The key. */
   static String qualify(String packageName, String className)
   {
      return packageName.isEmpty() ? className : packageName + "." + className;
   } // end qualify

   private static String simpleName(String qualified)
   {
      return qualified.substring(qualified.lastIndexOf('.') + 1);
   } // end simpleName

   private static String packageOf(String qualified)
   {
      int lastDot = qualified.lastIndexOf('.');
      return (lastDot < 0) ? "" : qualified.substring(0, lastDot);
   } // end packageOf
} // end FileContext
