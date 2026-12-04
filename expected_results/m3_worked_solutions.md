# Milestone 3 worked expectations

All times below are milliseconds; the engine stores integer 0.1 ms ticks. These calculations specify expected outcomes independently of the implementation. The input files and tables are retained so a teammate can check each step.

## Memory: original ten-reference baseline

Input: [trace_baseline.txt](../data/baseline/trace_baseline.txt). Use 256-byte pages, three frames, 0.1 ms access latency and 5 ms additional fault latency. Page number is integer address / 256. The page sequence is **0, 16, 0, 32, 0, 48, 16, 0, 32, 48**.

F means fault; H means hit. Each bracket lists frame 0, 1, 2 after completion; a dash is empty.

| Ref | Page | FIFO | LRU | Optimal |
|---|---:|---|---|---|
| 1 | 0 | F [0,-,-] | F [0,-,-] | F [0,-,-] |
| 2 | 16 | F [0,16,-] | F [0,16,-] | F [0,16,-] |
| 3 | 0 | H [0,16,-] | H [0,16,-] | H [0,16,-] |
| 4 | 32 | F [0,16,32] | F [0,16,32] | F [0,16,32] |
| 5 | 0 | H [0,16,32] | H [0,16,32] | H [0,16,32] |
| 6 | 48 | F [48,16,32] | F [0,48,32] | F [0,16,48] |
| 7 | 16 | H [48,16,32] | F [0,48,16] | H [0,16,48] |
| 8 | 0 | F [48,0,32] | H [0,48,16] | H [0,16,48] |
| 9 | 32 | H [48,0,32] | F [0,32,16] | F [32,16,48] |
| 10 | 48 | H [48,0,32] | F [0,32,48] | H [32,16,48] |

At reference 6, FIFO evicts page 0, the oldest installation; LRU evicts page 16, the least recently accessed; Optimal evicts page 32, whose next access is furthest away. At Optimal reference 9, pages 0 and 16 are never used again, so the lower frame index wins the tie.

A hit costs 0.1 ms. A fault costs 0.1 + 5 = 5.1 ms. References issue sequentially after the preceding completion, so this trace has no queue wait. Total service = 0.1 × references + 5 × faults; average access time = total service / references.

## Belady comparison and locality case

[trace.txt](../data/m3/trace.txt) mixes equivalent hexadecimal/decimal addresses for pages **1, 2, 3, 4, 1, 2, 5, 1, 2, 3, 4, 5**. Use the same 256-byte page size and latencies above. Inputs stay identical when changing policy or frame count.

| Trace | Policy | Frames | Hits | Faults | Evictions | Service ms | Mean access ms |
|---|---|---:|---:|---:|---:|---:|---:|
| Baseline, 10 refs | FIFO | 3 | 5 | 5 | 2 | 26 | 2.6 |
| Baseline, 10 refs | LRU | 3 | 3 | 7 | 4 | 36 | 3.6 |
| Baseline, 10 refs | Optimal | 3 | 5 | 5 | 2 | 26 | 2.6 |
| Belady, 12 refs | FIFO | 3 | 3 | 9 | 6 | 46.2 | 3.85 |
| Belady, 12 refs | LRU | 3 | 2 | 10 | 7 | 51.2 | 4.2667 |
| Belady, 12 refs | Optimal | 3 | 5 | 7 | 4 | 36.2 | 3.0167 |
| Belady, 12 refs | FIFO | 4 | 2 | 10 | 6 | 51.2 | 4.2667 |
| Belady, 12 refs | LRU | 4 | 4 | 8 | 4 | 41.2 | 3.4333 |
| Belady, 12 refs | Optimal | 4 | 6 | 6 | 2 | 31.2 | 2.6 |

Three-frame hit/fault sequences are FIFO **FFFFFFFHHFFH**, LRU **FFFFFFFHHFFF**, Optimal **FFFFHHFHHFFH**. Four-frame FIFO faults on references 1–4 and 7–12: ten faults instead of nine. This is Belady's anomaly. LRU and Optimal improve here when a frame is added; this small workload does not establish a universal ranking between FIFO and LRU.

