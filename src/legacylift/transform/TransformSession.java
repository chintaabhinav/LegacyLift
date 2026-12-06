package legacylift.transform;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import legacylift.adt.DictionaryInterface;
import legacylift.adt.ListInterface;
import legacylift.adt.StackInterface;
import legacylift.analyze.FixMode;
import legacylift.analyze.Rule;
import legacylift.analyze.RuleLoader;
import legacylift.ds.AList;
import legacylift.ds.HashedDictionary;
import legacylift.ds.LinkedStack;
import legacylift.plan.MigrationPlan;
import legacylift.plan.RankedTask;

/** Applies fixes to a working copy of a project, with undo and redo. This is
    what the Transform tab uses; the original project is never modified.
    - The working copy is made on first use (preview or apply).
    - SAFE tasks are applied directly.
    - CHECK tasks are applied, then the whole working copy is compiled in
      memory; if it fails, the file is restored and the task is marked
      REVERTED with the first compiler error. With no compiler (a JRE), CHECK
      tasks are treated as MANUAL, with the reason.
    - MANUAL tasks are never applied.
    Undo and redo use two of our LinkedStacks of FileEdits. Undo pops the
    last edit, writes its old text, and pushes it on the redo stack; redo does
    the reverse. A new successful apply clears the redo stack. (A reverted
    CHECK leaves the files as they were, so it does not clear redo.)
    Original (LegacyLift). */
public class TransformSession
{
   private final File projectRoot;
   private final DictionaryInterface<String, Rule> rulesById;
   private final CompileChecker checker;
   private final ListInterface<RankedTask> fixableTasks;              // SAFE and CHECK
   private final DictionaryInterface<String, RankedTask> taskByKey;
   private final DictionaryInterface<String, TaskStatus> statusByKey;
   private final DictionaryInterface<String, String> reasonByKey;
   private final DictionaryInterface<String, FileEdit> editByKey;    // Applied tasks' edits
   private final ListInterface<RankedTask> manualTasks;               // MANUAL rules
   private final StackInterface<FileEdit> undoStack;
   private final StackInterface<FileEdit> redoStack;
   private WorkingCopy workingCopy; // Made on first use

   /** Creates a session using the JDK's compiler, if there is one.
       Precondition: no argument is null; projectRoot is a folder.
       Postcondition: every SAFE and CHECK task is PENDING; no copy yet.
       Time complexity: O(T + R) for T tasks and R rules.
       @param plan         The migration plan (its ranked tasks).
       @param projectRoot  The original project folder.
       @param rulesFile    The rules CSV (for replacements and imports).
       @throws IllegalArgumentException  if an argument is null or the rules
               file is malformed.
       @throws IOException  if the rules file cannot be read. */
   public TransformSession(MigrationPlan plan, File projectRoot, File rulesFile) throws IOException
   {
      this(plan, projectRoot, rulesFile, ToolProvider.getSystemJavaCompiler());
   } // end constructor

   /** Creates a session with a given compiler (null simulates a JRE).
       Precondition: plan, projectRoot, and rulesFile are not null.
       Postcondition: every SAFE and CHECK task is PENDING (or MANUAL for
       CHECK when compiler is null); no copy yet.
       Time complexity: O(T + R) for T tasks and R rules.
       @param plan         The migration plan.
       @param projectRoot  The original project folder.
       @param rulesFile    The rules CSV.
       @param compiler     The compiler, or null if none is available.
       @throws IllegalArgumentException  if a required argument is null.
       @throws IOException  if the rules file cannot be read. */
   public TransformSession(MigrationPlan plan, File projectRoot, File rulesFile,
                           JavaCompiler compiler) throws IOException
   {
      if ((plan == null) || (projectRoot == null) || (rulesFile == null))
         throw new IllegalArgumentException("Arguments must not be null.");
      this.projectRoot = projectRoot;
      checker = new CompileChecker(compiler);
      rulesById = new HashedDictionary<>();
      ListInterface<Rule> rules = RuleLoader.load(rulesFile);
      for (int r = 1; r <= rules.getLength(); r++)
         rulesById.add(rules.getEntry(r).getId(), rules.getEntry(r));

      fixableTasks = new AList<>();
      taskByKey = new HashedDictionary<>();
      statusByKey = new HashedDictionary<>();
      reasonByKey = new HashedDictionary<>();
      editByKey = new HashedDictionary<>();
      manualTasks = new AList<>();
      ListInterface<RankedTask> ranked = plan.getRankedTasks();
      for (int t = 1; t <= ranked.getLength(); t++)
      {
         RankedTask task = ranked.getEntry(t);
         if (task.getFixMode() == FixMode.MANUAL)
         {
            manualTasks.add(task);
            continue;
         } // end if
         fixableTasks.add(task);
         taskByKey.add(keyOf(task), task);
         if ((task.getFixMode() == FixMode.CHECK) && !checker.isAvailable())
            setStatus(task, TaskStatus.MANUAL, noCompilerReason());
         else
            setStatus(task, TaskStatus.PENDING, "");
      } // end for
      undoStack = new LinkedStack<>();
      redoStack = new LinkedStack<>();
   } // end constructor

