# Architecture notes (Milestone 1)

These notes separate the implemented M1 prototype from the design selected for M2 and later integration.
No scheduling, memory replacement, security, device, network or parallel algorithm is implemented by this document.

Related artifacts: [system context](diagrams/system_context.png), [component architecture](diagrams/component_architecture.png),
[shared data model](diagrams/shared_data_model.png), [requirements traceability](requirements_traceability.md),
and the [two-week sprint backlog](sprint_backlog.md). Each diagram has an editable `.drawio` file with the same base name.

## Layers and current implementation

| Layer (project doc section 3) | Current location and scope |
|---|---|
| Dashboard | `src/dashboard/`: navigation, shared manager workspaces, Scenario Builder, Testing Center, Results, Event Explorer, Overview, Gantt preview and demo network topology |
| Simulation controller | `engine.SimulationController`: shared clock/log, seeded random generator, run state, stop time and fixed-order manager stepping |
| Manager modules | `src/managers/`: seven classes extending `engine.BaseManager`, which implements `engine.Manager`; Security, Device, Network and Parallel remain demo stubs |
| Shared model | `src/model/`: the data records described below; several later-state representations are design only |
| Data and persistence | Process CSV, memory trace and file-script import/validation; state/event CSV export; Scenario Builder saves those three input types under `data/scenarios/` |
| Testing layer | `src/tests/`: TestRunner and engine/process/memory/file/baseline suites, invoked by the dashboard and GitHub Actions |

The controller owns simulation time and the shared event log. Managers own their state. The dashboard exposes
controls and snapshots through the common interface; the current FCFS results/Gantt preview also uses
ProcessManager-specific methods. The preview calculates future FCFS results without executing a scheduler.
Replacing those preview calculations with engine outputs is M2 work.

## Manager interface (appendix A)

The following signatures describe the current Java API. Its time arguments currently mean whole milliseconds.

```text
boolean configure(HashMap<String,String> config)   validate and apply settings atomically
boolean load(String filePath)                      import input; a rejected load keeps prior loaded data
void reset()                                       restore initial state while keeping loaded input
void step(int time)                                process the supplied prototype tick
void run(int stopTime)                             step from 0 through stopTime for an isolated manager run
String snapshot()                                  current summary as text
HashMap<String,String> metrics()                   measurements, with units in the key names
ArrayList<String> validate()                       errors, warnings or informational notes
String export(String format)                       current state table as CSV text
```

Dashboard helpers are `getName`, `getStatus`, `getPolicies`, `getConfigKeys`, `getConfigValue`,
`getTableHeaders` and `getTableRows`. The API is present across all seven managers, but a common signature does
not mean that every operation has its final behavior: the four demo managers reject file loading with an
explanation, and their `step()` methods do no simulation work.

For M2, retain these operation roles while migrating every time argument, model timestamp and event duration
to the agreed tick unit below. A controller queue will coordinate whole-system runs. Manager-level `run()` is
an isolated test helper and must not silently advance or bypass the shared controller during an integrated run.
Callbacks for scheduled completion and requests between managers are additions to this design, not current APIs.

## Shared event record (section 3.1)

`SimEvent` is the implemented audit record. `EventLog` stores records that have already been emitted; it is not
a queue of work waiting to happen.

| Field | Current type | Meaning |
|---|---|---|
| sequence | int | EventLog-assigned emission order |
| timestamp | int | Current simulated time in whole ms |
| manager | String | Process, Memory, File, Security, Device, Network or Parallel |
| eventType | String | Current examples: LOAD, CONFIG, ARRIVAL, REFERENCE and COMMAND; later types include DISPATCH, PREEMPT, PAGE_FAULT and DENIED |
| entityId | String | Process ID, reference number, path, user, device, packet or task ID |
| action | String | Attempted action |
| previousState / newState | String | State before and after the action |
| outcome | String | Current examples: OK, REJECTED and PENDING; later DENIED, FAILED and DROPPED |
| cost | int | Current duration/cost in whole ms |
| message | String | Human-readable explanation |
| correlationId | String | Current default is `SCN-1`; later assigned per scenario run and propagated to related work |

M2 will store event timestamp/cost as integer ticks and label exported/displayed units explicitly. Scheduling
sequence is separate from EventLog emission sequence: the former orders pending work, the latter records the
order in which observed actions occurred. The existing event fields remain the shared reporting contract.

## Shared data dictionary

This table describes fields present in the current source. Time-valued integer fields use whole ms in M1;
their M2 representation will use the tick unit below. IDs and state names are Strings unless noted otherwise.

