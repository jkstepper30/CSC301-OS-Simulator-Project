# Sprint backlog - next 2 weeks (Milestone 2: Process Manager and Simulation Core)

Sprint goal: every required CPU scheduling algorithm works through the dashboard, with correct metrics, context
switch overhead, a Gantt chart that shows idle and context-switch blocks, and tests against hand-worked results.

Put each item on the GitHub Project board as an issue. Points: 1 = small, 2 = medium, 3 = large.

| ID | Item | Owner | Points | Done when |
|---|---|---|---|---|
| S1 | Shared ready queue + dispatcher in ProcessManager (state changes NEW/READY/RUNNING/TERMINATED, logged as events) | [name] | 3 | Every state change shows up in the Event Explorer |
| S2 | FCFS on the real engine (replace the preview) | [name] | 1 | Matches the FCFS rows in `expected_results/` |
| S3 | Non-preemptive SJF | [name] | 2 | Matches the SJF rows |
| S4 | SRTF (preempt on arrival, equal remaining time = keep the current process) | [name] | 2 | Matches the SRTF rows; preemption count is right |
| S5 | Round Robin with quantum q and context switch cost cs | [name] | 3 | Matches the RR q=4 rows; a cs > 0 test passes |
| S6 | Priority with aging: pick and document the aging rule and whether it is preemptive | [name] | 3 | Starvation shows up without aging and goes away with it |
| S7 | Context switch overhead counted separately; idle time recorded | [name] | 1 | Overhead and idle appear in the metrics |
| S8 | Per-process metrics: start, completion, waiting, turnaround, response, dispatch count, preemption count, final state | [name] | 2 | Shown in the Results tab and exported to CSV |
| S9 | System metrics: throughput, CPU utilization, idle time, cs overhead, averages, queue length | [name] | 2 | Shown in Results + Overview |
| S10 | Gantt chart for every policy, with IDLE + CS blocks | [name] | 2 | Results tab can compare Policy A vs B side by side |
| S11 | Process state timeline view | [name] | 2 | Shows each process's states over time |
| S12 | JSON import for processes (CSV already works) | [name] | 2 | Same validation rules as CSV |
| S13 | Tests: every algorithm on the baseline + the classwork workload + boundary cases (ties, idle gap, single process, cs > 0) | [name] | 3 | All green in the Testing Center and GitHub Actions |
| S14 | Write the tie-breaker / time-unit section and the 2-3 page progress report | [name] | 2 | Committed in `docs/` |
| S15 | Weekly contribution log + architecture decision records for the scheduler design | [name] | 1 | Committed in `docs/` |

Carry-over / admin:
- Ask the instructor for the Programming 2 trace and the `/docs/notes.txt` command sequence (needed for Milestone 3).
- Tag `m1` on `main` once the team has reviewed the Milestone 1 submission.
