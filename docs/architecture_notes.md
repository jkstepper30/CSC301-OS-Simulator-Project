# Architecture notes — Milestone 2

The Process Manager now executes on the shared event-driven controller. Dashboard results and charts read executed state; they do not run a calculated FCFS preview. The retained M1 diagrams describe the original architecture design. Memory/file execution and the security/device/network/parallel algorithms remain later work.

## Components and ownership

| Component | Implemented responsibility |
|---|---|
| SimulationController | Shared SimClock, seed, pending PriorityQueue, run state, inclusive stop horizon, reset and emitted EventLog |
| ScheduledEvent | Due tick, phase, insertion sequence, target, event type, process index and cancellation token |
| ProcessManager | Validated input/settings, ready queue, policies, CPU/I/O state transitions, accounting and actual results |
| SimProcess | Immutable input fields plus remaining CPU, state, start/completion, READY wait, blocked time, dispatch/preemption counts |
| Dashboard | Input/configuration, responsive controls, actual Gantt/state views, independent A/B runs, tests and exports |
| Memory/File and other managers | Retained M1 import/demo behavior; finite observations share the new clock without claiming later algorithms |

Managers own operational state. Shared model types define relationships; they do not authorize unrestricted cross-manager mutation. A process I/O block in M2 is a simulated delay, not a completed device, file or network manager integration.

## Manager API and event participation

The common Manager interface has nine core operations: configure, load, reset, step, run, snapshot, metrics, validate and export. It also has dashboard helper methods for settings and table views.

- `configure(HashMap<String,String>)` validates settings atomically. Process settings reset the attached run only after acceptance.
- `load(String)` validates CSV/JSON before replacing input. Rejection retains the previous scenario and run state; success clears obsolete pending work through reset.
- `reset()` restores loaded input/configuration to initial state. A controller reset also clears pending events, emitted events and sequence counters and restores the seed.
- Process `step(int)` and `run(int)` accept tick horizons for isolated engine execution. Interactive single-event Step is `SimulationController.step()`.
- `snapshot()` and read-only result/metric helpers inspect state. `validate()` returns diagnostics. Process `export("csv")` returns actual per-process results.
- `EventParticipant` adds bindController, initializeEvents, isEventValid, handleEvent and advanceTo. The controller calls these; the manager never jumps the shared clock to skip other work.

## Time and event ordering

One integer tick equals 0.1 ms. SimTime parses exact decimal milliseconds, multiplies by ten, and rejects negative, non-finite, overflowing or finer-than-tenth values. Display/export converts ticks to labelled milliseconds. Counts, priorities, identifiers and addresses are not scaled.

The pending queue orders by `(due tick, phase, insertion sequence)`:

1. CPU completion, quantum expiry, I/O completion and dispatcher completion.
2. New arrivals and aging updates.
3. RR requeue after same-time arrivals.
4. Scheduling decisions.

Each Step advances to and settles one complete timestamp, including newly scheduled same-time work. Run repeats Step. The horizon includes events exactly at that time; an earlier horizon accounts the partial CPU/idle/switch interval without inventing completion. Execution finishes early if no work remains. Tokens invalidate obsolete CPU, dispatcher and aging events after preemption/reset.

All CPU durations and switching costs are simulated. Swing animation delay affects visual speed only. A/B comparisons deep-copy process input and use independent controllers, event logs and seeds. Comparisons do not mutate the live run. The current policies are deterministic; they do not choose scheduling ties randomly. The seeded generator is reset and available for future stochastic workloads.

## Scheduling contract

- FCFS and RR use actual ready-entry FIFO order, including processes returning from I/O. Equal-time arrivals retain input order; RR expiry rejoins after those arrivals.
- SJF is non-preemptive and selects the least remaining CPU work at a dispatch. SRTF uses that ordering and preempts only when a ready process has strictly less remaining work.
- Priority uses lower numerical values first. `priorityPreemptive` selects its mode; an equal effective priority does not preempt the current process.
- SJF/SRTF/Priority selection ties use original arrival time, then input order. The running process continues on an equal preemptive comparison.
- Aging effective priority is `basePriority - floor(cumulativeReadyWait / agingInterval) * agingStep`. READY wait includes earlier ready episodes and excludes RUNNING/BLOCKED time. It is fixed while running. Effective priorities may become negative, allowing a long-waiting process to outrank base priority zero. `agingStep=0` disables aging.
- A direct replacement of one process by a different process incurs the configured context-switch cost. A first dispatch, dispatch after idle, or continuing the same sole RR process has no switch charge. Dispatcher overhead is represented by this cost and is not charged twice.
- New arrivals and completions during a switch are processed on time. At the end of the overhead, select from the then-ready set. Do not reserve an outdated candidate at switch start.