The [machine-readable summary](m3_memory_expected.csv) contains these nine short cases. The [200-reference trace](../data/m3/trace_locality_stress.txt) repeats five-reference local bursts while five pages compete for three frames. Each 40-reference cycle follows page bursts 0, 1, 0, 2, 3, 1, 4, 0; the cycle repeats five times.

| Policy | References | Hits | Faults | Evictions | Service ms | Mean access ms |
|---|---:|---:|---:|---:|---:|---:|
| FIFO | 200 | 174 | 26 | 23 | 150 | 0.75 |
| LRU | 200 | 173 | 27 | 24 | 155 | 0.775 |
| Optimal | 200 | 184 | 16 | 13 | 100 | 0.5 |

Only the first reference of a five-reference burst can fault. FIFO has 6 faults in cycle one and 5 in each remaining cycle: 6 + 4(5) = 26. LRU has 7 + 4(5) = 27. Optimal faults at burst positions 1, 2, 4, 5, 7, 12, 13, 16, 20, 23, 24, 29, 31, 36, 37 and 40: 16 faults. Subtract three initial installations for eviction counts. Service remains 200(0.1) + 5(faults). This is a modest stress fixture; supported maximum sizes have not all been performance-tested.

## File case: 17 operations

Input: [fs_script.txt](../data/m3/fs_script.txt), mode=script, user=student, opLatency=1 ms, initially empty root. The append on line 4 contributes one leading space plus OS: three bytes. Text in this case is ASCII, so character and UTF-8 byte counts agree.

All commands queue at time zero and execute serially. Row n completes at n ms. Permission and path checks occur at completion before mutation; errors still consume their service interval.

| # | Command | Expected result | Stored bytes |
|---:|---|---|---:|
| 1 | mkdir /docs | Create directory | 0 |
| 2 | mkfile /docs/notes.txt | Create empty file | 0 |
| 3 | write /docs/notes.txt Hello | Write 5 bytes | 5 |
| 4 | append /docs/notes.txt [space]OS | Append 3 bytes; content Hello OS | 8 |
| 5 | cat /docs/notes.txt | Read Hello OS, 8 bytes | 8 |
| 6 | chmod /docs/notes.txt r--r--r-- | Make file read-only | 8 |
| 7 | append /docs/notes.txt ! | ERROR: permission denied; unchanged | 8 |
| 8 | cat /docs/notes.txt | Read the same 8 bytes | 8 |
| 9 | chmod /docs/notes.txt rw------- | Owner restores write permission | 8 |
| 10 | mkdir /docs/archive | Create empty directory | 8 |
| 11 | ls /docs | archive/ notes.txt | 8 |
| 12 | rmdir /docs | ERROR: directory is not empty; unchanged | 8 |
| 13 | rm /docs/notes.txt | Remove file and its 8 stored bytes | 0 |
| 14 | rmdir /docs/archive | Remove empty directory | 0 |
| 15 | ls /docs | Empty listing | 0 |
| 16 | rmdir /docs | Remove empty directory | 0 |
| 17 | ls / | Empty root listing | 0 |

Totals: **15 successes, 2 errors, 8 bytes written, 16 bytes read**, one file created/deleted, two directories created/deleted. Only the empty root remains; storage is zero. Total service is 17 ms. Mean request latency is (1 + ... + 17) / 17 = **9 ms**, because this metric includes queue waiting. The [expected CSV](m3_file_expected.csv) lists each outcome and storage value.

## Integrated process, memory and file timeline

Use [processes.csv](../data/m3/processes.csv) and [process_requests.txt](../data/m3/process_requests.txt). P1 arrives at 0 with 4 CPU ms as student; P2 arrives at 2 with 3.5 CPU ms as guest. Settings: FCFS, zero switch cost; memory mode=process, FIFO, 256-byte pages, three frames, access=0.1 and fault=2 ms; file mode=process with 1 ms operation latency; seed=42.

