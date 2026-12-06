package legacylift.transform;

/** The outcome of compiling the working copy: success, how many errors, and
    the first error ("File.java:29: cannot find symbol"). Immutable.
    Original (LegacyLift). */
public final class CompileResult
{
   private final boolean success;
   private final int errorCount;
   private final String firstError;

   /** Creates a result.
       Precondition: firstError is not null; errorCount &gt;= 0.
       Postcondition: the result holds the values. Time complexity: O(1).
       @param success     True if the project compiled.
       @param errorCount  Number of compiler errors.
       @param firstError  The first error, or "" if none. */
   public CompileResult(boolean success, int errorCount, String firstError)
   {
      this.success = success;
      this.errorCount = errorCount;
      this.firstError = (firstError == null) ? "" : firstError;
   } // end constructor

   /** Sees whether the project compiled.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  True if there were no errors. */
   public boolean isSuccess()
   {
      return success;
   } // end isSuccess

   /** Gets the number of compiler errors.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The error count. */
   public int getErrorCount()
   {
      return errorCount;
   } // end getErrorCount

   /** Gets the first compiler error.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The first error, or "" if none. */
   public String getFirstError()
   {
      return firstError;
   } // end getFirstError
} // end CompileResult
