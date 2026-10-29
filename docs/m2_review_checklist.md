# Milestone 2 review checklist

Record source commit, reviewer, date, JDK/OS and actual outcome beside each item when performed. An unchecked item is not evidence of completion.

## Local development verification - October 27, 2026

Codex performed these development checks on Windows with Eclipse Temurin 21.0.10. They do not represent a teammate review or a remote GitHub Actions run. The working changes are uncommitted on branch `jonah`, based on `3023734845b58c3601f82b57babdb7bb686a13fc`. The source hashes in [local source manifest](evidence/m2_local_source_sha256.csv) identify the checked Java files; record the actual new commit when the team commits and reviews them.

- A fresh source-only folder built and passed all 231 automated checks. See [console output](evidence/m2_local_tests.txt). The copy excluded `.git`, compiled output and milestone report files.
- `javac --release 17` compiled successfully. This checks Java 17 source/API compatibility; the local runtime was JDK 21. The configured GitHub matrix must still run on actual JDK 17 and 21 after push.
- Native Swing checks exercised baseline loading, Step, Run, Pause, Reset, the six-process builder, Testing Center, actual results, A/B comparison and exports. Testing Center reported 231 passed and 0 failed. These checks covered the listed interactions, not every possible manual sequence below.
- The four-process FCFS baseline completed at 26 ms. The six-process FCFS CPU schedule completed at 9 ms, including A blocking at 1 ms and becoming ready at 3 ms. Its exported results and Gantt intervals matched the displayed values and the worked example.
- Independent comparisons preserved the live scenario's clock and log. The final comparison layout exposes both result tables beneath the Gantt charts. Exported bundles contain settings, inputs, events, results, metrics, states and Gantt intervals.

### Captured desktop evidence

All captures are from the local Java Swing application with seed 42, stop time 30 ms, quantum 4 ms, context-switch cost 0 ms, aging interval 5 ms, aging step 1 and preemptive Priority enabled. FCFS and RR do not use the aging settings. These are development screenshots; the team should reproduce selected views against its reviewed commit and add its own names/dates.

| Image | Input and result |
|---|---|
| [Overview](screenshots/m2/overview.png) | Original four-process baseline; FCFS complete at 26 ms. |
| [Process Manager](screenshots/m2/process_manager.png) | Baseline processes terminated; executed FCFS Gantt intervals displayed. |
| [Scenario Builder](screenshots/m2/scenario_builder.png) | Six-process example staged in the editor, including fractional arrivals and A's I/O fields; captured before applying it. |
| [Actual results](screenshots/m2/results_six_process.png) | Applied six-process FCFS results; CPU work ends at 9 ms. Shared clock is paused at 10 ms because retained parser observations also use the queue. |
| [Testing Center](screenshots/m2/testing_center.png) | All 231 checks pass from the dashboard, with expected/actual columns. |
| [Event Explorer](screenshots/m2/event_explorer.png) | Six-process execution includes RUNNING-to-BLOCKED and BLOCKED-to-READY events, alongside clearly labelled parser observations. |
| [Comparison](screenshots/m2/comparison.png) | Final layout compares baseline FCFS and RR with q=4; both finish at 26 ms and the live run remains stopped at 0 ms. |
| [State timeline](screenshots/m2/state_timeline.png) | Baseline comparison shows labelled process states and a metric chart; horizontal scrolling exposes the rest of the state chart. |

## Build and automated checks

- [ ] Extract a clean source package or clone the reviewed branch on a teammate's machine.
- [ ] Follow README with JDK 17 or newer; run `sim.bat test` on Windows or `sh sim.sh test` on Mac/Linux.
- [ ] Confirm all automated tests pass and attach the exact console output and commit.
- [ ] After the user's push, verify the M2 GitHub Actions matrix passes. A historical M1 run is insufficient.
- [ ] Review the scheduling decisions and tests in a peer-reviewed PR; record reviewer and outcome.

## Interactive demonstration

- [ ] Load the four-process baseline and run each required policy; compare selected results with `expected_results/process_baseline_expected.csv` using the documented settings.
- [ ] Load `data/samples/processes_six_io.csv`; show fractional inputs and an actual BLOCKED-to-READY transition.
- [ ] Show the equivalent JSON input. Reject invalid input without losing the previous valid scenario.
- [ ] Exercise Run, Pause, Step, Reset, seed, speed and fractional stop time. Step settles the next event timestamp; animation delay does not alter simulated timing.
- [ ] Show idle and context-switch Gantt segments and process-state history.
- [ ] Run the Testing Center and inspect expected/actual results and diagnostics.
- [ ] Run A/B comparison on the same inputs/settings/horizon. Confirm it does not advance the live scenario or overwrite its event log.
- [ ] Export and reopen results, settings, chart data and event CSV files; confirm millisecond units and matching values.
- [ ] Capture readable evidence for every major dashboard area and identify the source commit.

## Documentation and release

- [ ] Enter the team's regular meeting time, actual sprint dates and availability.
- [ ] Record each actual contribution, review, blocker and decision; update risks.
- [ ] Each owner checks their traceability rows and technical explanations.
- [ ] Correct the old M1 API count, missing load operation, Swing/web wording and baseline filename in current descriptions.
- [ ] Complete every Sourced Tools entry with the actual version/date/purpose/contribution/modifications/verification/affected locations and required authorization details.
- [ ] Keep the progress report at 2–3 pages, with selected evidence and links to fuller repository records.
- [ ] Confirm instructor access and the approved tagged commit; create/push the tag only through the team's release process.
- [ ] Submit the milestone report separately from the source ZIP. Each person handles their individual assessment.
