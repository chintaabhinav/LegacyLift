package legacylift.transform;

/** Where a fix task stands in the Transform tab.
    Original (LegacyLift). */
public enum TaskStatus
{
   /** Not applied yet. */
   PENDING("Pending"),
   /** Applied to the working copy (and, for CHECK, it still compiles). */
   APPLIED("Applied"),
   /** A CHECK fix broke the build, so it was undone: needs manual review. */
   REVERTED("Reverted"),
   /** Never applied automatically (a MANUAL rule, or CHECK without a compiler). */
   MANUAL("Manual review");

   private final String label;

   private TaskStatus(String text)
   {
      label = text;
   } // end constructor

   /** Gets the text shown in the task table.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The label. */
   public String getLabel()
   {
      return label;
   } // end getLabel
} // end TaskStatus
