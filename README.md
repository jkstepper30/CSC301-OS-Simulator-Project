# Group 6 OS Simulator

CSC 301, Operating Systems I, Hampton University. This Java desktop simulator runs six operating-system managers and a parallel-computing workspace on one discrete-event clock. A process can request a page, read a file, wait for disk or network service, or start a parallel job. The event log records what happens to each caller.

## Start from the extracted source folder

Install a JDK with `java` and `javac` on PATH. Java 17 and 21 are the supported versions. The dashboard uses Swing and Java2D from the JDK. The build uses the launch scripts and does not download application dependencies. Extract the entire source ZIP to a writable folder. Open the folder that contains `sim.bat`, `sim.sh`, `src` and `data`.

| Task | Windows PowerShell | macOS or Linux |
|---|---|---|
| Check installed JDK | `java -version` and `javac -version` | `java -version` and `javac -version` |
| Open the dashboard | `.\sim.bat` | `sh sim.sh` |
| Build only | `.\sim.bat build` | `sh sim.sh build` |
| Run the tests | `.\sim.bat test` | `sh sim.sh test` |
| Run the integrated case and export it | `.\sim.bat demo` | `sh sim.sh demo` |

On Windows, double-clicking `sim.bat` also starts the dashboard. For the Windows verification helper, run `.\src\verify-windows.cmd`. The ordinary test command exits with a nonzero status if a test fails. After a build, run `java -cp out tools/FinalExperiments.java` to reproduce the final experiment set. Its default output directory is `exports/final-experiments/`. The reference measurements are in `expected_results/final/measurements.csv`.

## A first run

1. In the upper command bar choose **Load scenario → Load M4 Integration**. The preset uses seed 42, FCFS and a 1000 ms horizon. The left rail changes to **Process Manager**.
2. Choose **Run settings → Animation speed → Fast → OK**. **Step** settles one event timestamp. **Run** continues until the workload finishes or the horizon is reached. The bottom status bar shows simulated time.
3. At **27.8 ms**, open **Event Explorer** in the left rail. Choose **Network** in the Manager list, enter **AB** beside **Search events**, then click **Filter**. AB goes down at 1.5 ms and recovers at 4.5 ms. **Clear Filter** restores the full history.
4. Choose **Security Manager → Audit log**. Set severity to **WARNING** and click **Filter**. The denied guest file write completes at 7.2 ms. Under **File Manager → Operation history**, the authorized read at 26.8 ms still returns `Hello`.
5. Click **Export run** in the top command bar and dismiss the confirmation. Open `exports/current/events.csv` from the source folder. The final rows record process termination and frame reclamation at 27.8 ms. To retain more than one export, copy this run directory before exporting again.

## Inputs and comparisons

Use a fresh dashboard window for an independent experiment. In a manager, enter its relative path in **File to import** and click **Validate and load**. Change policy or settings and click **Apply settings and reset** before running. Covered examples include:

| Example | File | What to inspect |
|---|---|---|
| CPU scheduling | `data/samples/processes_six_io.csv` | FCFS vs RR in **Results / Compare**. Set quantum to 1 ms and contextSwitch to 0 for the presentation comparison. |
| Paging | `data/m3/trace.txt` | Use trace mode, 256-byte pages, 3 frames. Compare FIFO, LRU and Optimal on the same twelve references. |
| Files | `data/m3/fs_script.txt` | Script mode. Operation history records 15 successes and 2 intentional errors. |
| Users and permissions | `data/m4/security.json` | Demo users and roles. Login and authorization decisions appear in the audit. These are classroom identities. |
| Devices and network | `data/m4/devices.json`, `data/m4/network.json` | Device or Network fixture mode. Inspect disk movement, queued requests, route history and link status. |
| Parallel computing | `data/m4/parallel_tasks.csv` | Standalone mode. Compare global vs static assignment at 1, 2 and 4 cores. |
| Full scenario | `data/final/integrated_scenario.json` | In **Scenario Builder**, use **Open scenario**. Applied inputs and settings restart at zero. |

The dashboard accepts process CSV or JSON, address traces, command scripts, JSON device/network/security inputs and CSV task graphs. **Scenario Builder → Save applied scenario** stores a portable `.scenario` file with the applied data. Edited text or cells must be validated and applied before saving. **Testing Center → Suite → Run tests** uses the same test runner as the scripts. **Export test evidence** writes `exports/test_results.csv`.

## Where to find the work

- `src/engine/` owns the clock, queue, event records, controller and scenario format. `src/model/` contains shared data records.
- `src/managers/` implements the six managers and parallel tasks. `src/dashboard/` contains the Swing workspaces, charts, comparison views and exporters.
- `src/tests/`, `data/` and `expected_results/` contain executable checks, inputs and independent expectations. `.github/workflows/tests.yml` builds, runs tests and exports an integrated run on Windows and Ubuntu with Java 17 and 21.
- See the **Technical Design Document** for the architecture and the **User Guide** for operating instructions. Appendix A of the **Final Project Report** contains the submitted Sourced Tools and research entries from Milestones 1–4.

## Build and release evidence

The repository is public. The [M4 release](https://github.com/jkstepper30/CSC301-OS-Simulator-Project/releases/tag/milestone-4) points to `30d9e0fbb153e4d8bcd59b11b9688abc41b815d9`. [M4 peer review](https://github.com/jkstepper30/CSC301-OS-Simulator-Project/pull/3) · [Java 17 CI](https://github.com/jkstepper30/CSC301-OS-Simulator-Project/actions/runs/45758362355/job/139702243872) · [Java 21 CI](https://github.com/jkstepper30/CSC301-OS-Simulator-Project/actions/runs/45758362355/job/139702243651).

The local final candidate builds on `eac34ff9f1c8a9da64defc6276d1622cdebbf3e2` and includes subsequent local changes. The [base commit](https://github.com/jkstepper30/CSC301-OS-Simulator-Project/commit/eac34ff9f1c8a9da64defc6276d1622cdebbf3e2) passed [Java 17 CI](https://github.com/jkstepper30/CSC301-OS-Simulator-Project/actions/runs/45758477210/job/139702620921) and [Java 21 CI](https://github.com/jkstepper30/CSC301-OS-Simulator-Project/actions/runs/45758477210/job/139702620596). Those hosted runs belong to that commit. Use the source archive to run the local candidate independently. The final tag and its hosted run links are pending team review and publication. The M4 release and its hosted test results can be opened without signing in.

Fresh Windows extractions passed **723/723** checks on both Temurin JDK 17.0.21.1 and 21.0.10. Both reproduced the **27.8 ms** integrated run and every row in the experiment reference. See `expected_results/final/fresh-verification.txt`. After extraction, read `expected_results/final/test-output.txt` and `expected_results/final/sample-export/` for the local suite and exported event log, configuration, CPU Gantt PNG, and run summary. The two Windows records under `expected_results/final/historical-ci/` preserve the base commit’s 717/717 Java 17 and 21 runs for offline inspection.

## Scope and license notes

All CPU bursts, file contents, identities, packets, faults and latencies are simulated. Times are recorded in 0.1 ms units. The parallel model schedules tasks on virtual cores. Optimal replacement requires a known future reference trace. The file tree and security audit last for the current run. Dashboard exports retain the evidence across runs. For long logs, Event Explorer displays the latest 2,000 matching records and the complete run log stays available in CSV.

The project is Group 6 coursework. The source distribution has no separate reuse license. A JDK is installed separately under its provider’s license. `actions/checkout`, `actions/setup-java` and `actions/upload-artifact` are referenced by CI under their respective licenses. The accompanying project report identifies sources, tools and contributions by milestone.