For LOW(0,2,5), HIGH(0,12,0), agingInterval=1, agingStep=1 and preemption=true, HIGH runs 0–6, LOW 6–8 and HIGH 8–14. At 5 ms LOW only ties HIGH; at 6 ms it outranks it. With aging disabled, LOW starts at 12 ms.

## Input and process states

Required fields are pid, arrival, burst and priority. Optional ioAfter/ioDuration describe one block after that many CPU milliseconds have been consumed. Both zero means no block; otherwise require 0 < ioAfter < burst and a positive duration. The six-process CSV/JSON pair demonstrates fractional arrivals, priorities and blocking.

Process limits: 100 processes; arrival 0–1000 ms; CPU burst greater than zero and at most 100 ms; base priority 0–99. Configured time values are at most 1000 ms. PID uses letters, digits, underscore or hyphen; IDLE and CS are reserved chart labels. Process imports stay inside the project's data directory. Unknown/duplicate fields, duplicate PIDs, malformed JSON/CSV and invalid values are rejected without partial replacement.

Transitions are NEW→READY on arrival; READY→RUNNING on dispatch; RUNNING→READY on preemption/quantum expiry; RUNNING→BLOCKED for the optional I/O; BLOCKED→READY on completion; RUNNING→TERMINATED when remaining CPU reaches zero. State history records timestamp, PID, previous/new state and reason. ParallelTask dependency IDs describe prerequisite tasks, and file usernames describe owners; their complete cross-manager behavior is still planned.

## Accounting and output

Per-process results contain arrival/burst, first start, completion, turnaround, READY waiting, response, dispatch count, preemption count and current/final state. Turnaround is completion−arrival; response is first start−arrival. READY waiting excludes RUNNING and BLOCKED time and includes time waiting through dispatcher overhead. Unfinished start/completion/turnaround values display a dash rather than a fabricated finished result.

Aggregate results include useful CPU, idle and switch time; elapsed time; throughput; useful CPU utilization; completed count; averages; ready-queue length, maximum and time-weighted mean; dispatches and preemptions. Averages use completed processes only and the population is labelled. Process accounting stops when its workload completes, even if a retained M1 manager has later observation events. During a horizon-limited run, elapsed and utilization reflect the observed partial interval.

The CPU Gantt is built from executed intervals including IDLE and CS. The process timeline and its table expose transitions and blocking reasons. Export bundles include settings/seed/horizon, input, per-process results, metrics, state history, events and Gantt data.

## Shared event record

SimEvent retains sequence, timestamp, manager, eventType, entityId, action, previousState, newState, outcome, cost, message and correlationId. Sequence is the emitted-log order, separate from the pending queue's insertion sequence. Timestamp/cost are integer ticks internally and `timestamp_ms`/`cost_ms` in CSV. Text is CSV-quoted rather than altered. Scenario correlation is retained for related work and reset/replay remains reproducible.

## Decisions and evidence

| Decision | Reason | Status |
|---|---|---|
| Java/Swing and ordinary standard-library collections | Fits the existing code and can be explained without an external scheduling framework | Implemented; human review remains to be recorded |
| Integer tenths and controller-owned event queue | Exact fractional overhead and deterministic same-time rules | Implemented; queue/timing tests |
| Actual run results plus independent comparison copies | Prevents paint/refresh from changing simulation state | Implemented; snapshot/export tests |
| Cumulative READY aging with optional preemption | Makes priority improvement explicit and supports a controlled no-aging baseline | Implemented; aging and baseline cases |
| One simulated process I/O interval | Demonstrates blocking without claiming complete later-manager integration | Implemented; six-process and single-block cases |

See [worked expectations](../expected_results/m2_worked_solutions.md), `src/tests/`, [team task ownership](m2_team_tasks.md) and [review checklist](m2_review_checklist.md). Actual peer approval, contribution records, meeting times, remote CI and a reviewed release tag require team evidence.
