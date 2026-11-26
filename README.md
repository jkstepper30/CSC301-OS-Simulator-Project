# Group 6 OS Simulator | Milestone 4
Six manager workspaces and Parallel Computing share a deterministic 0.1 ms clock. For architecture, worked examples and the final-month experiment plan, see [the submission report](M4-Submission.docx).

## Run the simulator

Extract the full build. From the project folder, use a JDK 17 or 21 with java and javac on PATH.

| Task | Windows | macOS or Linux |
|---|---|---|
| Dashboard | `sim.bat` | `sh sim.sh` |
| Automated tests | `sim.bat test` | `sh sim.sh test` |
| Integrated demo and CSV export | `sim.bat demo` | `sh sim.sh demo` |

Load the M4 integration scenario, step once, then run to completion. At 27.8 ms both processes have terminated. Check Security for two denials, Memory for three reclaimed frames, and Network for two deliveries and one drop. Scenario Builder saves applied inputs and reopens them at time zero. Independent fixtures are in `data/m4/`. [Test record](expected_results/m4_tests.txt) · [Recorded demo](docs/m4_dashboard_demo.mp4)

## Contribution and peer review

| Change | Author / reviewer | Review evidence                                                                   |
|---|---|-----------------------------------------------------------------------------------|
| Functional build and dashboard | Jonah / Jude | `11/25 peer-approved PR and local windows/mac testing`                            |
| Windows verification | Jude / Jonah | `11/25 peer-approved PR and local windows/mac testing` |


## Sourced tools

**T1 · Course materials.** CSC 301 project outline, Canvas M4 requirements, submitted M3 build and Dr. Williams’s November 18 feedback guided scope and expected evidence.

**T2 · GenAI.** From November 18–25, OpenAI ChatGPT assisted with tests, documentation, source discovery and packaging. Verification included worked traces and Java test runs. Student Modifications and review include Student changes to proposed ideas and rejected suggestions.

**T3 · Build and evidence.** Temurin 21.0.10+7 compiled the original Java 17 target. Java 17 and 21 were used for local regression checks. Git and GitHub Actions support release verification. Python, Pillow and FFmpeg supported the original demonstration and packaging.

### GenAI prompts


**G1 · Finding evidence for integration.**

> Professor recommended that we “Complete and integrate the Security, Device, Network, and Parallel Computing managers.” Find an introductory reading and a primary reference for authorization and I/O completion. Help me draw one timeline where a guest request is denied and one where an authorized caller blocks and wakes. Which manager owns each decision, and which state should I inspect before and after?

**G2 · Checking disk scheduling by hand.**

> For the M4 device requirement, find a walkthrough and a textbook explanation of FCFS, SSTF and SCAN. Start the disk at cylinder 50 with pending requests 40, 70 and 10, moving upward on cylinders 0–99. Show how to calculate movement until the last request completes. Where do SCAN and LOOK diverge, and what would change if a request arrived during service?

**G3 · Distinguishing network failures.**

> Find a source that explains packet lifetime and an introductory resource about bounded FIFO and priority queues. If a 400-byte packet enters a 100-byte/ms link at 0.1 ms and the link fails at 1.5 ms, which outcomes can we predict from arithmetic and which depend on our failure policy? Suggest separate inputs for buffer overflow, TTL expiration and an unreachable destination.

**G4 · Testing parallel correctness.**

> Professor wrote, “Add multicore scheduling, synchronization, race-condition, and deadlock demonstrations.” Find a textbook example I can use to learn the difference between a lost update and deadlock. Ask me to interleave two increments, repeat with a mutex, and draw a wait-for cycle for two locks. What should the simulator show while the dashboard remains responsive?

**G5 · Checking reclamation and replay.**

> The professor suggested private address spaces and frame reclamation if time allowed, and separately asked us to finish Scenario Builder save and reload. Help me design a fixture in which two processes use virtual page zero and only one exits. Which frames should survive? Which saved inputs and ordered events should agree after reopening, and which runtime state should restart?

**G6 · Learning Windows UI and Swing behavior.**

> Trying tot update UI to a Windows 11 Explorer-style dashboard. Find Microsoft guidance on type hierarchy and keyboard navigation, plus a forum iscussion and Java documentation on Swing responsiveness. How can I verify focus, readable headers and a usable Pause control at 100% and 125% scaling? Which observations need an actual Windows machine?

