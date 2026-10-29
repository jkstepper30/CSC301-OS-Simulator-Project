# OS Simulator - CSC 301

Milestone 2 implements the Process Manager and shared discrete-event simulation core in a Java Swing dashboard. All simulation time uses integer 0.1 ms ticks internally and labelled milliseconds in the interface and exports. Memory/file import foundations and the other manager workspaces remain available for later milestones.

**Team:** Group 6 — Jude (lead), Hamza (process/memory), Makaila (file/security), Juvan (device/network), Jonah (dashboard/implementation), Za'Vion (quality/documentation). Current M2 work shares are in [team tasks](docs/m2_team_tasks.md). Assignments are distinct from actual contribution evidence.

## Build, test and launch

Install JDK 17 or newer; the project uses only Java standard libraries and Swing. Run from the folder containing `src/` and `data/`. The launch scripts also set their working directory automatically.

| Action | Windows PowerShell | Mac / Linux / Git Bash |
|---|---|---|
| Build and open dashboard | `.\sim.bat` | `sh sim.sh` |
| Build and run automated tests | `.\sim.bat test` | `sh sim.sh test` |
| Build only | `.\sim.bat build` | `sh sim.sh build` |

Manual commands:

```text
javac -encoding UTF-8 -d out src/model/*.java src/engine/*.java src/managers/*.java src/tests/*.java src/dashboard/*.java
java -cp out tests.TestRunner
java -cp out dashboard.SimulatorDriver
```

If `javac` is not found, install a JDK and reopen the terminal. If inputs cannot be found, start with the scripts or change to the project folder. Reset before changing a completed run's settings. Error messages identify rejected input; the previous valid scenario is retained.

## Milestone 2 demonstration

1. Load Baseline Scenario. Open Process Manager and choose a policy and settings.
2. Step through actual events, then Run. Pause and Reset to check control behavior. Speed changes animation delay, not simulated milliseconds. Stop time includes events exactly at the chosen time.
3. Inspect actual process state, per-process results, CPU Gantt segments and state history. IDLE and CS blocks distinguish idle CPU and dispatcher/context-switch overhead.
4. In Scenario Builder, load or enter the six-process case from `data/samples/processes_six_io.csv` or its equivalent JSON. Show A blocking after 1 CPU ms and returning after 2 ms. Invalid input leaves the previous valid scenario intact.
5. Run Testing Center and inspect expected/actual values. Tests include all six original scheduling variants, fractional costs, RR arrival ties, I/O blocking, horizon truncation, invalid input, aging and deterministic replay.
6. In Results / Compare, choose A/B policies and run the comparison. Both execute the same engine on independent copies of the same inputs, configuration, seed and stop horizon; live results and event log are unchanged.
7. Inspect Event Explorer and export the current results or comparison bundle. CSV files include the scenario/settings, actual results, events, states and Gantt data. Outputs go under `exports/` and are ignored by Git.

For the original Priority baseline set agingStep=0 and select the documented preemption mode. To demonstrate aging, use `data/samples/processes_aging.csv`, Priority (aging), preemption=true, agingInterval=1 and agingStep=1; compare with agingStep=0.

## Process inputs and settings

Place imported process files inside the project’s `data/` directory. CSV header: `pid,arrival,burst,priority`; optionally add `ioAfter,ioDuration`. JSON uses an array of objects with the same field names. See the equivalent six-process sample files. Times are nonnegative milliseconds in exact tenths; finer precision is rejected rather than rounded. Burst and quantum must be positive. PID, ranges, duplicate IDs and I/O relationships are validated before applying a scenario.

`ioAfter` is CPU time consumed before one simulated I/O block, and `ioDuration` is the block's elapsed duration. Use zero for both when there is no block. This models process blocking for M2; it does not implement a real device, file or network operation.

| Setting | Meaning |
|---|---|
| policy | FCFS, SJF, SRTF, RR, or Priority (aging) |
| quantum | RR quantum in ms |
| contextSwitch | Direct process-replacement overhead in ms; no charge after idle |
| agingInterval | Ready-waiting interval in ms used by aging |
| agingStep | Priority improvement per aging interval; zero disables aging for controlled comparisons |
| priorityPreemptive | Whether Priority may preempt a running process |

SJF is non-preemptive; SRTF is preemptive. The exact queue, timing, switch and aging contracts are in [architecture notes](docs/architecture_notes.md). A partial run reports unfinished state and remaining work without inventing completed-process metrics.

## Verification and evidence

- [Original baseline calculations](expected_results/worked_solutions.md) and [M2 calculations](expected_results/m2_worked_solutions.md).
- [M2 review checklist and local test/screenshot evidence](docs/m2_review_checklist.md), [team work shares](docs/m2_team_tasks.md), and [requirements traceability](docs/requirements_traceability.md).
- GitHub Actions is configured for Windows and Ubuntu with JDK 17 and 21. The M2 remote result must be checked after the user pushes; a previous M1 run does not verify this revision.
- Actual human review, instructor access, contribution records, meeting schedule and release/tag approval remain team responsibilities. Record completed checks with reviewer, date and commit.
- The older [M1 diagram sources and exports](docs/diagrams/README.md) remain architectural background. Current implementation behavior is described in the M2 architecture notes.

## Repository structure and report separation

```text
src/engine/       shared clock, pending-event queue, emitted-event log and contracts
src/model/        process and other manager records
src/managers/     M2 Process Manager and retained manager foundations
src/dashboard/    controls, workspaces, editors, results, comparison and tests
src/tests/        automated baseline, boundary and regression checks
data/baseline/    preserved original small process, memory and file inputs
data/samples/     extra workloads, six-process CSV/JSON and M2 edge cases
data/invalid/     intentionally invalid input fixtures
expected_results/ hand-worked schedules and per-process expectations
docs/             architecture, traceability, planning, review and screenshot evidence
exports/          local generated results (ignored)
data/scenarios/   locally saved inputs (ignored)
```

The milestone report DOCX/PDF is submitted separately and is excluded from this repository and the source ZIP. The M2 template lives in the sibling `Milestone Reports` folder. Supporting Markdown, diagrams, screenshots, fixtures and evidence belong in the repository. Use [CONTRIBUTING](CONTRIBUTING.md) for branches and peer review; keep the actual contribution log and risks current.

## Current assistance disclosure for team review

The M2 implementation, automated tests, supporting documentation and separate report template were developed with OpenAI Codex assistance on October 27, 2026. The exact model/version was not exposed in this session. The user requested implementation and adaptation to their supplied Java examples; that request is not evidence of instructor authorization. The team must record the applicable instructor-authorized purpose, actual student modifications, independent review and verification before submission. Affected locations include `src/`, M2 input/expected-result assets, build/CI files, current documentation, and the separate M2 report template. Local test evidence is recorded separately; future team/CI checks must not be represented as already completed.

The historical M1 entries below are preserved as supplied for manual review. Their original authorship statements do not describe the new M2 work. Complete or correct every retained entry against actual usage and the course template.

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
