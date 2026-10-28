# Requirements traceability matrix

M2 verification: the requirement/owner/component/planned-test rows below retain the agreed project scope. Current Process Manager evidence is in `src/tests/`, [worked M2 cases](../expected_results/m2_worked_solutions.md) and [the review checklist](m2_review_checklist.md). A planned test is not an assertion that a future manager feature is implemented.

Requirement summaries map the full project scope to an owner, design component, and planned test, as required for M1. OS Simulator Project.docx and Milestone 1 Requirements.txt define the complete criteria. Planned tests do not indicate completed implementation. Zay is Za’Vion Lombre.

This table matches the 59 rows in Section 2 of the separately submitted M1 report. Requirement text is summarized, not quoted verbatim from the project brief.

| Requirement | Owner | Design component | Planned test |
|---|---|---|---|
| Process manager must support FCFS scheduling | Hamza | ProcessManager | Run FCFS baseline and compare expected order and metrics |
| Process manager must support SJF scheduling | Hamza | ProcessManager | Run SJF workload and verify process order and waiting time |
| Process manager must support SRTF scheduling | Hamza | ProcessManager | Test preemption and verify Gantt chart/results |
| Process manager must support Round Robin | Hamza | ProcessManager | Test different quantum values and verify process order |
| Process manager must support Priority scheduling with aging | Hamza | ProcessManager | Test priority ordering and aging behavior |
| Processes must use NEW, READY, RUNNING, BLOCKED, and TERMINATED states | Hamza | ProcessManager / simulation events | Verify state changes during process execution |
| Process scheduling must record CPU and process metrics | Hamza | ProcessManager / ResultsPanel | Compare calculated metrics with expected results |
| Memory manager must support FIFO page replacement | Hamza | MemoryManager | Run baseline memory trace and compare page faults/hits |
| Memory manager must support LRU page replacement | Hamza | MemoryManager | Run baseline memory trace and verify replacement results |
| Memory manager must track page faults, hits, evictions, and access cost | Hamza | MemoryManager | Compare memory metrics against expected results |
| File manager must support required file commands | Makaila | FileManager / FileNode | Run baseline file script and verify command results |
| File system must validate paths and prevent invalid operations | Makaila | FileManager | Test missing paths, duplicate files, invalid deletes, and invalid paths |
| Security manager must support users, roles, and permissions | Makaila | SecurityManager / SimUser | Test authorized and unauthorized actions |
| Security actions must be logged | Makaila | SecurityManager / EventLog | Verify security events appear in the audit log |
| Device manager must support device scheduling policies | Juvan | DeviceManager | Test FCFS, SSTF, SCAN/C-SCAN behavior |
| Device manager must track device requests and states | Juvan | DeviceManager / DeviceRequest | Verify request queues and device state changes |
| Network manager must support multiple nodes and routing | Juvan | NetworkManager / Packet | Test packet movement between network nodes |
| Network manager must support network scheduling/queue policies | Juvan | NetworkManager | Compare FIFO and second supported policy |
| Network manager must handle bandwidth, delay, buffers, drops, and failures | Juvan | NetworkManager | Run boundary and failure/recovery tests |
| Parallel computing must support configurable simulated cores | Hamza / Juvan | ParallelManager | Run scenarios with 1, 2, and 4 cores |
| Parallel tasks must support dependencies | Hamza / Juvan | ParallelManager / ParallelTask | Verify dependent tasks do not start before prerequisites finish |
| Simulator must use a shared simulation clock | Hamza | SimulationController / SimClock | Verify managers use the same simulation time |
| Simulation must produce deterministic results | Zay | SimulationController / EventLog | Run the same scenario twice and compare event logs |
| Same-time events must follow deterministic ordering | Zay | SimulationController / EventLog | Test events occurring at the same simulation time |
| Managers must use documented interfaces | Jude | Manager / BaseManager | Verify each manager implements required API functions |
| Dashboard must provide navigation and manager workspaces | Jonah | Dashboard / ManagerPanel | Test navigation between dashboard sections |
| Dashboard must include a scenario builder | Jonah | ScenarioBuilderPanel | Create and validate a scenario |
| Dashboard must include a testing center | Jonah | TestingCenterPanel | Run automated tests through the dashboard |
| Dashboard must display simulation results | Jonah | ResultsPanel / GanttPanel | Run a scenario and verify results are displayed |
| Dashboard must provide event exploration | Jonah | EventExplorerPanel | Filter and view simulation events |
| System must support automated testing | Zay | TestRunner / test classes | Run complete automated test suite |
| Baseline process, memory, and file inputs must have expected results | Zay | data/ / expected_results/ | Compare actual results against baseline expected results |
| Invalid inputs must not change system state | Zay | Manager validation/tests | Submit invalid inputs and verify state remains unchanged |
| Cross-manager integration must be tested | Zay | SimulationController / integration tests | Run scenarios involving multiple managers |
| Project must maintain documentation and user instructions | Zay | README / User Guide / Final Report | Review documentation for required setup and usage information |
| Project must use version control and code review workflow | Jude / Zay | GitHub repository/project workflow | Verify branches, pull requests, tests, and milestone tags |
| System must support export of simulation results | Jonah / Zay | Export functions / EventLog | Run export and verify generated results |
| System must detect and report important simulation errors | Zay | EventLog / manager validation | Test invalid configurations and failure conditions |
| Architecture must document shared models, controller responsibilities, complete event records, component diagrams, and deterministic time strategy. | Jude | Architecture; controller; shared model | Review required fields, relationships, controller functions, interfaces, diagrams, and timing conventions, including fractional costs. |
| Process scheduling must account for configurable context-switch costs and separately reported dispatcher overhead. | Hamza | ProcessManager; dispatcher | Verify nonzero and fractional switching costs, elapsed time, and separately reported overhead when running processes change. |
| Memory management must validate configurable paging inputs, translate addresses, and model page-fault delay with blocking and resumption. | Hamza | MemoryManager; ProcessManager | Check hexadecimal and decimal addresses, page calculations, configuration validation, and fault-driven blocked-to-ready timing. |
| File management must maintain in-memory hierarchy, required metadata, storage statistics, and simulated operation latency. | Makaila | FileNode; FileManager metrics | Verify root/node structure, ownership, permissions, timestamps, bytes, storage, outcome counts, and latency against scripted expectations. |
| Security must authorize protected manager actions, support session and permission changes, and provide required alerts and metrics. | Makaila | SecurityManager; authorization; audit | Check sessions, administrator grants/revocations, all protected managers, append-only audits, two alert rules, metrics, and false-alert analysis. |
| Devices must model required types, service completion, process blocking, failure recovery, and performance metrics. | Juvan | DeviceManager; completion events; metrics | Verify three device types, including disk, service timing, completion notifications, blocked processes, failures, recovery, and required metrics. |
| Networks must model required packet fields, TTL behavior, failure routing outcomes, and traffic and performance statistics. | Juvan | Packet; NetworkManager metrics | Validate packet fields, TTL expiry, rerouting or unreachable outcomes, and calculated traffic, delay, jitter, queue, and utilization metrics. |
| Parallel computing must support two required distribution policies, shared-memory contention, and modeled execution overhead. | Hamza | ParallelManager; scheduling; shared memory | Compare global queue and permitted second policy; verify contention, all overhead categories, and documented memory-model simplifications. |
| Parallel tasks must implement required synchronization, race correction, and deadlock detection without freezing the dashboard. | Hamza | Synchronization; race/deadlock scenarios | Test mutex plus semaphore/barrier, waiting and misuse, unsafe/corrected results, and identified deadlocked tasks/resources with responsive controls. |
| Parallel results must show execution state, correctness evidence, sequential comparisons, required performance metrics, and visualizations. | Hamza | Parallel results; metrics; dashboard | Check task/core states, deterministic correctness evidence, T1/Tp, speedup, efficiency, utilization, imbalance, and required parallel charts. |
| Integrated scenarios must connect all managers and parallel tasks through authorization, blocking, completion, recovery, and resource cleanup. | Jude | SimulationController; integrated scenario | Demonstrate scripted authentication, faults, allowed/denied files, device/network requests, failures, correlated statistics, cleanup, and tested parallel interactions. |
| Dashboard must provide required simulation and policy controls, batch experiments, complete scenario editing, testing feedback, and identical-input comparisons. | Jonah | Dashboard; scenario/testing/results panels | Exercise every specified control, policy, scenario asset, test-result display, comparison, reset, progress indicator, and result-retention behavior. |
| Dashboard must display required manager visualizations with keyboard access, consistent feedback, and accessible chart alternatives. | Jonah | Manager visuals; accessible dashboard | Check every required chart/tree/timeline/topology against data, including titles, units, labels, keyboard operation, and non-color alternatives. |
| Input and export assets must meet required formats, contents, sizes, source preservation, and normal/error/stress coverage. | Zay | Input validation; data; export assets | Audit source examples, field schemas, minimum counts, scenarios, CSV/JSON/text inputs, and configuration/log/CSV/image/report exports against the brief. |
| Tests must cover every algorithm and command plus required regression, stress, usability, integration, and release acceptance checks. | Zay | Test strategy; automated/acceptance suites | Audit normal/boundary coverage, six integration cases, failure tests, documented stress limits, two non-team users, and fresh setup. |
| Experiments must compare required policies and system loads using controlled inputs, reproducible settings, and complete statistical reporting. | Zay | Experiment assets; results analysis | Check every prescribed experiment and parameter sweep; verify raw results, units, repeated-trial statistics, and qualified interpretations. |
| Team governance must include a charter, responsibility matrix, weekly contributions, individual assessments, and architecture decisions. | Jude | Team records; charter; decision log | Verify required charter fields, named contributions, weekly records, architecture decisions, and each member's own assessments and explanations. |
| Project planning must include complete traceability, repository standards, test strategy, automated setup, risks, and an assigned two-week backlog. | Jude | Repository guidance; CI; planning docs | Review traceability, repository structure, coding/review standards, test strategy, automated setup, risk mitigation, backlog assignments, and acceptance criteria. |
| Submissions must contain required milestone evidence, technical/user documentation, reports, demonstrations, presentations, and individual reflections. | Jude | Submission packages; documentation; demo | Audit the brief's deliverable checklist, timing, evidence, full report coverage, demonstration sequence, presentation participation, and individual reflections. |
| Every submission must provide accurate, complete Sourced Tools disclosures and required attribution. | Zay | Sourced Tools section | Check actual sources, versions/dates, authorized purposes, contributions, student changes, verification, affected files, and required attribution/exceptions. |
| Simulator must protect host systems, use simulated resources, and retain student implementations of selectable, testable core algorithms. | Jude | Simulation boundary; manager algorithms | Review host/file/network/credential restrictions, algorithm provenance, and independent dashboard selection and testing of every required policy. |
