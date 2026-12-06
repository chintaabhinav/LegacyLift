package legacylift.analyze;

/** How serious a detected issue is. The weight is used for task
    ranking (risk = severity weight x in-degree).
    Original (LegacyLift). */
public enum Severity
{
   LOW(1),
   MEDIUM(2),
   HIGH(3);

   private final int weight;

   private Severity(int weight)
   {
      this.weight = weight;
   } // end constructor

   /** Gets the numeric weight of this severity: LOW 1, MEDIUM 2, HIGH 3.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The weight. */
   public int getWeight()
   {
      return weight;
   } // end getWeight
} // end Severity
