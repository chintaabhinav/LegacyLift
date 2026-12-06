# LegacyLift

**Offline legacy Java modernization planner**
INFO 6205 Final Project · Northeastern University · Fall 2026

---

## What it does

LegacyLift scans a legacy Java project and detects outdated patterns such as `Vector`, `Hashtable`, `StringBuffer`, `Date`, raw types, and manual `close()` calls, plus structural problems like long methods and duplicate code.

It builds a class dependency graph, finds dependency cycles, and plans a safe migration order with a risk-ranked task list. It then applies rule-based fixes, with undo and redo, to a **working copy** of the project, compiling the copy to verify risky fixes. The original project is never changed.

---

## Requirements

- **JDK 17 or newer.** It must be a JDK, not a JRE: CHECK fixes are verified by compiling the working copy with the JDK's built-in compiler (`javax.tools.ToolProvider`). On a JRE the app still runs, but every CHECK fix is shown as "Manual review".
- **No other libraries.** Plain Eclipse project (no Maven or Gradle).

---

## Run in Eclipse

1. **File → Import → General → Existing Projects into Workspace → Next**
2. **Select root directory:** choose the `LegacyLift` folder → **Finish**
3. Make sure the project uses a **JDK 17+**: Project → Properties → Java Build Path → Libraries
4. In the Package Explorer, open `src` → `legacylift.gui`, right-click **`LegacyLiftApp.java`** → **Run As → Java Application**

> **Working directory:** must be the `LegacyLift` project folder (Eclipse's default), because the app reads `rules/rules.csv`.
> To check: Run → Run Configurations → LegacyLiftApp → Arguments → Working directory = `${workspace_loc:LegacyLift}`

---

## Run from a terminal

From the `LegacyLift` project folder:

```bash
mkdir -p bin
javac -d bin $(find src -name '*.java')
java -cp bin legacylift.gui.LegacyLiftApp
```

---

## Demo walkthrough (about 5 minutes)

The sample project, `legacy-bank`, is in the `samples` folder next to the `LegacyLift` folder.

| Step | Where | Action | What you see |
|---|---|---|---|
| 1 | Project tab | Click **Open Project...** and choose `samples/legacy-bank` | 11 files, 77 issues (HIGH 31, MEDIUM 30, LOW 16), 1 cycle, 27 ranked tasks. The file tree shows each file's issue count. |
| 2 | Issues tab | Click any row | The source opens with the issue's line highlighted, and the *Why this matters* panel explains the issue. |
| 3 | Migration Plan tab | Look at the graph and steps | Step 0 breaks the cycle Account → TransactionLog → Customer → Account (in red), then the safe order and ranked tasks. |
| 4 | Migration Plan tab | Double-click **DBUtil** | Its dependents are colored by level: "Changing DBUtil affects 8 classes in 2 levels." |
| 5 | Transform tab | Look at the fixes table | 9 fixes (4 SAFE, 5 CHECK). The line below says 18 tasks need manual review. |
| 6 | Transform tab | Click **Apply All Safe** | 4 StringBuffer → StringBuilder fixes applied; the first diff is shown. |
| 7 | Transform tab | Select **Customer VECTOR** → **Apply** | "Compiling working copy..." then **Reverted**: Customer.java:29 calls `addElement`, which ArrayList doesn't have. The file is restored. |
| 8 | Transform tab | Select **OldReport VECTOR** → **Apply** | It compiles, so it's **Applied**. |
| 9 | Transform tab | Click **Undo**, then **Redo** | The OldReport change is undone, then reapplied. |
| 10 | Transform tab | Click **Export Modernized Project...** | The working copy is saved as `legacy-bank-modernized`. The original folder is unchanged. |

The folder chooser remembers the last project, so reopening `legacy-bank` later is one click.

---

## Tests

```bash
java -cp bin legacylift.test.RunAllDemos                 # 15 demos, about 2 s
java -cp bin legacylift.test.RunAllDemos --with-timing   # 17 demos, about 26 s
```

`RunAllDemos` runs every demo driver in `legacylift.test`, shows each demo's output, and ends with a table of OK and ERROR counts per demo plus a total (**672 OK, 0 ERROR** with `--with-timing`).

- `--with-timing` adds the two timing demos (`DuplicateTimingDemo` and `SortTimingDemo`), which run last.
- **Exit code:** 1 if any check prints ERROR or a demo crashes, 0 otherwise.
- Run a single demo on its own, for example:
  ```bash
  java -cp bin legacylift.test.LinkedStackDemo
  ```

### Where the demos find the sample

They use the first folder that exists, in this order:

1. The system property `legacylift.sample`
2. `../samples/legacy-bank`
3. `../legacy-bank`
4. `samples/legacy-bank`

If the sample is somewhere else, name it with the property:

```bash
java -Dlegacylift.sample=/path/to/legacy-bank -cp bin legacylift.test.RunAllDemos
```

If it isn't found, the demo stops with a message listing every place it looked.

---

## Project structure

| Package / folder | Contents |
|---|---|
| `legacylift.adt` | ADT interfaces: stack, list, dictionary, queue, graph |
| `legacylift.ds` | Our ADT implementations and sorts (no `java.util` collections) |
| `legacylift.scan` | File walker, streaming tokenizer, file analyzer, balance checker |
| `legacylift.analyze` | Rule engine, detectors, dependency extractor, duplicate finder |
| `legacylift.plan` | Migration order, cycle breaking, impact analysis, task ranking |
| `legacylift.transform` | Working copy, rewriter, compile check, undo/redo, export, report |
| `legacylift.gui` | Swing screens: Project, Issues, Migration Plan, Transform |
| `legacylift.test` | One demo driver per ADT and feature, plus `RunAllDemos` |
| `rules/rules.csv` | The legacy-pattern rules (trigger, replacement, fix mode) |
| `../samples/legacy-bank` | Demo project with planted issues (expected results are in the demos) |

---

## Data structures and where each is used

| Structure | Where it's used |
|---|---|
| **Stack** (`LinkedStack`) | Delimiter balance checking, scope and nesting depth while scanning, open `finally` blocks, and Transform's undo/redo (two stacks of file edits) |
| **List** (`AList`) | Every collection in the app: files, issues, rules, tasks, migration steps, graph results, and the Swing table and list models |
| **Hashing** (`HashedDictionary`) | Keyword lookup in the tokenizer, the rule index keyed by trigger token, the graph's adjacency lists, duplicate-code detection by method body, and per-file issue counts |
| **Graph** (`DirectedGraph`) | The class dependency graph: migration order (topological order), cycle detection, and each class's dependents |
| **Queue** (`LinkedQueue`) | Breadth-first impact analysis: which classes are affected, level by level, when a class changes |
| **Sorting** (`MergeSort`) | Stable multi-pass sorts: file tree order, the issues table, the risk-ranked task list, and the report. `InsertionSort` is compared against it in `SortTimingDemo` |
| **Recursion** | Depth-first search in `DirectedGraph` (cycles and migration order), the folder walk in `FileWalker`, and `MergeSort`. Analysis runs on a thread with a 256 MB stack so the DFS handles very long dependency chains |
