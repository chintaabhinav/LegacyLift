LegacyLift - offline legacy Java modernization planner
INFO 6205 Final Project, Northeastern University, Fall 2026

======================================================================
WHAT IT DOES
======================================================================
LegacyLift scans a legacy Java project and detects outdated patterns such as
Vector, Hashtable, StringBuffer, Date, raw types, and manual close() calls,
plus structural problems like long methods and duplicate code. It builds a
class dependency graph, finds dependency cycles, and plans a safe migration
order with a risk-ranked task list. It then applies rule-based fixes, with
undo and redo, to a working copy of the project, compiling the copy to verify
risky fixes, so the original project is never changed.

======================================================================
REQUIREMENTS
======================================================================
- JDK 17 or newer. It must be a JDK, not a JRE: CHECK fixes are verified by
  compiling the working copy with the JDK's built-in compiler
  (javax.tools.ToolProvider). On a JRE the app still runs, but every CHECK
  fix is shown as "Manual review".
- No other libraries. Plain Eclipse project (no Maven or Gradle).

======================================================================
RUN IN ECLIPSE
======================================================================
1. File > Import > General > Existing Projects into Workspace > Next.
2. "Select root directory": choose the LegacyLift folder > Finish.
3. Make sure the project's JRE System Library is a JDK 17+ (Project >
   Properties > Java Build Path > Libraries).
4. In the Package Explorer, open src > legacylift.gui, right-click
   LegacyLiftApp.java > Run As > Java Application.

The working directory must be the LegacyLift project folder (Eclipse's
default), because the app reads rules/rules.csv.
To check: Run > Run Configurations > LegacyLiftApp > Arguments > Working
directory = ${workspace_loc:LegacyLift}.

======================================================================
RUN FROM A TERMINAL
======================================================================
From the LegacyLift project folder:

   mkdir -p bin
   javac -d bin $(find src -name '*.java')
   java -cp bin legacylift.gui.LegacyLiftApp

======================================================================
DEMO WALKTHROUGH (about 5 minutes)
======================================================================
1. Project tab: click "Open Project..." (or press Enter; it is the default
   button) and choose the sample banking project folder, legacy-bank. It is
   at ../samples/legacy-bank (in a samples folder next to the LegacyLift
   folder), ../legacy-bank (next to it), or samples/legacy-bank (inside it). The project is analyzed: 11 files, 77 issues (HIGH 31,
   MEDIUM 30, LOW 16), 1 cycle, 27 ranked tasks. The file tree shows each
   file's issue count. The chooser remembers this folder, so next time it
   opens with legacy-bank already selected: one click on Open reopens it.
2. Issues tab: every issue, sorted by file and line, colored by severity.
   Click a row to see the source with the issue's line highlighted.
3. Migration Plan tab: the migration steps (step 0 breaks the cycle
   Account -> TransactionLog -> Customer -> Account, drawn in red), the
   ranked tasks, and the dependency graph.
4. Double-click DBUtil in the graph: its dependents are colored by level,
   and the status bar says "Changing DBUtil affects 8 classes in 2 levels."
5. Transform tab: 9 fixes (4 SAFE, 5 CHECK). The line under the table says
   18 tasks need manual review and names their rules.
6. Click "Apply All Safe": the 4 StringBuffer -> StringBuilder fixes are
   applied. The first one (DBUtil) is selected and its Before/After diff is
   shown with the changed line highlighted.
7. Select Customer VECTOR and click "Apply". The status bar shows
   "Compiling working copy..." and the buttons are disabled. The fix is
   Reverted: Details shows the compiler error (Customer.java:29 calls
   addElement, which ArrayList does not have). The file is restored.
8. Select OldReport VECTOR and click "Apply". It compiles, so it is kept
   (Applied).
9. Click "Undo": the OldReport change is undone (back to Pending) and its
   diff is shown. "Redo" would apply it again.
10. Click "Export Modernized Project..." and choose a folder. The working
    copy is saved there as legacy-bank-modernized. The original legacy-bank
    folder is unchanged.

======================================================================
TESTS
======================================================================
   java -cp bin legacylift.test.RunAllDemos
   java -cp bin legacylift.test.RunAllDemos --with-timing

RunAllDemos runs every demo driver in legacylift.test in sequence, shows each
demo's output, and ends with a table of OK and ERROR counts per demo plus a
total line (672 OK, 0 ERROR with --with-timing).
- --with-timing also runs the two timing demos (DuplicateTimingDemo and
  SortTimingDemo, about 25 seconds together). They run last. Without the
  flag the run takes about 2 seconds.
- Exit code: 1 if any check prints ERROR or a demo crashes, 0 otherwise.

A single demo can also be run on its own, for example:
   java -cp bin legacylift.test.LinkedStackDemo

The demos analyze the legacy-bank sample. They look for it in this order:
the system property legacylift.sample, then ../samples/legacy-bank, then
../legacy-bank, then samples/legacy-bank (relative to the working
directory). If the sample is
somewhere else, name it with the property:
   java -Dlegacylift.sample=/path/to/legacy-bank -cp bin legacylift.test.RunAllDemos
If it is not found, the demo stops with a message listing every place it
looked.

======================================================================
PROJECT STRUCTURE
======================================================================
legacylift.adt        ADT interfaces: stack, list, dictionary, queue, graph
legacylift.ds         our ADT implementations and sorts (no java.util collections)
legacylift.scan       file walker, streaming tokenizer, file analyzer, balance checker
legacylift.analyze    rule engine, detectors, dependency extractor, duplicate finder
legacylift.plan       migration order, cycle breaking, impact analysis, task ranking
legacylift.transform  working copy, rewriter, compile check, undo/redo, export, report
legacylift.ai         reserved for the AI client (not implemented yet; package is empty)
legacylift.gui        Swing screens: Project, Issues, Migration Plan, Transform
legacylift.test       one demo driver per ADT and feature, plus RunAllDemos

rules/rules.csv           the legacy-pattern rules (trigger, replacement, fix mode)
legacy-bank               demo project with planted issues, at
                          ../samples/legacy-bank, ../legacy-bank, or
                          samples/legacy-bank (expected results are in the demos)

======================================================================
DATA STRUCTURES AND WHERE EACH IS USED
======================================================================
Stack (LinkedStack)        Delimiter balance checking, scope and nesting depth while
                           scanning a file, open finally blocks, and Transform's
                           undo/redo (two stacks of file edits).
List (AList)               Every collection in the app: files, issues, rules, tasks,
                           migration steps, graph results, and the Swing table and
                           list models.
Hashing (HashedDictionary) Keyword lookup in the tokenizer, the rule index keyed by
                           trigger token, the graph's adjacency lists, duplicate-code
                           detection by method body, and per-file issue counts.
Graph (DirectedGraph)      The class dependency graph: migration order (topological
                           order), cycle detection, and each class's dependents.
Queue (LinkedQueue)        Breadth-first impact analysis: which classes are affected,
                           level by level, when a class changes.
Sorting (MergeSort)        Stable multi-pass sorts: file tree order, the issues table,
                           the risk-ranked task list, and the report. InsertionSort is
                           compared against MergeSort in SortTimingDemo.
Recursion                  Depth-first search in DirectedGraph (cycles and migration
                           order), the folder walk in FileWalker, and MergeSort.
                           Analysis runs on a thread with a 256 MB stack so the DFS
                           handles very long dependency chains.
