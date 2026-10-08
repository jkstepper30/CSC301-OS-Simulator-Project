# OS Simulator - CSC 301

A Java Swing prototype for a deterministic operating-system simulator, with process, memory, file, security,
device and network managers plus the required parallel computing component. The M1 prototype shares one
simulation clock and event log; the planned event-driven engine is described in the architecture notes.

**Current build: Milestone 1 - Architecture and Interactive Prototype**

**Team:** Group 6 (team name TBD). Jude - Project Lead, Hamza - Process & Memory Engineer,
Makaila - File & Security Engineer, Juvan - Device & Network Engineer, Jonah - Dashboard & Visualization Engineer,
Zay - Quality & Documentation Engineer. Course: CSC 301, F26, Dr. Williams.

## Requirements

- Java JDK 17 or newer (built and tested with JDK 21).
- No third-party runtime libraries; the dashboard uses Java Swing.

## How to run

Use the GitHub checkout, `CSC301-OS-Simulator-Project`, for ongoing work. Run these commands from its project
folder (the folder containing `data/` and `src/`):

| What | Windows PowerShell | Mac / Linux / Git Bash |
|---|---|---|
| Build + open the dashboard | `.\sim.bat` (or double-click `sim.bat`) | `sh sim.sh` |
| Build + run all tests in the console | `.\sim.bat test` | `sh sim.sh test` |
| Only build | `.\sim.bat build` | `sh sim.sh build` |

Manual commands, if the scripts do not work:

```text
javac -d out src/model/*.java src/engine/*.java src/managers/*.java src/tests/*.java src/dashboard/*.java
java -cp out dashboard.SimulatorDriver
java -cp out tests.TestRunner
```

### Quick demo (2 minutes)

1. Open the dashboard and click **Load Baseline Scenario** on the top bar (or press Alt+B).
2. Click **Step** a few times and watch the time, Overview cards and **Event Explorer** fill up.
3. **Process Manager** tab: inspect loaded processes, their arrival states and the FCFS Gantt preview.
4. **Testing Center** tab: click **Run Tests**. It invokes the test runner also used by the CI workflow.
5. **Results / Compare** tab: inspect FCFS per-process values and the policy comparison layout; other policies are labelled M2.
6. **Scenario Builder** tab: edit the process table, then click **Save + Send to Process Manager**.
   Invalid values are rejected with a message and leave the manager's previously loaded data unchanged.
7. Press **Reset**, then **Run**. The same inputs, settings and seed reproduce the same prototype event log.

## Milestone 1 document map

