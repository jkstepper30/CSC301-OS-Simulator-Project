# Contributing - coding standards and workflow

## Coding standards

Keep the code simple enough that anyone on the team can explain any file at the demo.

**Formatting**
- 3 space indent, no tabs.
- Opening brace on the same line: `public void step(int time){`, `if(x > 0){`, `} else {`
- A one-line `if` or `for` body can skip the braces, but put it on the next line, indented.
- One public class per file, with the file named after the class.

**Naming**
- Classes are `PascalCase` (`ProcessManager`). Methods and variables are `camelCase` (`loadFile`, `readyQueue`).
- Constants are `UPPER_CASE` (`MAX_BURST`).
- Use names that say what something is: `arrival`, `burst` and `pageNumber`, not `a`, `b` and `x`.
  Loop counters can be `i` and `j`.

**Comments**
- Use `//` comments, short and lowercase is fine.
- Put a comment at the top of every class saying what it does and which milestone it belongs to.
- Comment the *why*, especially rules like tie breakers and time units.
- Use `// instance variables` and `// methods` to split up a class.

**Design rules (from the project doc)**
- Every manager implements `engine.Manager` (or extends `engine.BaseManager`). The dashboard only talks to managers through it.
- Managers only change state inside `step()`, `load()`, `configure()` or `reset()`, and log what happened with `logEvent(...)`.
- No real time: no `Thread.sleep()` in simulation code. Time only moves through `SimClock`.
- Never touch real files outside `data/` and `exports/`. Never run host commands, never use the real network,
  and never use real passwords.
- Core algorithms (scheduling, page replacement, file commands, disk scheduling, routing, locks) must be written by us,
  not taken from a library.
- Validate input before using it. A rejected input must not change anything.

**Tests**
- Every new algorithm or command gets a normal test and at least one boundary or invalid-input test, added to the right
  `*Tests.java` file in `src/tests/`.
- Expected values come from a hand calculation that goes in `expected_results/`.
- `sim test` (Windows) / `./sim.sh test` (Mac/Linux) must pass before you open a pull request.

## Branching and review workflow

- `main` always builds and passes the tests. Nobody pushes straight to `main`.
- Make one branch per backlog item, named `type/short-description`:
  - `feature/sjf-scheduler`
  - `fix/csv-blank-line`
  - `test/memory-boundaries`
  - `docs/user-guide`
- Commit small and often. Commit messages say what changed, e.g. `Add SRTF preemption on arrival`.
- Open a pull request into `main` when the item is done:
  1. Fill in what changed and how you tested it.
  2. GitHub Actions has to be green (build + tests).
  3. At least **one other team member** reviews and approves. The reviewer actually runs it and checks the
     style rules above.
  4. The author merges after approval, then deletes the branch.
- Before each milestone, the project lead tags the release on `main`: `git tag m1` (then `m2`, `m3`, `m4`, `v1.0`)
  and `git push --tags`.
- Use the GitHub Issues / Project board for the sprint backlog. Link each pull request to its issue.

## Setting up the repo the first time

```
cd OS_Simulator
git init
git add .
git commit -m "Milestone 1 prototype"
git branch -M main
git remote add origin https://github.com/jkstepper30/CSC301-OS-Simulator-Project.git
git push -u origin main
```

Then in GitHub, go to Settings > Branches and add a rule for `main` that requires a pull request, 1 approval and passing status checks.
Add every team member and the instructor as collaborators.
