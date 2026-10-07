# Baseline expected results - hand worked solutions

The machine-checked versions are the CSV/TXT files in this folder (the automated tests read those).
This file shows the working.

## Process baseline

Workload (from project doc 6.1): P1(0,8,3), P2(1,4,1), P3(2,9,4), P4(3,5,2) as (arrival, burst, priority).

Rules used for every algorithm:
- 1 time unit = 1 ms, context switch cost = 0 for this baseline
- lower priority number = higher priority
- ties: earlier arrival, then input order (P1 before P2 ...)
- completions are handled before new decisions at the same time
- RR: a process that arrives at time t joins the queue BEFORE a process whose quantum ran out at t
- Priority here is plain priority (no aging) - our aging rule gets added and documented in milestone 2

TAT = completion - arrival, WT = TAT - burst, RT = first start - arrival

### FCFS
Gantt: | P1 0-8 | P2 8-12 | P3 12-21 | P4 21-26 |
Average TAT 15.25, WT 8.75, RT 8.75

### SJF (non-preemptive)
At t=8 ready = P2(4), P3(9), P4(5) -> P2, then P4, then P3
Gantt: | P1 0-8 | P2 8-12 | P4 12-17 | P3 17-26 |
Average TAT 14.25, WT 7.75, RT 7.75

### SRTF (preemptive SJF)
- t=1 P2 (4) < P1 remaining 7 -> P2 preempts
- t=3 P4 (5) vs P2 remaining 2 -> P2 keeps going
- t=5 P2 done, ready P1 7, P3 9, P4 5 -> P4
- t=10 P4 done -> P1 (7), then P3 (9)
Gantt: | P1 0-1 | P2 1-5 | P4 5-10 | P1 10-17 | P3 17-26 |
Average TAT 13.00, WT 6.50, RT 4.25

### Round Robin q = 4
Ready queue (front -> rear) at each decision:
- t=0 [P1] run P1
- t=4 P2, P3, P4 arrived during P1's turn, P1 has 4 left -> [P2, P3, P4, P1] run P2
- t=8 P2 done -> [P3, P4, P1] run P3
- t=12 P3 has 5 left -> [P4, P1, P3] run P4
- t=16 P4 has 1 left -> [P1, P3, P4] run P1
- t=20 P1 done -> [P3, P4] run P3
- t=24 P3 has 1 left -> [P4, P3] run P4
- t=25 P4 done -> [P3] run P3, done at 26
Gantt: | P1 0-4 | P2 4-8 | P3 8-12 | P4 12-16 | P1 16-20 | P3 20-24 | P4 24-25 | P3 25-26 |
Average TAT 18.25, WT 11.75, RT 4.50

### Priority non-preemptive
At t=8 ready priorities P2 1, P4 2, P3 4 -> same order as SJF here
Gantt: | P1 0-8 | P2 8-12 | P4 12-17 | P3 17-26 |
Average TAT 14.25, WT 7.75, RT 7.75

### Priority preemptive
- t=1 P2 (1) beats P1 (3) -> preempt
- t=3 P4 (2) does not beat P2 (1)
- t=5 P2 done -> P4 (2), then P1 (3), then P3 (4)
Gantt: | P1 0-1 | P2 1-5 | P4 5-10 | P1 10-17 | P3 17-26 |
Average TAT 13.00, WT 6.50, RT 4.25

System for every algorithm: makespan 26 ms, no idle time, throughput 4/26 = 0.154 processes/ms, CPU utilization 100% (cs = 0).

---

## Memory baseline

Trace: data/baseline/trace_baseline.txt (10 references)
Page size 256 bytes (0x100), 3 frames, frames fill from frame 0 up, a new page goes into the evicted page's frame.
Page number = address // 256 -> page string: 0, 16, 0, 32, 0, 48, 16, 0, 32, 48

Frames column in the csv is frame0|frame1|frame2 AFTER that reference ("-" = empty).

| Policy | Hits | Faults | Evictions | Fault rate | Hit rate |
|---|---|---|---|---|---|
| FIFO | 5 | 5 | 2 | 50% | 50% |
| LRU  | 3 | 7 | 4 | 70% | 30% |

FIFO evictions: page 0 at ref 6, page 16 at ref 8.
LRU evictions: page 16 at ref 6, page 32 at ref 7, page 48 at ref 9, page 16 at ref 10.

Why LRU does worse here: page 0 is used a lot, so LRU always keeps it and keeps throwing out
whichever of 16/32/48 it needs next (4 pages cycling through 3 frames). FIFO happens to throw out
page 0 once and then keeps 16/32/48 around long enough to hit them. This is the kind of
"counterintuitive result" the project asks us to explain - LRU is not always better.

---

## File baseline

See `file_baseline_expected.txt` (line-by-line expected outcome, totals and final tree).