   /** Gets the SAFE and CHECK tasks, in ranked order.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The fixable tasks (read-only). */
   public ListInterface<RankedTask> getFixableTasks()
   {
      return fixableTasks;
   } // end getFixableTasks

   /** Gets the tasks of MANUAL rules (never applied), in ranked order.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  The MANUAL tasks (read-only). */
   public ListInterface<RankedTask> getManualTasks()
   {
      return manualTasks;
   } // end getManualTasks

   /** Gets the rule of a task (for its trigger and replacement).
       Precondition: task is not null. Postcondition: unchanged.
       Time complexity: O(1) average.
       @param task  A task.
       @return  The task's rule.
       @throws IllegalArgumentException  if task is null or its rule is not
               in the rules file. */
   public Rule getRule(RankedTask task)
   {
      if (task == null)
         throw new IllegalArgumentException("Task must not be null.");
      Rule rule = rulesById.getValue(task.getRuleId());
      if (rule == null)
         throw new IllegalArgumentException("No rule " + task.getRuleId() + " in the rules file.");
      return rule;
   } // end getRule

   /** Sees whether a task has an applied edit (applied or redone, not undone).
       Precondition: task is not null. Postcondition: unchanged.
       Time complexity: O(1) average.
       @param task  A task.
       @return  True if getAppliedEdit(task) can be called. */
   public boolean hasAppliedEdit(RankedTask task)
   {
      return (task != null) && editByKey.contains(keyOf(task));
   } // end hasAppliedEdit

   /** Gets the edit that applied a task (its file's text before and after).
       Precondition: hasAppliedEdit(task) is true. Postcondition: unchanged.
       Time complexity: O(1) average.
       @param task  A task.
       @return  The edit.
       @throws IllegalStateException  if the task has no applied edit. */
   public FileEdit getAppliedEdit(RankedTask task)
   {
      if (!hasAppliedEdit(task))
         throw new IllegalStateException("The task has no applied edit.");
      return editByKey.getValue(keyOf(task));
   } // end getAppliedEdit

   /** Gets a task's status.
       Precondition: task is not null. Postcondition: unchanged.
       Time complexity: O(1) average.
       @param task  A task.
       @return  Its status; MANUAL for tasks of MANUAL rules. */
   public TaskStatus getStatus(RankedTask task)
   {
      TaskStatus status = statusByKey.getValue(keyOf(task));
      return (status == null) ? TaskStatus.MANUAL : status;
   } // end getStatus

   /** Gets why a task has its status (such as the first compiler error).
       Precondition: task is not null. Postcondition: unchanged.
       Time complexity: O(1) average.
       @param task  A task.
       @return  The reason, or "" if none. */
   public String getReason(RankedTask task)
   {
      String reason = reasonByKey.getValue(keyOf(task));
      if (reason != null)
         return reason;
      return (task.getFixMode() == FixMode.MANUAL)
             ? "MANUAL rule: needs a person (or the AI assistant) to decide the fix." : "";
   } // end getReason

   /** Sees whether CHECK fixes can be verified by compiling.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  True if a Java compiler is available. */
   public boolean isCompilerAvailable()
   {
      return checker.isAvailable();
   } // end isCompilerAvailable

