# Risk register

Likelihood and impact are rated L (low), M (medium) or H (high). Review at every milestone and change the status as things change.

| ID | Risk | Likelihood | Impact | Plan to reduce it | Owner              | Status |
|---|---|---|---|---|--------------------|---|
| R1 | We started late, so less time for Milestones 2-4 | H | H | Use the prototype framework so each manager only fills in its own class; keep strict 2-week sprints; check progress weekly | Project lead       | Open |
| R2 | Parallel computing component (section 4.7) is big and easy to leave too late | H | H | It has its own tab and manager class from Milestone 1; give it an owner now; start the design in sprint 3 | Process engineer   | Open |
| R3 | Hand-calculated expected results are wrong, so the tests check the wrong thing | M | H | Two people check each hand calculation; compare with the class model answers; keep the work in `expected_results/` | Quality engineer   | Open |
| R4 | Tie-breaking or time-unit rules differ between members | M | M | One set of rules in README + architecture notes; every algorithm uses the same rules; tests for ties | Process engineer   | Open |
| R5 | Merge conflicts or a broken `main` | M | M | Branch per task, pull requests with review, GitHub Actions must pass, small commits | Project lead       | Open |
| R6 | Uneven contribution between members | M | H | Responsibility matrix, weekly contribution log, every member owns at least one manager feature | Project lead       | Open |
| R7 | Managers don't fit together at integration (week 9) | M | H | Everything goes through the Manager interface + shared event record now; one early integrated scenario by Milestone 4 | Project lead       | Open |
| R8 | Dashboard gets slow or freezes on big runs | L | M | Swing timer (no blocking loops on the GUI thread); stress tests for process / reference / event counts | Dashboard engineer | Open |
| R9 | Missing the official Programming 2 baseline (address trace, /docs/notes.txt script) | M | M | Using our own baselines for now; ask the instructor; add theirs to `data/baseline/` when we get it | Quality engineer   | Open |
| R10 | Wrong or missing GenAI / Sourced Tools disclosure | L | H | Keep the Sourced Tools section updated every milestone with the exact authorization and which files were affected | Everyone           | Open |
| R11 | Setup fails on a teammate's or the instructor's machine | L | M | No outside libraries; build scripts for Windows and Mac/Linux; README tested from a fresh clone | Quality engineer   | Open |