| Record | Current fields and types | Relationship and ownership |
|---|---|---|
| SimProcess | pid; int arrival, burst, priority, inputOrder, remaining, startTime, completionTime; state | ProcessManager owns the process list; pid is unique within an imported workload; start/completion use -1 when unset |
| GanttSlice | label; int start, end | ProcessManager's FCFS preview produces slices; label identifies a pid, IDLE or CS; dashboard draws the interval |
| MemoryReference | int index, address, pageNumber; rawAddress, pid | MemoryManager owns ordered references; optional pid links a reference to a process; pageNumber is address divided by page size |
| FileCommand | command, path, text; int lineNumber | FileManager owns the ordered parsed script; path addresses a FileNode; text is the write/append payload |
| FileNode | name; boolean isDir; TreeMap<String,FileNode> children; content, owner, permissions; int createdTime, modifiedTime | FileManager owns the root tree; directory children define containment; file content and directory children are mutually exclusive; owner refers to a simulated username |
| SimUser | username, role, group, demoPassword; boolean loggedIn | SecurityManager owns demo users; owner/role/group relationships will drive later authorization; no real accounts or credentials |
| DeviceRequest | requestId, pid, deviceName, status; int arrival, serviceTime, cylinder | DeviceManager owns requests; pid identifies the requester; deviceName identifies a simulated device; cylinder is -1 for a non-disk request |
| Packet | packetId, source, destination, status; int size, priority, creationTime, ttl | NetworkManager owns demo packets; source/destination identify nodes; size is bytes in the planned network contract and ttl is a hop limit |
| ParallelTask | taskId, parentJob, state; int arrival, work, priority, assignedCore, completionTime; ArrayList<String> dependencies | ParallelManager owns demo tasks; parentJob groups tasks, dependency IDs refer to prerequisite tasks, assignedCore is -1 until assigned |
| SimEvent | See event schema above | All managers emit into one controller-owned EventLog |

Existing code represents demo devices as parallel arrays of names/types/states, and demo network links as
`String[][]` entries containing endpoints, cost, bandwidth and status. These are prototype representations,
not complete scheduling or routing models. The following records/relationships are planned; they need not
each become a separate Java class if another representation preserves the same contract.

| Planned concept | Required design fields and relationships | State owner / target |
|---|---|---|
| Frame and page-table entry | frame ID, resident page identity (pid plus page number), valid bit, load/access ordering, dirty bit if writes are modelled; page-table entry maps a process page to a frame or marks it nonresident | MemoryManager / M3 |
| Simulated device | device ID/type, AVAILABLE/BUSY/FAILED state, request queue, current request, service completion time; disk device also owns head position and direction | DeviceManager / M4 |
| Network node and link | Node ID and outgoing link IDs; link ID, endpoints, routing cost, bandwidth, propagation delay, UP/DOWN state, buffer/queue and transmission state | NetworkManager / M4 |
| Permission/resource record | Resource ID/type/owner and allowed operations or role bindings; request actor resolves to SimUser; file resources also use FileNode permissions | SecurityManager with the resource-owning manager / M4 |
| Open file and resource allocation | Handle/allocation ID, pid, resource ID, permitted mode, allocation/release state; indexes permit process cleanup without scanning unrelated state | File/Memory/Device/Network managers / integration |
| Parallel core and synchronization resource | core ID and running task; lock/semaphore ID, holder or count, and waiting task IDs; dependency/wait relationships support deadlock analysis | ParallelManager / later parallel milestone |
| Pending simulation event | due time in ticks, phase, insertion sequence, target manager, event type, entity/request ID, correlation ID and event payload | SimulationController / M2 foundation |

Planned invariants: IDs are unique within a scenario; references resolve before execution; every allocation has
one owning manager; a process/task cannot occupy two exclusive execution resources simultaneously; cleanup
releases all allocations indexed by its pid/taskId; reset restores both state and pending work. Load-time
validation of these cross-references is future integration work. The current individual importers do not
perform all of these checks.

## Simulation-time strategy

### Current M1 prototype

- `SimClock` stores an int and advances one whole millisecond per `tick()`.
- `SimulationController.step()` calls Process, Memory, File, Security, Device, Network and Parallel in a fixed
  order at the same time, then ticks the clock. It stops when the clock passes the configured stop time.
- The dashboard uses a Swing timer to animate these steps. Simulation outcomes do not depend on real-time waits.
- The controller owns a seeded Random. Reset restores the seed, clock, log and manager state; EngineTests checks replay.
- `SimClock.advance(int)` exists, but the prototype has no controller-owned future-event queue. The current
  integer-only settings cannot represent context-switch costs of 0.1 or 0.5 ms.

### Selected M2 design (not implemented yet)