   /** Sees whether the working copy has been made yet.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  True after the first preview or apply. */
   public boolean hasWorkingCopy()
   {
      return workingCopy != null;
   } // end hasWorkingCopy

   /** Gets the working copy's folder, making the copy if needed.
       Precondition: None. Postcondition: the copy exists.
       Time complexity: O(project size) the first time, then O(1).
       @return  The working folder.
       @throws IOException  if the copy cannot be made. */
   public File getWorkingRoot() throws IOException
   {
      return ensureCopy().getWorkingRoot();
   } // end getWorkingRoot

   /** Shows what a task would change, without changing anything.
       Precondition: task is a SAFE or CHECK task of this session.
       Postcondition: no file is changed (the copy is made if needed).
       Time complexity: O(file size).
       @param task  The task.
       @return  The before and after text of the task's file.
       @throws IllegalArgumentException  if the task cannot be rewritten.
       @throws IOException  if the file cannot be read. */
   public Preview preview(RankedTask task) throws IOException
   {
      File file = ensureCopy().toWorking(task.getFile());
      String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
      return Rewriter.rewrite(file, text, task, ruleOf(task));
   } // end preview

   /** Applies one task to the working copy (see the class comment for SAFE,
       CHECK, and MANUAL).
       Precondition: task is not null.
       Postcondition: if APPLIED, the file holds the fix, the edit is on the
       undo stack, and the redo stack is empty; otherwise files are unchanged.
       Time complexity: O(file size), plus a full compile for CHECK.
       @param task  The task.
       @return  The task's new status.
       @throws IOException  if a file cannot be read or written. */
   public TaskStatus apply(RankedTask task) throws IOException
   {
      if (task == null)
         throw new IllegalArgumentException("Task must not be null.");
      if (task.getFixMode() == FixMode.MANUAL)
         return TaskStatus.MANUAL;
      TaskStatus current = getStatus(task);
      if ((current == TaskStatus.APPLIED) || (current == TaskStatus.MANUAL))
         return current;

      Preview change;
      try
      {
         change = preview(task);
      }
      catch (IllegalArgumentException e)
      {
         setStatus(task, TaskStatus.REVERTED, "Needs manual review: " + e.getMessage());
         return TaskStatus.REVERTED;
      } // end try
      if (!change.hasChanges())
      {
         setStatus(task, TaskStatus.APPLIED, "Nothing left to change.");
         return TaskStatus.APPLIED;
      } // end if

      FileEdit edit = new FileEdit(change.getFile(), change.getBefore(), change.getAfter(),
                                   keyOf(task));
      edit.writeNew();
      if (task.getFixMode() == FixMode.CHECK)
      {
         CompileResult compiled = checker.compile(ensureCopy().getWorkingRoot());
         if (!compiled.isSuccess())
         {
            edit.writeOld(); // Revert: the file is exactly as before
            setStatus(task, TaskStatus.REVERTED, "Needs manual review: " + compiled.getFirstError());
            return TaskStatus.REVERTED;
         } // end if
      } // end if
      undoStack.push(edit);
      editByKey.add(keyOf(task), edit);
      redoStack.clear(); // A new change makes the redo history invalid
      setStatus(task, TaskStatus.APPLIED, (task.getFixMode() == FixMode.CHECK)
                                          ? "Compiles after the fix." : "");
      return TaskStatus.APPLIED;
   } // end apply

   /** Applies every pending SAFE task.
       Precondition: None. Postcondition: SAFE tasks are applied.
       Time complexity: O(total size of the affected files).
       @return  How many tasks were applied.
       @throws IOException  if a file cannot be read or written. */
   public int applyAllSafe() throws IOException
   {
      int applied = 0;
      for (int t = 1; t <= fixableTasks.getLength(); t++)
      {
         RankedTask task = fixableTasks.getEntry(t);
         if ((task.getFixMode() == FixMode.SAFE) && (getStatus(task) == TaskStatus.PENDING)
             && (apply(task) == TaskStatus.APPLIED))
            applied++;
      } // end for
      return applied;
   } // end applyAllSafe

   /** Sees whether there is an edit to undo.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  True if undo() can run. */
   public boolean canUndo()
   {
      return !undoStack.isEmpty();
   } // end canUndo

