package legacylift.test;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.io.IOException;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import legacylift.adt.ListInterface;
import legacylift.ds.AList;
import legacylift.gui.ProjectPanel;

/** A demo driver for opening projects, in the style of LinkedBagDemo1.
    Checks:
    - SampleLocator: the legacylift.sample property is tried first, then
      ../samples/legacy-bank, then ../legacy-bank, then samples/legacy-bank; the
      first existing folder wins;
      if none exists, the error message lists every place it looked.
    - The folder chooser remembers the last folder opened (stored in
      java.util.prefs.Preferences) and starts there with it selected.
    - The Project tab has no Load Sample button, Open Project... is the
      default button, and the empty state tells the user to open a folder.
    The Preferences checks use a throwaway node, so the real "last folder"
    setting is not changed.
    Usage: java legacylift.test.OpenProjectDemo [scratch-folder]
    Original (LegacyLift). */
public class OpenProjectDemo
{
   private static final String TEST_NODE = "/legacylift/test/OpenProjectDemo";

   public static void main(String[] args) throws IOException, BackingStoreException
   {
      System.setProperty("java.awt.headless", "true");
      File scratch = (args.length > 0) ? new File(args[0])
                     : new File(System.getProperty("java.io.tmpdir"), "legacylift-open-test");
      File first = new File(scratch, "first");
      File second = new File(scratch, "second");
      File missing = new File(scratch, "missing");
      first.mkdirs();
      second.mkdirs();
      missing.delete();

      testLocator(first, second, missing);
      testRealSample();
      testRememberedFolder(first, missing);
      testProjectTab();
      System.out.println("\nDone.");
   } // end main

   private static void testLocator(File first, File second, File missing)
   {
      System.out.println("--- SampleLocator search order ---");
      String[] both = {first.getPath(), second.getPath()};
      check("default order after the property: ../samples/legacy-bank, ../legacy-bank,"
            + " samples/legacy-bank", SampleLocator.FALLBACKS.length == 3
            && SampleLocator.FALLBACKS[0].equals("../samples/legacy-bank")
            && SampleLocator.FALLBACKS[1].equals("../legacy-bank")
            && SampleLocator.FALLBACKS[2].equals("samples/legacy-bank"));
      check("property name is legacylift.sample", SampleLocator.PROPERTY.equals("legacylift.sample"));
      check("the property wins when its folder exists",
            SampleLocator.find(second.getPath(), both).equals(second));
      check("property not set (null): the first existing fallback wins",
            SampleLocator.find(null, both).equals(first));
      check("property empty: skipped like null", SampleLocator.find("", both).equals(first));
      check("property names a missing folder: falls through to the fallbacks",
            SampleLocator.find(missing.getPath(), both).equals(first));
      check("a missing first fallback is skipped: the second one wins",
            SampleLocator.find(null, new String[] {missing.getPath(), second.getPath()})
                         .equals(second));
      check("a file (not a folder) does not count",
            throwsException(() -> SampleLocator.find(null, new String[] {"rules/rules.csv"}),
                            IllegalStateException.class));

      System.out.println("\n--- SampleLocator when the sample is missing ---");
      String message = errorMessage(missing.getPath(), new String[] {missing.getPath() + "-a",
                                                                     missing.getPath() + "-b"});
      System.out.println("   Message:\n   " + message.replace("\n", "\n   "));
      check("throws IllegalStateException that says the sample was not found",
            message.startsWith("Sample project legacy-bank not found. Looked in:"));
      check("the message names the property and its value",
            message.contains("-Dlegacylift.sample=" + missing.getPath()));
      check("the message lists both fallbacks, with absolute paths, in order",
            message.indexOf(missing.getPath() + "-a") < message.indexOf(missing.getPath() + "-b")
            && message.contains(new File(missing.getPath() + "-b").getAbsolutePath()));
      check("the message says how to fix it (set -Dlegacylift.sample)",
            message.endsWith("Set -Dlegacylift.sample=<folder> to the legacy-bank folder."));
      check("property not set: the message says \"(not set)\"",
            errorMessage(null, new String[0]).contains("-Dlegacylift.sample  (not set)"));
      check("find(override, null) throws IllegalArgumentException",
            throwsException(() -> SampleLocator.find(null, null), IllegalArgumentException.class));
   } // end testLocator

   private static void testRealSample()
   {
      System.out.println("\n--- SampleLocator.find() on this machine ---");
      File sample = SampleLocator.find();
      System.out.println("   Found: " + sample.getPath() + "  (" + sample.getAbsolutePath() + ")");
      check("find() returns the legacy-bank folder",
            sample.isDirectory() && sample.getName().equals("legacy-bank")
            && new File(sample, "src/com/legacybank/Main.java").isFile());
   } // end testRealSample