**G7 · Reproducing the build without a local compiler.**
## Sourced tools

**T1 · Course materials.** CSC 301 project outline, Canvas M4 requirements, submitted M3 build and Dr. Williams’s November 18 feedback guided scope and expected evidence.

**T2 · GenAI.** From November 18–25, OpenAI ChatGPT assisted with tests, documentation, source discovery and packaging. Verification included worked traces and Java test runs. Student Modifications and review include Student changes to proposed ideas and rejected suggestions.

**T3 · Build and evidence.** Temurin 21.0.10+7 compiled the original Java 17 target. Java 17 and 21 were used for local regression checks. Git and GitHub Actions support release verification. Python, Pillow and FFmpeg supported the original demonstration and packaging.

### GenAI prompts


**G1 · Finding evidence for integration.**

> Professor recommended that we “Complete and integrate the Security, Device, Network, and Parallel Computing managers.” Find an introductory reading and a primary reference for authorization and I/O completion. Help me draw one timeline where a guest request is denied and one where an authorized caller blocks and wakes. Which manager owns each decision, and which state should I inspect before and after?

**G2 · Checking disk scheduling by hand.**

> For the M4 device requirement, find a walkthrough and a textbook explanation of FCFS, SSTF and SCAN. Start the disk at cylinder 50 with pending requests 40, 70 and 10, moving upward on cylinders 0–99. Show how to calculate movement until the last request completes. Where do SCAN and LOOK diverge, and what would change if a request arrived during service?

**G3 · Distinguishing network failures.**

> Find a source that explains packet lifetime and an introductory resource about bounded FIFO and priority queues. If a 400-byte packet enters a 100-byte/ms link at 0.1 ms and the link fails at 1.5 ms, which outcomes can we predict from arithmetic and which depend on our failure policy? Suggest separate inputs for buffer overflow, TTL expiration and an unreachable destination.

**G4 · Testing parallel correctness.**

> Professor wrote, “Add multicore scheduling, synchronization, race-condition, and deadlock demonstrations.” Find a textbook example I can use to learn the difference between a lost update and deadlock. Ask me to interleave two increments, repeat with a mutex, and draw a wait-for cycle for two locks. What should the simulator show while the dashboard remains responsive?

**G5 · Checking reclamation and replay.**

> The professor suggested private address spaces and frame reclamation if time allowed, and separately asked us to finish Scenario Builder save and reload. Help me design a fixture in which two processes use virtual page zero and only one exits. Which frames should survive? Which saved inputs and ordered events should agree after reopening, and which runtime state should restart?

**G6 · Learning Windows UI and Swing behavior.**

> Trying tot update UI to a Windows 11 Explorer-style dashboard. Find Microsoft guidance on type hierarchy and keyboard navigation, plus a forum iscussion and Java documentation on Swing responsiveness. How can I verify focus, readable headers and a usable Pause control at 100% and 125% scaling? Which observations need an actual Windows machine?

**G7 · Reproducing the build without a local compiler.**

> The professor said, “The review environment did not include a Java compiler, so the test suite could not be rerun locally.” She recommended running GitHub Actions on Java 17 and 21 and keeping the successful links. Find GitHub documentation for a build matrix and artifacts. What evidence would let her inspect a run and identify its exact source revision?

## Literature and source review

ChatGPT helped find sources to review based on milestone 4 deliverables, and milestone 3 professor feedback. These sources helped inform implementation decisions and test cases.

