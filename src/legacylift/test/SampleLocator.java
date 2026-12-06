package legacylift.test;

import java.io.File;

/** Finds the sample project (legacy-bank) that the demo drivers analyze.
    The demos look in this order and use the first folder that exists:
    1. the system property legacylift.sample
       (java -Dlegacylift.sample=/path/to/legacy-bank ...),
    2. ../samples/legacy-bank (in a samples folder beside the LegacyLift
       project folder),
    3. ../legacy-bank (beside the LegacyLift project folder),
    4. samples/legacy-bank (inside the LegacyLift project folder).
    Relative paths are resolved against the working directory. If none of them
    is a folder, find throws an exception whose message lists every place
    that was checked.
    Original (LegacyLift). */
public final class SampleLocator
{
   /** The system property that names the sample folder. */
   public static final String PROPERTY = "legacylift.sample";
   /** The folders tried after the property, in order. */
   public static final String[] FALLBACKS = {"../samples/legacy-bank", "../legacy-bank",
                                             "samples/legacy-bank"};

   private SampleLocator()
   {
   } // end default constructor

   /** Finds the sample project: the legacylift.sample property, then
       ../samples/legacy-bank, then ../legacy-bank, then samples/legacy-bank.
       Precondition: None. Postcondition: nothing is changed.
       Time complexity: O(1) (at most four folder checks).
       @return  The first of those that is an existing folder.
       @throws IllegalStateException  if none is a folder; the message lists
                                      where it looked. */
   public static File find()
   {
      return find(System.getProperty(PROPERTY), FALLBACKS);
   } // end find

   /** Finds the first existing folder: the override (if not null or empty),
       then each fallback in order.
       Precondition: fallbacks is not null.
       Postcondition: nothing is changed.
       Time complexity: O(f) for f fallbacks.
       @param override   A folder to try first, or null to skip it.
       @param fallbacks  The folders to try next, in order.
       @return  The first of them that is an existing folder.
       @throws IllegalArgumentException  if fallbacks is null.
       @throws IllegalStateException     if none is a folder; the message lists
                                         where it looked. */
   public static File find(String override, String[] fallbacks)
   {
      if (fallbacks == null)
         throw new IllegalArgumentException("Fallbacks must not be null.");
      StringBuilder lookedIn = new StringBuilder();
      if ((override != null) && !override.isEmpty())
      {
         File folder = new File(override);
         if (folder.isDirectory())
            return folder;
         lookedIn.append("\n  -D").append(PROPERTY).append("=").append(override)
                 .append("  (").append(folder.getAbsolutePath()).append(")");
      }
      else
         lookedIn.append("\n  -D").append(PROPERTY).append("  (not set)");
      for (int index = 0; index < fallbacks.length; index++)
      {
         File folder = new File(fallbacks[index]);
         if (folder.isDirectory())
            return folder;
         lookedIn.append("\n  ").append(fallbacks[index]).append("  (")
                 .append(folder.getAbsolutePath()).append(")");
      } // end for
      throw new IllegalStateException("Sample project legacy-bank not found. Looked in:"
                                      + lookedIn + "\nSet -D" + PROPERTY
                                      + "=<folder> to the legacy-bank folder.");
   } // end find
} // end SampleLocator