**Time unit:** one integer tick represents **0.1 ms**. Parse time inputs as exact decimal milliseconds and
multiply by 10: 1 ms = 10 ticks, 0.5 ms = 5 ticks, and 0.1 ms = 1 tick. Require a nonnegative exact multiple
of 0.1 ms; reject finer precision with an explanation instead of rounding. Convert integer arrival/burst
values from current input files by the same factor. Display/export time values as ticks divided by 10 with
an explicit ms label. Counts, priorities, addresses, routing weights and sizes are not time values and are
not scaled. Keep arithmetic in integer ticks; widen integer storage if the supported horizon requires it.

**Future-event queue:** the controller owns pending work ordered lexicographically by `(dueTimeTicks, phase,
insertionSequence)`. Its deterministic phases at each timestamp are:

1. Finish scheduled CPU/service/transfer work, release resources and record completions or quantum expiry.
2. Admit external process/request arrivals at that time.
3. Append unfinished processes whose RR quantum expired after the arrivals have entered the ready queue.
4. Make scheduling/dispatch decisions and schedule their future completions.

Insertion sequence resolves ties within a phase; enqueue operations use stable manager/entity order. A quantum
expiry in phase 1 records the need to requeue without inserting that process ahead of phase-2 arrivals.
An event created at the current timestamp may run only in its current or a later phase; earlier-phase work
must be resolved by the defined handler contract rather than moving backward through time. Zero-duration
actions must not create an unbounded same-time event cycle.

Advance the shared clock to the next pending event time and process that timestamp's phases. A dashboard Step
will settle one event timestamp; Run repeats that operation. A manager models a duration by scheduling a
completion, never by independently jumping the shared clock over other managers' pending work. Stop at the
configured horizon after processing events due exactly there, or finish early when no work remains. Reset
clears the queue and insertion counter, restores the seed/state, and reconstructs initial events from inputs.

**Scheduling rules:** lower priority number means higher priority. Algorithm ties use earlier arrival, then
input order unless the policy defines a queue order. Charge a context switch only on a direct transition from
one process to a different process, not after idle. The aging rule and priority preemption choice are to be
recorded in M2 task S6 before that policy is implemented. Tests must cover fractional costs, simultaneous
events across managers, idle gaps, RR arrival/expiry ordering and deterministic reset/replay.

## Cross-manager flow (planned for milestones 3-4 and integration)

A process requests a memory reference, file operation, device service or packet send. The request carries a
pid, actor identity where required, resource/entity ID and correlation ID. Security checks file/device/network
access before the owning manager changes protected state. Accepted blocking work sets the process to BLOCKED;
the manager schedules a completion through the controller and that completion makes the process READY.
Denied requests emit a security outcome without modifying the protected resource. Process termination triggers
cleanup through each resource owner. These request/completion/cleanup contracts are planned extensions; the
M1 manager stubs do not implement cross-manager authorization or blocking.

## Architecture decisions

| ADR | Decision | Reason / consequence | Status and follow-through |
|---|---|---|---|
| ADR-01 | Java/Swing with model, engine, manager, dashboard and test packages | One JDK dependency and a common API allow separate manager ownership; manager-specific preview access remains temporary | Implemented M1 structure; Jude coordinates architectural review |
| ADR-02 | Central simulated time and seeded replay; 0.1 ms integer ticks for M2 | Represents required 0.1/0.5 ms costs exactly without floating-point drift; every time field/input/chart must migrate consistently | Selected design; current code is still whole-ms; Hamza implements S0a, Jonah reviews |
| ADR-03 | Controller-owned future-event queue, ordered by time/phase/sequence | Keeps overlapping manager work in chronological order and makes same-time rules explicit; EventLog remains audit storage | Selected design; not implemented; Jude implements S0b, Hamza reviews |
| ADR-04 | Manager-owned state with shared IDs, event schema and explicit request/completion contracts | Defines responsibility for validation, authorization, blocking and cleanup without sharing mutable manager internals | Model skeleton exists; later integration contracts and tests remain planned |

## Dashboard and UI inspiration

- Swing's system look and feel supplies familiar native controls without extra libraries.
- A top control bar, left-side tab list and bottom status bar expose time, run state, scenario, seed and event count.
- Every manager workspace contains inputs/settings, current-state table, visualization region and metrics/validation.
  Several visualization regions are explicitly labelled as future work; the network topology currently uses demo data.
- Scenario Builder edits process, memory and file inputs. Users/devices/network/failures are labelled future work.
- Testing Center runs the implemented suites. Results/Compare currently calculates FCFS preview values; other
  policies are labelled M2. These fulfill the M1 layout/prototype scope, not complete algorithm execution.
- Main controls have Alt shortcuts; Gantt blocks have text labels; invalid input gets a specific message.
- Visual polish, complete charts and integrated scenarios remain future work. A successful build/test run
  does not itself certify an interactive visual review of the GUI.