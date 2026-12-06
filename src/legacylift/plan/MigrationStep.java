package legacylift.plan;

import legacylift.adt.ListInterface;
import legacylift.analyze.Issue;

/** One step of the safe migration order: a class and the issues to fix
    in it. Steps are numbered from 1 (step 0 is breaking cycles).
    Original (LegacyLift). */
public final class MigrationStep
{
   private final int number;
   private final String classKey;
   private final int inDegree;
   private final ListInterface<Issue> issues;

   // Created only by MigrationPlanner.
   MigrationStep(int number, String classKey, int inDegree, ListInterface<Issue> issues)
   {
      this.number = number;
      this.classKey = classKey;
      this.inDegree = inDegree;
      this.issues = issues;
   } // end constructor

   /** Gets the step number (1 = first class to migrate).
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The step number. */
   public int getNumber()
   {
      return number;
   } // end getNumber

   /** Gets the class to migrate in this step.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The class key ("package.ClassName"). */
   public String getClassKey()
   {
      return classKey;
   } // end getClassKey

   /** Gets how many classes depend on this step's class.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The in-degree. */
   public int getInDegree()
   {
      return inDegree;
   } // end getInDegree

   /** Gets the issues in this class, in file order (CYCLE issues are in
       step 0 instead). The list belongs to the step; do not change it.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The issues; empty if the class has none. */
   public ListInterface<Issue> getIssues()
   {
      return issues;
   } // end getIssues
} // end MigrationStep
