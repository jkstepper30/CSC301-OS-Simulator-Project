# Architecture notes (Milestone 1)

These notes describe what the code does. The system context/component diagram is kept separately in `docs/`.

## Layers

| Layer (project doc section 3) | Where it lives |
|---|---|
| Dashboard | `src/dashboard/` (`Dashboard`, `ManagerPanel`, `ScenarioBuilderPanel`, `TestingCenterPanel`, `ResultsPanel`, `EventExplorerPanel`, `OverviewPanel`, `GanttPanel`, `TopologyPanel`) |
| Simulation controller | `engine.SimulationController`: clock, run state, seed, stop time, steps the managers in a fixed order |
| Manager modules | `src/managers/`: each one extends `engine.BaseManager`, which implements `engine.Manager` |
| Shared model | `src/model/`: SimProcess, GanttSlice, MemoryReference, FileNode, FileCommand, SimUser, DeviceRequest, Packet, ParallelTask |
| Data and persistence | each manager's `load()` (CSV / text import + validation); `export("csv")`; `EventLog.exportCsv()`; the Scenario Builder saves to `data/scenarios/` |
| Testing layer | `src/tests/`: TestRunner + one test class per area, also run by the dashboard and GitHub Actions |

## Manager interface (appendix A)

```
boolean configure(HashMap<String,String> config)   validate + apply settings (all or nothing)
boolean load(String filePath)                      import input; on error, nothing changes
void reset()                                       back to the known start state (keeps the loaded input)
void step(int time)                                advance one tick, may log events
void run(int stopTime)                             step from 0 to stopTime on its own (manager-level test)
String snapshot()                                  current state as text
HashMap<String,String> metrics()                   measurements, units in the key name
ArrayList<String> validate()                       "ERROR: ..." / "WARNING: ..." lines
String export(String format)                       csv text of the manager's state table
```

Extra methods the dashboard uses: `getName`, `getStatus`, `getPolicies`, `getConfigKeys`, `getConfigValue`,
`getTableHeaders`, `getTableRows`.

## Shared event record (section 3.1)

Every manager logs events with `SimEvent`, which has these fields:

| Field | Meaning |
|---|---|
| sequence | order the event was logged in (set by EventLog) |
| timestamp | simulated time in ms |
| manager | Process, Memory, File, Security, Device, Network or Parallel |
| eventType | e.g. LOAD, CONFIG, ARRIVAL, REFERENCE, COMMAND (more get added each milestone: DISPATCH, PREEMPT, PAGE_FAULT, DENIED, ...) |
| entityId | pid, ref number, path, user, device, packet or task id |
| action | what was attempted |
| previousState / newState | state before and after |
| outcome | OK, REJECTED, PENDING, later DENIED / FAILED / DROPPED ... |
| cost | duration or cost in ms |
| message | readable explanation |
| correlationId | scenario id (`SCN-1`) so one scenario can be traced across managers |

## Simulation-time strategy

- **Discrete-event with a fixed tick:** one shared `SimClock`, 1 tick = 1 simulated ms. The controller calls
  `step(time)` on every manager, then advances the clock. There is no real-time waiting. The dashboard's Run button
  uses a Swing timer only to animate the steps.
- **Deterministic ordering:** managers are always stepped in the same order, and every event gets a sequence number,
  so events at the same timestamp always come out in the same order. The parallel component will step cores
  0, 1, 2, ... in order for the same reason.
- **Seed:** the controller owns one `Random` seeded from the dashboard. Anything random must use
  `controller.getRandom()` (never `Math.random()`). Reset re-seeds it, so the same seed replays exactly.
  This is tested in `EngineTests`.
- **Costs:** context switch, page fault latency, file operation latency, device service time and network delay are
  all counted in ticks. `SimClock.advance()` handles jumps.
- **Same-time rules:** completions are handled before arrivals and before new decisions at the same time. In RR,
  arrivals at time t go into the queue before a process whose quantum expired at time t.
- **Stop condition:** run stops when the clock passes the stop time. Later milestones will also stop early when
  every manager reports that it is done.

## Cross-manager flow (planned for milestones 3-4 and integration)

A process asks a manager for something (memory reference, file op, device request, packet). Security checks file,
device and network requests first. The process is set to BLOCKED until the completion event, then goes back to READY.
When a process terminates, its memory, open files, device requests and network resources are released.
Every step is logged with the same correlation id.

## Dashboard and UI inspiration

- **Look:** we wanted the simulator to feel like a native Windows desktop utility, since it's an operating-system
  tool. It uses Java Swing's built-in system look and feel, so buttons, tables and dialogs match the operating system
  it's running on, with no extra libraries.
- **Layout:** modelled on Windows system tools. A toolbar of simulation controls runs across the top, a tab list down
  the left side holds one tab per manager plus the tools (scenario builder, testing center, results, event explorer),
  and a status bar along the bottom shows time, run state, scenario, seed and event count.
- **Every manager tab uses the same layout:** inputs and settings at the top, a current-state table, a visualization
  area, and metrics and validation messages. Users learn it once and it works for all seven.
- **Accessibility basics:** Alt-key shortcuts on the main controls; Gantt blocks are labelled with text, so nothing
  relies on color alone; invalid input gets a specific message and changes nothing.
- **Visual polish** (custom styling, icons, more charts) is planned for a later milestone, once the managers work.

