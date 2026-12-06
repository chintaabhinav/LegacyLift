package legacylift.gui;

import javax.swing.JComponent;
import javax.swing.JTabbedPane;

/** The window's four tabs. Issues, Migration Plan, and Transform stay
    disabled until a project has been analyzed.
    Original (LegacyLift). */
public final class MainTabs extends JTabbedPane
{
   private static final long serialVersionUID = 1L;

   /** Creates the tabs with only Project enabled.
       Precondition: no argument is null.
       Postcondition: four tabs; only Project is enabled.
       Time complexity: O(1).
       @param project    The Project tab.
       @param issues     The Issues tab.
       @param plan       The Migration Plan tab.
       @param transform  The Transform tab.
       @throws IllegalArgumentException  if an argument is null. */
   public MainTabs(JComponent project, JComponent issues, JComponent plan, JComponent transform)
   {
      if ((project == null) || (issues == null) || (plan == null) || (transform == null))
         throw new IllegalArgumentException("Tabs must not be null.");
      addTab("Project", project);
      addTab("Issues", issues);
      addTab("Migration Plan", plan);
      addTab("Transform", transform);
      setProjectLoaded(false);
   } // end constructor

   /** Enables or disables the Issues, Migration Plan, and Transform tabs.
       Precondition: None.
       Postcondition: those tabs are enabled exactly when loaded is true.
       Time complexity: O(1).
       @param loaded  True once an analysis has finished. */
   public void setProjectLoaded(boolean loaded)
   {
      for (int index = 1; index < getTabCount(); index++)
         setEnabledAt(index, loaded);
      if (!loaded)
         setSelectedIndex(0);
   } // end setProjectLoaded
} // end MainTabs