   /** Sees whether there is an edit to redo.
       Precondition: None. Postcondition: unchanged. Time complexity: O(1).
       @return  True if redo() can run. */
   public boolean canRedo()
   {
      return !redoStack.isEmpty();
   } // end canRedo

   /** Undoes the last applied edit: restores the file's exact old text.
       Precondition: canUndo() is true.
       Postcondition: the edit moved to the redo stack; its task is PENDING.
       Time complexity: O(file size).
       @return  The edit that was undone.
       @throws java.util.EmptyStackException  if there is nothing to undo.
       @throws IOException  if the file cannot be written. */
   public FileEdit undo() throws IOException
   {
      FileEdit edit = undoStack.pop();
      edit.writeOld();
      redoStack.push(edit);
      editByKey.remove(edit.getTaskKey());
      statusByKey.add(edit.getTaskKey(), TaskStatus.PENDING);
      reasonByKey.add(edit.getTaskKey(), "Undone.");
      return edit;
   } // end undo

   /** Redoes the last undone edit: writes its new text again.
       Precondition: canRedo() is true.
       Postcondition: the edit moved to the undo stack; its task is APPLIED.
       Time complexity: O(file size).
       @return  The edit that was redone.
       @throws java.util.EmptyStackException  if there is nothing to redo.
       @throws IOException  if the file cannot be written. */
   public FileEdit redo() throws IOException
   {
      FileEdit edit = redoStack.pop();
      edit.writeNew();
      undoStack.push(edit);
      editByKey.add(edit.getTaskKey(), edit);
      statusByKey.add(edit.getTaskKey(), TaskStatus.APPLIED);
      reasonByKey.add(edit.getTaskKey(), "Redone.");
      return edit;
   } // end redo

   /** Compiles the whole working copy in memory.
       Precondition: isCompilerAvailable() is true.
       Postcondition: no file is changed.
       Time complexity: that of the Java compiler on the project.
       @return  The compile result.
       @throws IllegalStateException  if no compiler is available.
       @throws IOException  if the copy cannot be made or read. */
   public CompileResult compileWorkingCopy() throws IOException
   {
      return checker.compile(ensureCopy().getWorkingRoot());
   } // end compileWorkingCopy

   /** Exports the working copy as a new folder "&lt;project&gt;-modernized"
       inside a chosen folder.
       Precondition: parentFolder is an existing folder.
       Postcondition: the new folder holds the modernized project.
       Time complexity: O(project size).
       @param parentFolder  Where to create the new folder.
       @return  The new folder.
       @throws IllegalArgumentException  if parentFolder is not a folder.
       @throws IOException  if the folder already exists or copying fails. */
   public File exportTo(File parentFolder) throws IOException
   {
      if ((parentFolder == null) || !parentFolder.isDirectory())
         throw new IllegalArgumentException("Not a folder: " + parentFolder);
      File destination = new File(parentFolder,
                                  projectRoot.getAbsoluteFile().getName() + "-modernized");
      ensureCopy().exportTo(destination);
      return destination;
   } // end exportTo

   private WorkingCopy ensureCopy() throws IOException
   {
      if (workingCopy == null)
         workingCopy = WorkingCopy.create(projectRoot);
      return workingCopy;
   } // end ensureCopy

   private Rule ruleOf(RankedTask task)
   {
      Rule rule = rulesById.getValue(task.getRuleId());
      if (rule == null)
         throw new IllegalArgumentException("No CSV rule for " + task.getRuleId());
      return rule;
   } // end ruleOf

   private void setStatus(RankedTask task, TaskStatus status, String reason)
   {
      statusByKey.add(keyOf(task), status);
      reasonByKey.add(keyOf(task), reason);
   } // end setStatus

   private static String keyOf(RankedTask task)
   {
      return task.getClassKey() + "|" + task.getRuleId();
   } // end keyOf

   private static String noCompilerReason()
   {
      return "No Java compiler available (LegacyLift is running on a JRE, not a JDK), so this"
             + " CHECK fix cannot be verified by compiling; treated as manual.";
   } // end noCompilerReason
} // end TransformSession
