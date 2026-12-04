# Milestone 4 worked solutions

Times below are simulated milliseconds. The clock advances in 0.1 ms ticks. Use the matching group in the Testing Center to check each calculation. The standalone policy examples start with fresh managers. The integrated scenario uses process-driven requests and has a different event history.

## Security

Load `data/m4/security.json`. Each account uses the public demonstration password `demo-` followed by its name. The administrator may change a role's grants. Students can read/write files, use devices, send packets and access memory. Guests start with file-read and memory access. File owner/other permission checks also apply to an allowed file operation.

Start signed out. Try three incorrect passwords for root, then sign in correctly and sign out. Sign in as guest. Check printer access and attempt to grant the guest role device access. Both attempts are denied. Sign in as root, grant guest device access, check one guest job, revoke access and check another guest job. The administrator sign-in also signs out the guest.

| Observation | Expected | Calculation |
|---|---:|---|
| Successful / failed logins | 3 / 3 | Successful root, guest, root. Three incorrect root attempts. |
| Allowed / denied operations | 1 / 3 | One use after grant. Initial use, unauthorized grant and use after revocation fail. |
| Policy changes / alerts | 2 / 4 | Grant and revoke. One alert for the third login failure and three for forbidden actions. |
| INFO / WARNING / HIGH | 8 / 6 / 4 | Three logins, two logouts, two changes, one allowed operation. Six failed/denied records. Four alerts. |
| Audit rows | 18 | 8 + 6 + 4. Each alert has its own row after its triggering event. |

For a file-state comparison, use the same three commands as student and guest on fresh trees: `mkfile /record`, `write /record hello`, `cat /record`. The student completes all three and reads `hello`. The guest receives two write denials and one missing-path error. The guest's tree remains empty. A missing file is an application error even when the role has read access.

Rule limitations matter when interpreting alert counts. A mistyped demonstration password can trigger the repeated-login rule. A permitted user making a harmful change is outside the forbidden-action rule. Failed attempts spread across accounts can stay below the login threshold. The audit is append-only during one run. Reset starts a new run with the baseline grants and an empty audit. Export the log before resetting to retain it.

## Device service

Use `data/m4/devices.json` in fixture mode. Four disk requests arrive together at cylinders 80, 40, 60 and 20. The head starts at 50, with one tick per cylinder and 1 ms of base service per request. For each row, disk time is 4 ms plus movement times 0.1 ms. All four arrivals occur at zero, so mean wait is the average of their service start times.

| Disk policy | Head path | Start times (ms) | Movement (cylinders) | Disk finish (ms) | Mean wait (ms) |
|---|---|---|---:|---:|---:|
| FCFS | 50, 80, 40, 60, 20 | 0, 4, 9, 12 | 130 | 17 | 6.25 |
| SSTF | 50, 40, 60, 80, 20 | 0, 2, 5, 8 | 110 | 15 | 3.75 |
| SCAN upward | 50, 60, 80, 199, 40, 20 | 0, 2, 5, 33.8 | 328 | 36.8 | 10.2 |

SCAN reaches the upper boundary at 199 on reversal. With just these four requests that boundary visit costs time. SSTF resolves the initial 40/60 tie by arrival order. The keyboard and printer retain FCFS under every disk policy.

At 1 ms the printer error fails active PR1 and queued PR2. PR3 arrives during the outage and fails. Recovery precedes PR4 at 2 ms, so PR4 completes at 3 ms. The keyboard cancels waiting K2 at 0.5 ms. K1 runs from 0 to 2, K3 from 2 to 2.5, and K4 from 3 to 3.5. Across the three devices the fixture should yield eight completions, three failures and one cancellation.

## Network service

Use `data/m4/network.json` in fixture mode. Each 100-byte hop takes 1 ms to transmit at 100 bytes/ms, plus 0.1 ms propagation. Breadth-first routing selects the earliest listed available shortest route. An active transmission occupies the link. Two further packets can wait in its buffer.

| Packet(s) | FIFO result | Reason |
|---|---|---|
| N1 | Delivered at 2.2 ms via A-B-D | Two hops starting at zero |
| N4 | BUFFER_FULL | N1 transmits while N2 and N3 fill AB's two waiting slots |
| N2, N3 | LINK_DOWN | AB goes down at 1.5 ms, clearing its active and waiting traffic |
| N5 | Delivered at 3.8 ms via A-C-D | Arrives at 1.6 ms during the AB outage |
| N6 | TTL | Its one-hop allowance runs out before it reaches D |
| N7 | UNREACHABLE | Both links from A are down at injection |
| N8 | Delivered at 7.2 ms via A-B-D | Arrives at 5 ms after link recovery |

Three of eight packets arrive (37.5%). All three delivery delays are 2.2 ms, giving 0 ms jitter. Delivered throughput over 7.2 ms is 300 / 7.2 = 41.667 bytes/ms. To isolate the effect of queue policy, the Network tests also send three 100-byte A-to-B packets at 0, 0.1 and 0.2 ms with priorities 5, 8 and 1. FIFO delivers P1, P2, P3 at 1.1, 2.1 and 3.1 ms. Lower-number-first priority delivers P1, P3, P2 at the same three times. The packet already transmitting finishes first under both policies.

## Parallel work

For `data/m4/parallel_tasks.csv`, use equal priorities and zero added overhead. A, B and C require 6, 4 and 2 ms. Join runs for 2 ms after all three finish. One core needs 14 ms. With at least two cores the best possible elapsed time is 8 ms because A and Join must finish in sequence. Speedup equals 14 divided by elapsed time. Efficiency is speedup divided by the number of cores. Idle time sums across cores and equals cores times elapsed time minus 14 core-ms of useful work.