   private static void testRememberedFolder(File folder, File missing) throws BackingStoreException
   {
      System.out.println("\n--- Folder chooser remembers the last folder ---");
      Preferences prefs = Preferences.userRoot().node(TEST_NODE);
      prefs.clear();
      try
      {
         String workingDir = canonical(new File("."));
         JFileChooser fresh = ProjectPanel.createChooser(prefs);
         check("nothing stored: starts in the working directory, nothing selected",
               canonical(fresh.getCurrentDirectory()).equals(workingDir)
               && (fresh.getSelectedFile() == null));
         check("the chooser picks folders only",
               fresh.getFileSelectionMode() == JFileChooser.DIRECTORIES_ONLY);

         ProjectPanel.rememberFolder(prefs, folder);
         check("rememberFolder stores the absolute path",
               folder.getAbsolutePath().equals(prefs.get(ProjectPanel.LAST_FOLDER_KEY, null)));
         JFileChooser again = ProjectPanel.createChooser(prefs);
         check("next time: starts in the folder's parent with the folder selected (one click)",
               canonical(again.getCurrentDirectory()).equals(canonical(folder.getParentFile()))
               && (again.getSelectedFile() != null)
               && canonical(again.getSelectedFile()).equals(canonical(folder)));

         ProjectPanel.rememberFolder(prefs, missing);
         JFileChooser gone = ProjectPanel.createChooser(prefs);
         check("stored folder was deleted: back to the working directory, nothing selected",
               canonical(gone.getCurrentDirectory()).equals(workingDir)
               && (gone.getSelectedFile() == null));

         check("createChooser(null) throws IllegalArgumentException",
               throwsException(() -> ProjectPanel.createChooser(null),
                               IllegalArgumentException.class));
         check("rememberFolder(prefs, null) throws IllegalArgumentException",
               throwsException(() -> ProjectPanel.rememberFolder(prefs, null),
                               IllegalArgumentException.class));
      }
      finally
      {
         prefs.removeNode(); // Leave no test data behind
      } // end try
   } // end testRememberedFolder

   private static void testProjectTab()
   {
      System.out.println("\n--- Project tab without Load Sample ---");
      ProjectPanel panel = new ProjectPanel(file -> { }, file -> { }, () -> { }, () -> { });
      ListInterface<String> buttons = buttonTexts(panel);
      check("no \"Load Sample\" button (buttons: " + join(buttons) + ")",
            !buttons.contains("Load Sample"));
      check("\"Open Project...\" is on the tab", buttons.contains("Open Project..."));
      check("default button is \"Open Project...\"",
            panel.getDefaultButton().getText().equals("Open Project..."));
      check("empty state: \"" + ProjectPanel.EMPTY_TEXT + "\"",
            ProjectPanel.EMPTY_TEXT.equals("No project loaded. Click Open Project... and choose"
                                           + " a legacy Java project folder.")
            && hasLabel(panel, ProjectPanel.EMPTY_TEXT));
      check("status line no longer mentions the sample",
            hasLabel(panel, "Open a legacy Java project folder."));
      panel.setBusy(true, "Analyzing ...");
      check("while busy, Open Project... is disabled", !panel.getDefaultButton().isEnabled());
      panel.setBusy(false, "Done.");
      check("after the analysis, Open Project... is enabled again",
            panel.getDefaultButton().isEnabled());
   } // end testProjectTab

   // ---------------------------------------------------------------

   private static String errorMessage(String override, String[] fallbacks)
   {
      try
      {
         SampleLocator.find(override, fallbacks);
         return "";
      }
      catch (IllegalStateException e)
      {
         return e.getMessage();
      } // end try
   } // end errorMessage

   private static String canonical(File file)
   {
      try
      {
         return file.getCanonicalPath();
      }
      catch (IOException e)
      {
         return file.getAbsolutePath();
      } // end try
   } // end canonical

   private static ListInterface<String> buttonTexts(Component root)
   {
      ListInterface<String> texts = new AList<>();
      collectButtons(root, texts);
      return texts;
   } // end buttonTexts

   private static void collectButtons(Component component, ListInterface<String> texts)
   {
      if ((component instanceof JButton) && !((JButton) component).getText().isEmpty())
         texts.add(((JButton) component).getText()); // Skips unlabeled scroll and split arrows
      if (component instanceof Container)
      {
         Component[] children = ((Container) component).getComponents();
         for (int index = 0; index < children.length; index++)
            collectButtons(children[index], texts);
      } // end if
   } // end collectButtons

   private static boolean hasLabel(Component component, String text)
   {
      if ((component instanceof JLabel) && text.equals(((JLabel) component).getText()))
         return true;
      if (component instanceof Container)
      {
         Component[] children = ((Container) component).getComponents();
         for (int index = 0; index < children.length; index++)
         {
            if (hasLabel(children[index], text))
               return true;
         } // end for
      } // end if
      return false;
   } // end hasLabel

   private static String join(ListInterface<String> aList)
   {
      String result = "";
      for (int position = 1; position <= aList.getLength(); position++)
         result = result + (position > 1 ? ", " : "") + aList.getEntry(position);
      return result;
   } // end join

   private static void check(String description, boolean passed)
   {
      if (passed)
         System.out.println("OK    " + description);
      else
         System.out.println("ERROR " + description);
   } // end check

   // Returns true if running action throws an exception of the given type.
   private static boolean throwsException(Runnable action,
                                          Class<? extends RuntimeException> type)
   {
      try
      {
         action.run();
         return false;
      }
      catch (RuntimeException e)
      {
         return type.isInstance(e);
      } // end try
   } // end throwsException
} // end OpenProjectDemo
