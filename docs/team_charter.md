# Team charter

## Project and purpose

Group 6 will develop the CSC 301 operating-system simulator through four milestones and a final integrated release. The simulator will model process, memory, file, security, device and network management, plus parallel computing, using simulated resources and reproducible workloads. Milestone 1 establishes responsibilities, interfaces, a dashboard prototype and test baselines.

## Team roles

| Member | Role | Primary responsibility |
|---|---|---|
| Jude Killikelly | Project lead and integrator | Schedule, scope, interface coordination, integration, reviews and milestone packaging |
| Hamza Asadallah | Process and memory engineer | Simulation engine, scheduling, paging and parallel execution design |
| Makaila Williams | File and security engineer | File system, users, roles, permissions, authorization and audit behavior |
| Juvan Dadson | Device and network engineer | I/O queues, device policies, network topology, packets and failure recovery |
| Jonah Goodwine | Dashboard and visualization engineer | Navigation, configuration, scenario builder, results, charts and exports |
| Za’Vion Lombre (Zay) | Quality and documentation engineer | Test planning, expected results, traceability, documentation and release checks |

## Communication and meetings

The team communicates through an SMS group chat. Members use the chat to share progress, blockers, review requests and decisions. The meeting schedule is TBD. Jude will coordinate the schedule in the group chat. Technical decisions and assigned actions are recorded in repository documentation or issues so they remain available to everyone.

## Decisions and conflict procedure

The owner of an affected component proposes a change and explains its impact on interfaces, tests and schedule. The team discusses alternatives. If a conflict remains unresolved, the team defers to project manager Jude Killikelly for the final decision. Jude records the decision and any resulting changes to responsibilities or scope.

## Work and review expectations

Each member owns a technical contribution, writes or maintains relevant tests, participates in review, and prepares to explain the complete architecture. Work is tracked in the responsibility matrix and sprint backlog. Each pull request receives a review from another member and must pass automated checks before merging. Shared interfaces and time-unit changes are reviewed before dependent work is merged.

Members report blockers in the SMS chat and update their assigned work. Zay maintains the contribution-log format; each member supplies their actual completed work, blockers, reviews and next tasks weekly. Contributions are recorded from evidence, not planned assignments. Peer assessments are submitted individually. Jude coordinates the reviewed milestone tag and submission package.

## Completion and scope control

A task is complete when its acceptance criteria are met, relevant tests pass, another member reviews it, and affected documentation is updated. The team distinguishes runnable prototype behavior from planned later functionality. Changes that affect the shared API, schedule or milestone scope are coordinated through Jude and recorded in the architecture notes or backlog.
