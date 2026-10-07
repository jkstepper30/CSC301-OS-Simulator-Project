# OS Simulator - CSC 301

A safe, deterministic, discrete-event operating system simulator (not a real kernel) with a Java Swing dashboard.
It has process, memory, file, security, device and network managers plus the required parallel computing
component, all on one shared simulation clock and one shared event log.

**Current build: Milestone 1 - Architecture and Interactive Prototype**

**Team:** Group 6 (Name tbd). Members and roles: Jude - Project Lead, Hamza - Process & Memory Engineer, 
Makaila - File & Security Engineer, Juvan - Device & Network Engineer, Jonah - Dashboard & Visualization Engineer,
Zay - Quality & Documentation Engineer. Course: CSC 301, F26, Dr. Williams.


## Requirements

- Java JDK 17 or newer (built and tested with JDK 21)
- Nothing else (why Java was chosen over Python)

## How to run

Run these from the project folder (the folder with `data/` in it):

| What | Windows | Mac / Linux / Git Bash |
|---|---|---|
| Build + open the dashboard | `sim` (or double click `sim.bat`) | `./sim.sh` |
| Build + run all tests in the console | `sim test` | `./sim.sh test` |
| Only build | `sim build` | `./sim.sh build` |

Manual commands, if the scripts don't work:

```
javac -d out src/model/*.java src/engine/*.java src/managers/*.java src/tests/*.java src/dashboard/*.java
java -cp out dashboard.SimulatorDriver
java -cp out tests.TestRunner
```

### Quick demo (2 minutes)

1. Open the dashboard and click **Load Baseline Scenario** on the top bar (or press Alt+B).
2. Click **Step** a few times and watch the time, the Overview cards and the **Event Explorer** fill up.
3. **Process Manager** tab: loaded processes, their states, and the FCFS Gantt chart preview.
4. **Testing Center** tab: click **Run Tests**. It runs the same tests GitHub Actions runs.
5. **Results / Compare** tab: the per-process results table and the policy comparison layout.
6. **Scenario Builder** tab: edit the process table, then click **Save + Send to Process Manager**.
   Bad values, like a negative arrival, are rejected with a message and nothing is changed.
7. Press **Reset**, then **Run**. The same seed gives the same event log every time.

## What works in Milestone 1

| Area | Status |
|---|---|
| Shared clock, event log, seed, run / pause / step / reset, stop time | Working |
| Shared event record (all section 3.1 fields + correlation id) | Working |
| Manager interface (appendix A: configure, load, reset, step, run, snapshot, metrics, validate, export) | Working for all 7 managers |
| Process: load + validate CSV, NEW -> READY arrivals, FCFS Gantt preview | Working |
| Memory: load + validate trace (hex or decimal, optional pid), page numbers | Working |
| File: load + validate script, path normalizing, in-memory root | Working |
| Security, Device, Network, Parallel | Tabs + demo data only (built in later milestones) |
| Dashboard: overview, 7 manager workspaces, scenario builder, testing center, results/compare, event explorer, export | Working prototype |
| Automated tests (58) + GitHub Actions | Working |

Not built yet, coming in future milestones: SJF / SRTF / RR / priority with aging (Milestone 2), FIFO / LRU and running file commands
(Milestone 3), security / device / network logic (Milestone 4), parallel computing and the integrated scenario.

## Project layout

```
src/
  model/       shared data model (SimProcess, MemoryReference, FileNode, SimUser, DeviceRequest, Packet, ParallelTask, ...)
  engine/      SimClock, SimEvent, EventLog, Manager interface, BaseManager, SimulationController
  managers/    one class per manager (Process, Memory, File, Security, Device, Network, Parallel)
  dashboard/   Swing GUI (SimulatorDriver has main)
  tests/       automated tests + TestRunner (used by the dashboard and GitHub Actions)
data/
  baseline/    baseline inputs (process, memory, file)
  samples/     extra example inputs (lab 5 workload, classwork workload, idle gap, mixed trace)
  invalid/     broken inputs the tests use to check that validation works
  scenarios/   files the Scenario Builder saves (not committed)
expected_results/  expected results for the baseline cases (CSV/TXT the tests read + worked_solutions.md)
docs/          architecture notes, risk register, sprint backlog (+ charter, matrix, diagram)
exports/       files the dashboard exports (not committed)
.github/workflows/tests.yml   builds and runs the tests on every push / pull request
```

