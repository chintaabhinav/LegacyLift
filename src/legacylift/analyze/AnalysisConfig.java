package legacylift.analyze;

/** Thresholds and settings for the analysis layer, kept in one place so
    they are easy to find and change.
    Original (LegacyLift). */
public final class AnalysisConfig
{
   /** LONG_METHOD: a method with more lines than this is flagged. */
   public static final int LONG_METHOD_LINES = 50;

   /** DEEP_NESTING: a method whose blocks nest deeper than this is flagged. */
   public static final int MAX_NESTING_DEPTH = 4;

   /** HIGH_IMPACT: a class with at least this many dependents is flagged. */
   public static final int HIGH_IMPACT_IN_DEGREE = 5;

   /** DUPLICATE_CODE: method bodies with fewer tokens than this are ignored,
       so getters and setters are not flagged. */
   public static final int MIN_DUPLICATE_TOKENS = 20;

   /** Rules file used by ProjectAnalyzer.analyze(File), relative to the
       folder LegacyLift runs from. */
   public static final String RULES_FILE = "rules/rules.csv";

   private AnalysisConfig()
   {
   } // end private constructor (constants only)
} // end AnalysisConfig