| M1 artifact | Location |
|---|---|
| Main report | [Milestone 1 - Architecture and Interactive Prototype](<docs/Milestone 1 - Architecture and Interactive Prototype.docx>) |
| Team charter and responsibility matrix | [Team charter](docs/team_charter.md) and [responsibility matrix](docs/responsibility_matrix.md) |
| Requirements, owners, components and planned tests | [Requirements traceability matrix](docs/requirements_traceability.md) |
| System context | [PNG diagram](docs/diagrams/system_context.png) and [editable draw.io source](docs/diagrams/system_context.drawio) |
| Component architecture | [PNG diagram](docs/diagrams/component_architecture.png) and [editable draw.io source](docs/diagrams/component_architecture.drawio) |
| Shared data model | [PNG diagram](docs/diagrams/shared_data_model.png), [editable draw.io source](docs/diagrams/shared_data_model.drawio), and [data dictionary](docs/architecture_notes.md#shared-data-dictionary) |
| APIs, event schema, current time behavior and planned event-driven design | [Architecture notes and decision records](docs/architecture_notes.md) |
| Standards, review workflow, risks and next sprint | [Contributing](CONTRIBUTING.md), [risk register](docs/risk_register.md), and [assigned two-week backlog](docs/sprint_backlog.md) |
| Small baseline inputs and expected results | [Baseline directory](data/baseline/) and [worked solutions](expected_results/worked_solutions.md) |

The report keeps all required M1 sections in its main body, including the four-column traceability matrix
in Section 3. Figures and tables follow their section's narrative; each figure links to its editable source.

The report and design artifacts describe M1 deliverables and planned work. They do not imply that later
manager algorithms, team sign-off, a remote CI run, a submission or a release tag have been completed.

## What works in Milestone 1

| Area | Current code status |
|---|---|
| Shared clock, event log, seed, run / pause / step / reset, stop time | Implemented with whole-millisecond fixed ticks |
| Shared event record (section 3.1 fields plus correlation ID and sequence) | Implemented; current default correlation ID is `SCN-1` |
| Manager API (configure, load, reset, step, run, snapshot, metrics, validate, export) | Declared across all seven managers; four demo managers have stub loading/step behavior |
| Process | CSV import/validation, NEW -> READY arrivals and FCFS results/Gantt preview; complete scheduling is not implemented |
| Memory | Trace import/validation (hex or decimal, optional pid), page-number calculation and reference logging; no replacement engine yet |
| File | Script import/validation, path normalization and in-memory root; commands are not executed yet |
| Security, Device, Network, Parallel | Manager tabs, configuration fields and demo state; algorithms/importers are later work |
| Dashboard | Overview, seven manager workspaces, process/memory/file Scenario Builder, Testing Center, Results/Compare layout, Event Explorer and CSV exports |
| Automated testing | 58 prototype checks; GitHub Actions build/test workflow configured |

M2 work includes a future-event queue, 0.1 ms integer ticks, a real dispatcher and FCFS / SJF / SRTF / RR /
priority with aging. FIFO / LRU and file-command execution belong to M3; security / device / network logic
belongs to M4. Parallel computing and the integrated scenario also remain future work. The architecture
notes and backlog distinguish these designs from implemented source behavior.

## Project layout

```text
src/
  model/       process, memory reference, file, user, request, packet and task records
  engine/      SimClock, SimEvent, EventLog, Manager, BaseManager, SimulationController
  managers/    Process, Memory, File, Security, Device, Network and Parallel
  dashboard/   Swing GUI; SimulatorDriver contains main
  tests/       test suites and TestRunner
data/
  baseline/    small process, memory and file baseline inputs
  samples/     additional workload examples
  invalid/     invalid inputs used by validation tests
  scenarios/   Scenario Builder output (not committed)
expected_results/  expected CSV/TXT values and hand-worked solutions
docs/
  Milestone 1 - Architecture and Interactive Prototype.docx
  team_charter.md
  responsibility_matrix.md
  requirements_traceability.md
  architecture_notes.md
  risk_register.md
  sprint_backlog.md
  diagrams/    PNG diagrams and editable .drawio files
exports/       generated CSV exports (not committed)
.github/workflows/tests.yml   build/test workflow for pushes and pull requests
```

## Input formats

**processes.csv:** header `pid,arrival,burst,priority`, one process per line.
pid uses letters / digits / _ / -. Arrival is 0-1000, burst 1-100, priority 0-99, where a lower number means
higher priority. Duplicate pids, missing fields, non-numbers and out-of-range values are rejected.
Rejected input leaves prior loaded manager data intact.

**trace.txt:** one reference per line, written as `address` or `pid address`. Addresses may be hexadecimal
(`0x10A0`) or decimal (`4256`). `#` starts a comment. Page number = address // page size.

**fs_script.txt:** `command path [text]`. Commands are mkdir, ls, mkfile, write, append, cat, rm and rmdir.
Paths must start with `/`. write and append require text; the other commands cannot have any.

## Simulation rules and planned time migration

Current M1 code uses **1 tick = 1 simulated ms** and steps managers in Process, Memory, File, Security,
Device, Network, Parallel order. Arriving processes become READY; FCFS preview ties use arrival then input
order. The shared seed and reset support deterministic replay. Current settings accept integer values,
so context-switch costs of 0.1 and 0.5 ms are not supported yet.

The selected M2 design uses **1 integer tick = 0.1 ms**, converts millisecond inputs by multiplying by 10,
and displays/exports results in labelled milliseconds. The controller will order pending events by time,
phase and insertion sequence: completions, arrivals, RR requeue, then scheduling. Managers will schedule
completion events instead of independently jumping the shared clock. A direct process-to-process switch
incurs context-switch cost; a dispatch after idle does not. These are planned engine changes, not current
capabilities. See [architecture notes](docs/architecture_notes.md#simulation-time-strategy).

## Baseline cases

| Case | Input | Expected results |
|---|---|---|
| Process | `data/baseline/processes_baseline.csv`: P1(0,8,3), P2(1,4,1), P3(2,9,4), P4(3,5,2) from the project doc | `expected_results/process_baseline_expected.csv`: FCFS, SJF, SRTF, RR q=4 and priority |
| Memory | `data/baseline/trace_baseline.txt`: starts with 0x0040, 0x10A0, 0x0044, 0x20B0 | `expected_results/memory_baseline_expected.csv`: FIFO and LRU, 256 B pages, 3 frames |
| File | `data/baseline/fs_script_baseline.txt` | `expected_results/file_baseline_expected.txt` |

The hand working is in [worked_solutions.md](expected_results/worked_solutions.md). Expected values for later
algorithms are reference cases, not evidence that those algorithms already run. The memory and file inputs
are small team cases suitable for M1. The official Programming 2 trace and `/docs/notes.txt` command sequence
remain to be obtained for M3.

## Team workflow

Use this GitHub checkout for ongoing work. See [CONTRIBUTING.md](CONTRIBUTING.md) for coding standards,
branches and pull request reviews, the [charter](docs/team_charter.md) for team coordination, and the
[backlog](docs/sprint_backlog.md) for named owners/reviewers. Sprint Week 1/Week 2 are relative; calendar dates
are TBD.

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

**Sourced Tools - External Tool Entry:** Tool/source: draw.io (diagrams.net web application, https://app.diagrams.net).
Access date: 10/7/2026. Purpose: open editable architecture diagrams and export report figures. Contribution: loaded
three native `.drawio` sources initially generated using Python's standard-library XML tools and exported their PNG figures.
Student modification and verification: labels, styles, shape geometry and connector paths were checked against the
diagram data embedded in each PNG; report images were verified as identical to those exports. License/citation:
draw.io / diagrams.net, https://www.drawio.com. Affected files/sections: docs/diagrams/system_context.drawio,
component_architecture.drawio, shared_data_model.drawio, their matching PNG exports, and M1 report Figures 1-3.
