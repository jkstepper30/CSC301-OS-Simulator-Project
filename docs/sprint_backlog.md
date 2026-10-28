# Sprint backlog - next 2 weeks (Milestone 2: Process Manager and Simulation Core)

M2 update: the original assigned backlog below is retained as planning history. Current four-share ownership is in [M2 team tasks](m2_team_tasks.md), and completion evidence belongs in [M2 review checklist](m2_review_checklist.md). Local implementation does not establish human review, an agreed meeting time, remote CI or release approval.

Sprint goal: run the required CPU scheduling policies through the shared engine and dashboard, with correct
fractional context-switch costs, metrics, Gantt charts, and tests against hand-worked results.

Week 1 and Week 2 are relative to the start of the M2 sprint; calendar dates are TBD. These are planned tasks,
not completed work. Jude confirms capacity and the dates with the team before the sprint begins. Points are
relative estimates: 1 = small, 2 = medium, 3 = large. Put each item on the GitHub Project board as an issue.

Every task has an owner and a different technical reviewer. The owner implements or coordinates the work;
the reviewer checks the design, source or document, relevant test evidence, and acceptance criteria before
approval. Zay coordinates regression testing, but that does not replace each assigned review.

| ID | Week | Item | Owner | Technical reviewer | Points | Done when |
|---|---|---|---|---|---|---|
| S0a | 1, first | Migrate time representation to integer ticks of 0.1 ms; convert millisecond inputs and displayed/exported results consistently | Hamza | Jonah | 3 | Clock, event costs, manager APIs, process times and charts agree on units; cs = 0, 0.1, 0.5 and 1 ms tests pass without rounding drift |
| S0b | 1, first | Add controller-owned future-event queue ordered by time, phase and insertion sequence | Jude | Hamza | 3 | Completions precede arrivals and scheduling at equal times; RR requeue follows arrivals; reset clears pending work; deterministic replay and overlapping completion tests pass |
| S1 | 1, after S0a/S0b | Shared ready queue and dispatcher; log NEW/READY/RUNNING/TERMINATED transitions | Hamza | Jude | 3 | State changes are driven by the engine and appear in the Event Explorer; no process runs before arrival |
| S2 | 1 | FCFS on the real engine, replacing the preview as the execution path | Hamza | Zay | 1 | Engine results match the FCFS baseline; idle and nonzero context-switch cases pass |
| S3 | 1 | Non-preemptive SJF | Hamza | Zay | 2 | Results match the SJF baseline, including arrival and tie cases |
| S4 | 2 | SRTF; preempt on arrival only when remaining time is shorter | Hamza | Jude | 2 | Results match the SRTF baseline; equal remaining time keeps the current process; preemption count is correct |
| S5 | 2 | Round Robin with quantum q and context-switch cost cs | Hamza | Zay | 3 | RR q=4 baseline passes; simultaneous arrival/quantum expiry and fractional cs tests pass |
| S6 | 2 | Priority with aging; document the aging rule and preemption choice | Hamza | Jude | 3 | Priority baseline passes under stated assumptions; tests demonstrate long waiting without aging and earlier progress with aging |
| S7 | 1 | Account for context-switch overhead and idle time separately | Hamza | Juvan | 1 | Timeline totals reconcile with elapsed time; fractional overhead and idle are reported separately |
| S8 | 2 | Per-process metrics and CSV results: start, completion, waiting, turnaround, response, dispatch count, preemption count and final state | Jonah | Hamza | 2 | Dashboard and CSV use engine results and explicit ms units; hand-worked values match |
| S9 | 2 | System metrics: throughput, CPU utilization, idle time, cs overhead, averages and queue length | Jonah | Juvan | 2 | Results and Overview display consistent units and values; totals and averages match checked examples |
| S10 | 2 | Gantt charts for every policy with IDLE and CS blocks; A/B comparison on the same input | Jonah | Hamza | 2 | Policy A and B run independently and display matching scenario/configuration details; 0.1 ms blocks remain interpretable |
| S11 | 2 | Process state timeline | Jonah | Juvan | 2 | Timeline follows actual state-transition events and labels each state without relying only on color |
| S12 | 1 | JSON process import with the same rules as CSV | Makaila | Hamza | 2 | Equivalent CSV/JSON inputs produce the same model; invalid input leaves loaded data unchanged |
| S13 | 1 and 2 | Expand tests for every algorithm, baseline and classwork workloads, ties, idle gaps, single processes and fractional cs | Zay | Hamza | 3 | Hand-worked expectations are reviewed; new suites pass in the Testing Center and GitHub Actions |
| S14 | 2 | Update time/tie-breaker documentation and write the M2 2-3 page progress report | Zay | Jude | 2 | Report distinguishes implemented behavior from remaining work and cites reviewed test evidence |
| S15 | 1 and 2 | Weekly contribution log and scheduler architecture decision records | Jude | Zay | 1 | Each member records work and reviews; decisions and unresolved issues are recorded with owners |

Sequence: settle S0a/S0b first, then S1/S2/S3/S7; S8-S11 depend on stable engine outputs. S12 and the test
fixtures in S13 can proceed alongside the engine work. Jude reviews progress at the Week 1 checkpoint and
adjusts scope explicitly if capacity is insufficient; work is not considered complete just because it is scheduled.

## Carry-over and submission tasks

| ID | Timing | Task | Owner | Technical reviewer | Done when |
|---|---|---|---|---|---|
| A1 | Week 1 | Obtain the official Programming 2 trace and `/docs/notes.txt` sequence for M3 | Jude | Zay | Sources are confirmed and the files/expected outputs are added with provenance; current small M1 cases remain clearly identified |
| A2 | Before M1 submission | Review the M1 report, charter, matrices, diagrams and prototype evidence | Jude | Zay | Required artifacts are present, links resolve, ownership is confirmed and the team reviews the package |
| A3 | After A2 | Create and push the reviewed M1 release tag on `main` | Jude | Makaila | Reviewed commit and passing CI are recorded, and the intended `m1` tag is visible on the remote |

This document assigns A1-A3; it does not claim that a request, review, commit, push or release has happened.