Request offsets in the script are **consumed CPU time**, not absolute clock time. Each caller blocks until its request completes, including hits and denied file operations.

| Caller and request | Issue time | Completion | Expected effect |
|---|---:|---:|---|
| P1 mkdir /docs | 0.5 | 1.5 | Create directory |
| P1 mkfile /docs/notes.txt | 2 | 3 | Create student-owned file |
| P2 memory page 1 | 2.5 | 4.6 | Fault; install page 1 |
| P1 write Hello | 3.5 | 4.5 | Store 5 bytes |
| P1 memory page 0 | 5 | 7.1 | Fault; install page 0 |
| P2 write intrude | 5.5 | 6.5 | Denied guest write; Hello remains |
| P2 cat /docs/notes.txt | 7 | 8 | Allowed read of 5 bytes |
| P1 memory page 0 | 7.6 | 7.7 | Hit |
| P1 cat /docs/notes.txt | 8.2 | 9.2 | Allowed read of 5 bytes |
| P2 memory page 0 | 8.7 | 8.8 | Hit on the shared global page |

The CPU order is:
P1 0–0.5; IDLE 0.5–1.5; P1 1.5–2; P2 2–2.5; IDLE 2.5–3; P1 3–3.5; IDLE 3.5–4.5; P1 4.5–5; P2 5–5.5; IDLE 5.5–6.5; P2 6.5–7; IDLE 7–7.1; P1 7.1–7.6; IDLE 7.6–7.7; P1 7.7–8.2; P2 8.2–8.7; IDLE 8.7–8.8; P2 8.8–10.3; P1 10.3–11.3.

| PID | First start | Completion | Turnaround | CPU | READY wait | Blocked | Response |
|---|---:|---:|---:|---:|---:|---:|---:|
| P1 | 0 | 11.3 | 11.3 | 4 | 1.1 | 6.2 | 0 |
| P2 | 2 | 10.3 | 8.3 | 3.5 | 0.6 | 4.2 | 0 |

P1 blocks for four file operations (4 ms) and two memory services (2.2 ms), then waits 9.2–10.3 before its last CPU segment. P2 blocks for two file operations (2 ms) and two memory services (2.2 ms); READY waiting is 4.6–5 plus 8–8.2 = 0.6 ms.

Checks:
- P1: 4 + 1.1 + 6.2 = 11.3 ms; P2: 3.5 + 0.6 + 4.2 = 8.3 ms turnaround.
- CPU: 7.5 useful + 3.8 idle + 0 overhead = 11.3 ms; useful utilization = 66.3717%; throughput = 2/11.3 = 0.1770 processes/ms.
- Mean turnaround = 9.8 ms; mean READY wait = 0.85 ms; mean response = 0.
- Memory: two faults, two hits, zero evictions; 2 × 2.1 + 2 × 0.1 = 4.4 ms service, mean access 1.1 ms; final frames [1,0,-].
- Files: five successes and one denial; 5 bytes written, 10 read, final content Hello.
- Ten requests cause ten RUNNING→BLOCKED and ten BLOCKED→READY transitions. All events use SCN-M3 integration-seed-42.

## Partial execution and queue checks

At stop=1 ms, P1 is blocked on mkdir with 3.5 CPU ms remaining and /docs is not created yet. At stop=4 ms, P2 remains blocked on its first fault and no memory reference has completed. Extending the horizon completes the original pending operations without duplicating them.

A separate two-process memory oracle issues the same page at 0.1 and 0.2 ms with access=0.1, fault=1. The first request completes at 1.2; the second starts then, observes a hit, and completes at 1.3. Its queue wait is 1 ms. Mean service is 0.6 ms, while mean access including queue wait is 1.1 ms.

MemoryTests, FileTests and IntegrationTests check these expectations, reset/replay, comparison isolation, invalid input and export preservation. Local full-suite verification on 2026-11-11 passed **504/504**, including BOM handling, comparison validation and literal file-payload spacing.