| Assignment | Cores | Elapsed (ms) | Speedup | Efficiency | Idle (core-ms) |
|---|---:|---:|---:|---:|---:|
| Global queue | 1 | 14 | 1.00 | 100% | 0 |
| Global queue | 2 | 8 | 1.75 | 87.5% | 2 |
| Global queue | 4 | 8 | 1.75 | 43.75% | 18 |
| Static round robin | 1 | 14 | 1.00 | 100% | 0 |
| Static round robin | 2 | 10 | 1.40 | 70% | 6 |
| Static round robin | 4 | 8 | 1.75 | 43.75% | 18 |

On two statically assigned cores, A and C share a core and finish at 8 ms. Join then takes 2 ms. The global queue lets B and C finish on one core by 6 ms while A runs on the other. Join finishes at 8 ms. Delivered task throughput is four divided by elapsed time.

For the correctness cases, use two cores. In `parallel_race.csv`, both tasks read zero before either writes, so the counter ends at 1 after two intended increments at 1 ms. In `parallel_mutex.csv`, the second task waits for the first to unlock, reads 1, then writes 2 at 2 ms. In `parallel_deadlock.csv`, at 1 ms Left holds A and wants B while Right holds B and wants A. The wait cycle identifies both tasks and resources. This is a model of shared state and synchronization. It does not model cache coherence or NUMA latency.

## Integrated demonstration

Load the M4 integrated scenario with seed 42. Both processes in `data/m4/processes.csv` arrive at zero. Each timestamp in `data/m4/process_requests.txt` records CPU time already consumed by its caller. A blocked caller can therefore issue its next request much later on the shared simulation clock.

- Student signs in with a demonstration credential. P1's first 400-byte packet cannot finish the first 100-byte/ms link before AB fails at 1.5 ms. Expect a link-down drop and a ready transition for P1. A later shorter send can complete.
- P1 creates and writes `/docs/notes.txt`. P2's guest write and disk request are denied. The student's final read should still return `Hello`.
- Both P1 and P2 reference virtual page zero. In private address-space mode they own different pages, so both first accesses fault. Exit releases each owner's resident frames. The parallel MapA task also requests page zero in its own address space.
- P1 submits a disk transfer and job J1. MapA requests memory and creates `/parallel.txt`. MapB uses the disk and network. Both must finish before Join runs. Look for the corresponding blocked/ready events, job completion, and termination of both processes. Failure and denial must release a blocked caller.
- Save the initial scenario and reopen it, reset and run to completion. Compare the ordered event CSV, including timestamps and sequence numbers. A replay from the same inputs, settings and seed should be identical.

The recorded run ends at 27.8 ms. P1 needs 4 ms of CPU and P2 needs 3.5 ms. At zero switching cost their 7.5 ms of useful CPU leaves 27.8 - 7.5 = 20.3 ms idle on the process CPU. The parallel cores have their own utilization counters. P1's later A-C packet arrives at 14.1 ms, MapB's at 24.8 ms, and Join finishes at 25.3 ms.

## Final-month experiments and outstanding checks

| Week | Controlled comparisons | Evidence to retain |
|---|---|---|
| 9: CPU | Sweep RR quantum through 2, 4, 8 and 16 ms at fixed switching cost. Sweep switching cost through 0, 0.1, 0.5 and 1 ms at fixed quantum. Compare priority aging disabled/enabled on the same late-arrival workload and hand-trace SRTF on staggered arrivals. | Per-process response, turnaround and completion times, utilization, overhead, Gantt order and the lowest-priority job's wait |
| 9: memory and files | Compare FIFO/LRU on identical locality and stress traces at fixed frame counts. Repeat the same file script under allowed and denied principals on fresh trees. | Faults, evictions and latency, plus file contents, metadata and audit outcomes before and after denial |
| 10: devices and network | Run FCFS/SSTF/SCAN on identical requests. Repeat FIFO/priority network loads with and without congestion and link failure. | Head travel, mean queue wait, throughput, delay, delivery/drop counts, drop reasons and route changes |
| 10: parallel | Sweep global/static assignment at 1, 2 and 4 cores. Hold task dependencies fixed and vary one overhead setting at a time. Repeat unsafe and protected counter cases. | T1/Tp, efficiency, per-core idle and overhead, imbalance, throughput, counter values and wait cycles |
| 11: integrated and usability | Compare a light and a heavier all-manager workload. Increase arrivals or task count while keeping other settings fixed. Ask two non-team users to load a scenario, trace a failed request and export results. | Which queue builds first, blocked-time totals, latency and utilization, plus users' observed difficulties and fixes |
| 12: release | Reproduce the accepted scenario from a fresh checkout, rerun the complete suite, review open issues and verify the reviewed release on Java 17 and 21. | Exported results, CI run links, peer approval and final tag |

For each experiment retain the exact input or saved scenario, policies and costs, stop time, seed, run count, units and raw output. One deterministic fixture needs one measured run plus a replay to check repeatability. For varied workloads, pair policies on the same inputs and seeds. Report count, mean, minimum, maximum and standard deviation over independent trials. Identical replays test reproducibility and do not provide independent evidence of performance variation.

The acceptance checks still outstanding outside the model are a fresh external checkout, hosted CI and peer approval, non-team usability trials and a tagged release. The final evaluation should also characterize larger queues and dashboard rendering under load. Short failure fixtures establish exact outcomes at their tested sizes.
