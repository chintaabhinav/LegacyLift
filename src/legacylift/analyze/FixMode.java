package legacylift.analyze;

/** How an issue may be fixed.
    SAFE: apply the rewrite automatically.
    CHECK: apply the rewrite, then verify the file still compiles;
           revert if it does not.
    MANUAL: do not rewrite; flag for manual review or the AI assistant.
    Original (LegacyLift). */
public enum FixMode
{
   SAFE,
   CHECK,
   MANUAL
} // end FixMode