## Input formats

**processes.csv:** header `pid,arrival,burst,priority`, one process per line.
pid uses letters / digits / _ / -. Arrival is 0-1000, burst 1-100, priority 0-99, where a lower number means higher priority.
Duplicate pids, missing fields, non-numbers and out-of-range values are rejected. If a file is rejected, the old data stays loaded.

**trace.txt:** one reference per line, written as `address` or `pid address`. Addresses can be hex (`0x10A0`) or decimal (`4256`).
`#` starts a comment. Page number = address // page size.

**fs_script.txt:** `command path [text]`. The commands are mkdir, ls, mkfile, write, append, cat, rm and rmdir.
Paths must start with `/`. write and append need text, and the other commands can't have any.

## Simulation rules, time units and tie breakers

- 1 tick = 1 simulated ms. Nothing ever waits on real time.
- Every tick, managers are stepped in a fixed order (Process, Memory, File, Security, Device, Network, Parallel),
  so events at the same time always come out in the same order. Each event also gets a sequence number.
- The same input + same settings + same seed = the same event log (there is a test for this).
- A process becomes ready at the start of its arrival time.
- Completions are handled before new scheduling decisions at the same time.
- Ties go to the earlier arrival, then the earlier line in the input file.
- Lower priority number = higher priority.
- A context switch is only charged when the CPU goes straight from one process to a different one (not after idle).
- Round Robin: a process arriving at time t joins the ready queue before a process whose quantum ran out at time t.

More detail is in `docs/architecture_notes.md`.

## Baseline cases

| Case | Input | Expected results |
|---|---|---|
| Process | `data/baseline/processes_baseline.csv` (P1(0,8,3), P2(1,4,1), P3(2,9,4), P4(3,5,2) from the project doc) | `expected_results/process_baseline_expected.csv` (FCFS, SJF, SRTF, RR q=4, priority) |
| Memory | `data/baseline/trace_baseline.txt` (starts with the doc's 0x0040, 0x10A0, 0x0044, 0x20B0) | `expected_results/memory_baseline_expected.csv` (FIFO and LRU, 256 B pages, 3 frames) |
| File | `data/baseline/fs_script_baseline.txt` | `expected_results/file_baseline_expected.txt` |

The hand working for all three cases is in `expected_results/worked_solutions.md`.

The official Programming 2 trace and `/docs/notes.txt` command sequence will be added to `data/baseline/` when we have them.
Until then, the memory and file baselines are our own small cases.

## Team workflow

See `CONTRIBUTING.md` for coding standards, branches and pull request reviews.

## Sourced Tools

> Follows sections 12.4 and 12.5 of the project document


**Sourced Tools - GenAI Entry 1 (requirements breakdown overview):** Tool/model: Claude (Anthropic), Claude Opus 5.5. Prompt: "What tech stack and architecture is required for an OS simulator project with managers for process, memory, file, security, device, and network? Is this project better suited for Python or Java? What libraries might be needed"
Verification: sections 2, 3, 6, 7.1 and Appendix A. Affected files/sections: Milestone 1 planning, docs/sprint_backlog.md.

**Sourced Tools - GenAI Entry 2 (Windows UI guidance):** Tool/model: Claude (Anthropic), Claude Opus 5.5. Prompt: "For the OS simulator project, using Java or Python how can it mimic Windows UI? Are there graphic library packages with similar assets to Windows UI?".
Affected files/sections: src/model/, src/engine/, src/managers/, src/dashboard/.

**Written by the team without GenAI:** team charter, responsibility matrix, requirements traceability matrix, system
context/component diagram.



**Sourced Tools - External Tool Entry:** Tool/source: Java SE Development Kit 21 (Eclipse Temurin, https://adoptium.net) including
Java Swing. Access date: 10/1/2026. Purpose: language, compiler and GUI toolkit. Contribution: standard library only; no
third-party libraries or copied code. Student modification and verification: n/a. License/citation: GPLv2 with Classpath Exception
(OpenJDK). Affected files/sections: whole project.

**Sourced Tools - External Tool Entry:** Tool/source: GitHub and GitHub Actions (github.com). Access date: 10/1/2026.
Purpose: version control, pull request reviews and automated test runs. Contribution: hosting and CI only.
Student modification and verification: n/a. License/citation: n/a. Affected files/sections: .github/workflows/tests.yml.