**R1 · GeeksforGeeks.** This tutorial explains how FCFS follows arrival order and SSTF selects the nearest pending cylinder. DeviceTests.java and data/m4/devices.json. [Disk Scheduling Algorithms](https://www.geeksforgeeks.org/operating-systems/disk-scheduling-algorithms/)

**R2 · Stack Overflow contributors.** The answer follows a concrete freeze back to a sleep on Swing’s event thread. Dashboard.java and Testing Center.  [Why is my thread not working properly in Swing?](https://stackoverflow.com/questions/44086566/why-is-my-thread-not-working-properly-in-swing)

**R3 · Remzi H. Arpaci-Dusseau and Andrea C. Arpaci-Dusseau.** The chapter distinguishes failures of atomicity from deadlock and illustrates how inconsistent lock acquisition order can create a cycle. ParallelTests.java and the race, mutex and deadlock fixtures.  [Operating Systems: Three Easy Pieces — Common Concurrency Problems](https://pages.cs.wisc.edu/~remzi/OSTEP/threads-bugs.pdf)

**R4 · OWASP Cheat Sheet Series.** OWASP separates authentication from authorization and recommends checking access for each request. SecurityTests.java and IntegrationTests.java.  [Authorization Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html)

**R5 · Fred Baker, editor; RFC Editor.** The forwarding rules explain how TTL bounds a datagram’s lifetime and when an expired datagram is discarded. NetworkTests.java and data/m4/network.json. [RFC 1812 — Requirements for IP Version 4 Routers, §5.3.1](https://www.rfc-editor.org/rfc/rfc1812#section-5.3.1)

**R6 · Microsoft Learn.** Microsoft describes how size, weight and spacing establish hierarchy and identifies Segoe UI Variable as the Windows system font. WorkspaceTheme.java and OverviewPanel.java. [Typography in Windows](https://learn.microsoft.com/en-us/windows/apps/design/signature-experiences/typography)

**R7 · GitHub Docs.** A matrix expands configuration values into separate job combinations. .github/workflows/tests.yml and the peer-review record. [Running variations of jobs in a workflow](https://docs.github.com/en/actions/how-tos/write-workflows/choose-what-workflows-do/run-job-variations)

> The professor said, “The review environment did not include a Java compiler, so the test suite could not be rerun locally.” She recommended running GitHub Actions on Java 17 and 21 and keeping the successful links. Find GitHub documentation for a build matrix and artifacts. What evidence would let her inspect a run and identify its exact source revision?

## Literature and source review

ChatGPT helped find sources to review based on milestone 4 deliverables, and milestone 3 professor feedback. These sources helped inform implementation decisions and test cases.

**R1 · GeeksforGeeks.** This tutorial explains how FCFS follows arrival order and SSTF selects the nearest pending cylinder. DeviceTests.java and data/m4/devices.json. [Disk Scheduling Algorithms](https://www.geeksforgeeks.org/operating-systems/disk-scheduling-algorithms/)

**R2 · Stack Overflow contributors.** The answer follows a concrete freeze back to a sleep on Swing’s event thread. Dashboard.java and Testing Center.  [Why is my thread not working properly in Swing?](https://stackoverflow.com/questions/44086566/why-is-my-thread-not-working-properly-in-swing)

**R3 · Remzi H. Arpaci-Dusseau and Andrea C. Arpaci-Dusseau.** The chapter distinguishes failures of atomicity from deadlock and illustrates how inconsistent lock acquisition order can create a cycle. ParallelTests.java and the race, mutex and deadlock fixtures.  [Operating Systems: Three Easy Pieces — Common Concurrency Problems](https://pages.cs.wisc.edu/~remzi/OSTEP/threads-bugs.pdf)

**R4 · OWASP Cheat Sheet Series.** OWASP separates authentication from authorization and recommends checking access for each request. SecurityTests.java and IntegrationTests.java.  [Authorization Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html)

**R5 · Fred Baker, editor; RFC Editor.** The forwarding rules explain how TTL bounds a datagram’s lifetime and when an expired datagram is discarded. NetworkTests.java and data/m4/network.json. [RFC 1812 — Requirements for IP Version 4 Routers, §5.3.1](https://www.rfc-editor.org/rfc/rfc1812#section-5.3.1)

**R6 · Microsoft Learn.** Microsoft describes how size, weight and spacing establish hierarchy and identifies Segoe UI Variable as the Windows system font. WorkspaceTheme.java and OverviewPanel.java. [Typography in Windows](https://learn.microsoft.com/en-us/windows/apps/design/signature-experiences/typography)

**R7 · GitHub Docs.** A matrix expands configuration values into separate job combinations. .github/workflows/tests.yml and the peer-review record. [Running variations of jobs in a workflow](https://docs.github.com/en/actions/how-tos/write-workflows/choose-what-workflows-do/run-job-variations)
