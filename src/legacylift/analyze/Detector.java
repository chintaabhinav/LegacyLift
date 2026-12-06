package legacylift.analyze;

/** A built-in structural detector. RuleEngine creates one per file and
    calls process once for every token, in order; the detector adds any
    Issues it finds to the list it was given.
    Package-private.
    Original (LegacyLift). */
interface Detector
{
   /** Examines the current token of the stream.
       Precondition: window is not null and window.current is not null.
       Postcondition: any detected issues have been added.
       Time complexity: O(1) per token for each detector (amortized).
       @param window  The current token with its neighbors. */
   void process(TokenWindow window);
} // end Detector
