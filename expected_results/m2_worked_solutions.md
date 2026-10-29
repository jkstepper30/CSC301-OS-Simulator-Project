# Milestone 2 worked expectations

All displayed times are milliseconds. The engine stores tenths of a millisecond as integer ticks. These calculations define expected behavior independently of the implementation.

## Original four-process baseline

Retain [the original worked schedules](worked_solutions.md) and [the original per-process CSV](process_baseline_expected.csv). M2 tests execute FCFS, SJF, SRTF, RR q=4, and both Priority preemption choices against those values. Set context-switch cost to zero and agingStep to zero for the original plain-Priority oracle. Aging has separate tests.

## Six-process case with blocking

Input: `data/samples/processes_six_io.csv`, also represented by the equivalent JSON file. Use FCFS and zero switch cost.

A executes from 0 to 1, then blocks until 3 after consuming 1 of its 3 CPU ms. B arrives at 0.5 and runs from 1 to 3. C has been waiting since 1, so it runs from 3 to 4 before A, which rejoins the ready queue at 3. A then runs from 4 to 6; D, E and F follow in ready-queue order.

Gantt: A 0–1; B 1–3; C 3–4; A 4–6; D 6–7; E 7–7.5; F 7.5–9.

| PID | Start | Completion | Turnaround | Waiting | Response |
|---|---|---|---|---|---|
| A | 0 | 6 | 6 | 1 | 0 |
| B | 1 | 3 | 2.5 | 0.5 | 0.5 |
| C | 3 | 4 | 3 | 2 | 2 |
| D | 6 | 7 | 3 | 2 | 2 |
| E | 7 | 7.5 | 3 | 2.5 | 2.5 |
| F | 7.5 | 9 | 4 | 2.5 | 2.5 |

Turnaround = completion − arrival. Response = first dispatch − arrival. Waiting excludes CPU execution and blocked time: A waits 6 − 0 − 3 − 2 = 1 ms. Total useful CPU time is 9 ms; makespan 9 ms; utilization 100%; throughput 6/9 processes per ms. Mean waiting is 10.5/6 = 1.75 ms, turnaround 21.5/6 = 3.583333 ms, and response 9.5/6 = 1.583333 ms.

## Timing and ordering cases

- RR arrival/quantum tie: A(0,4), B(2,1), q=2, cs=0 gives A 0–2, B 2–3, A 3–5. The arrival joins before A's requeue.
- Fractional case: A(0,0.3), B(0.1,0.2), FCFS and cs=0.1 gives A 0–0.3, CS 0.3–0.4, B 0.4–0.6. There are no rounding ticks.
- Idle case with cs=0.5: A 0–3, IDLE 3–6, B 6–8, CS 8–8.5, C 8.5–12.5. Dispatch after idle has no switch charge.
- Arrival during switching: A(0,1), B(0,4), C(1.2,0.5), SRTF and cs=0.5 gives A 0–1, CS 1–1.5, C 1.5–2, CS 2–2.5, B 2.5–6.5. Select the next process at the end of the dispatch overhead using the then-ready set.
- Single-process blocking: A needs 2 CPU ms, blocks for 3 after consuming 1; FCFS gives A 0–1, IDLE 1–4, A 4–5. Waiting is zero and turnaround is 5 ms.
- A 2.5 ms stop horizon truncates the original FCFS P1 segment at 2.5; P1 has 5.5 CPU ms remaining and no completed-process timestamp. A completion exactly at the stop time is included.

## Parameter comparisons

For original FCFS, three direct process replacements give makespan 26 + 3cs: 26, 26.3, 27.5 and 29 ms for cs=0,0.1,0.5,1. For RR at cs=0, P1 completes at 22,20,8,8 ms for q=2,4,8,16 respectively. The tests check these independent points and conservation of useful/idle/switch time across additional reproducible workloads.

The aging case has LOW(0,2,5) and HIGH(0,12,0). Without aging, LOW first runs at 12 ms. With enabled preemptive aging, verify LOW gains priority and starts earlier, and explain the exact aging rule in the architecture notes. This finite example demonstrates relief of a long wait, not a proof about every possible infinite arrival stream.
