/*
Jonah Goodwine
Dr. Williams
CSC301 Operating Systems
*/
package tests;

import engine.SimTime;
import engine.SimulationController;
import managers.ProcessManager;
import model.GanttSlice;
import model.SimProcess;
import tests.TestRunner.TestResult;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Random;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;

// expected schedules here are worked by hand, not calculated by a second scheduler
public class SchedulingTests {
   static final String G = "Scheduling";

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> results = new ArrayList<TestResult>();
      checkTimes(results);
      checkSchedules(results);
      checkIo(results);
      checkHorizonAndReplay(results);
      checkValidation(results);
      checkConservation(results);
      checkEqualTiesAndPartialOverhead(results);
      checkUnblockPreemption(results);
      return results;
   }

   // R2: A waiting process returning to READY can trigger preemption.
   static void checkUnblockPreemption(ArrayList<TestResult> results){
      Path input = null;
      try {
         Files.createDirectories(Path.of("data/scenarios"));
         input = Files.createTempFile(Path.of("data/scenarios"), "m2-unblock-", ".csv");
         String csv = "pid,arrival,burst,priority,ioAfter,ioDuration\n"
            + "A,0,2,0,1,1\nB,0,5,2,0,0\n";
         Files.writeString(input, csv, StandardCharsets.UTF_8);
         ProcessManager srtf = run(input.toString(), "SRTF", "1", "0");
         add(results, "SRTF reevaluates on I/O completion", "A:0-1;B:1-2;A:2-3;B:3-7", chart(srtf));
         add(results, "unblock preempts the longer running process", 1, srtf.getProcesses().get(1).getPreemptionCount());
         add(results, "blocked process has no READY waiting in this schedule", 0, srtf.getProcesses().get(0).getWaiting());
         String[] policies = {"FCFS", "SJF", "SRTF", "RR", "Priority (aging)"};
         for(int policy = 0; policy < policies.length; policy++){
            ProcessManager manager = run(input.toString(), policies[policy], "1", "0.1");
            boolean correct = true;
            ArrayList<SimProcess> processes = manager.getProcesses();
            for(int i = 0; i < processes.size(); i++){
               SimProcess process = processes.get(i);
               int turnaround = process.getCompletionTime() - process.getArrival();
               int accounted = process.getBurst() + process.getWaiting() + process.getBlockedTime();
               if(turnaround != accounted || !process.getState().equals("TERMINATED"))
                  correct = false;
            }
            add(results, policies[policy] + " turnaround equals CPU plus READY wait plus blocking", true, correct);
         }
      } catch(Exception exception){
         add(results, "unblock verification", "no error", exception.toString());
      } finally {
         if(input != null){
            try {
               Files.deleteIfExists(input);
            } catch(Exception exception){
               add(results, "unblock input cleanup", "deleted", exception.toString());
            }
         }
      }
   }

   // Exact ties and a horizon inside dispatcher overhead need explicit oracles.
   static void checkEqualTiesAndPartialOverhead(ArrayList<TestResult> results){
      Path input = null;
      try {
         Files.createDirectories(Path.of("data/scenarios"));
         input = Files.createTempFile(Path.of("data/scenarios"), "m2-ties-", ".csv");
         Files.writeString(input, "pid,arrival,burst,priority\nZ,0,2,1\nA,0,2,1\n", StandardCharsets.UTF_8);
         String[] policies = {"FCFS", "SJF", "SRTF", "RR", "Priority (aging)"};
         for(String policy : policies)
            add(results, policy + " equal keys preserve input order rather than PID order",
               "Z:0-2;A:2-4", chart(run(input.toString(), policy, "4", "0")));
         Files.writeString(input, "pid,arrival,burst,priority\nA,0,3,1\nB,1,2,1\n", StandardCharsets.UTF_8);
         ProcessManager tied = run(input.toString(), "SRTF", "4", "0");
         add(results, "equal remaining work does not preempt SRTF", "A:0-3;B:3-5", chart(tied));
         add(results, "equal remaining work creates no preemption", 0, tied.getProcesses().get(0).getPreemptionCount());
         SimulationController partial = controller(input.toString(), settings("FCFS", "4", "1"), "3.5");
         partial.runToEnd();
         ProcessManager manager = process(partial);
         add(results, "horizon inside switch records only elapsed overhead", "A:0-3;CS:3-3.5", chart(manager));
         add(results, "partial switch overhead metric", "0.5", manager.metrics().get("context-switch overhead (ms)"));
         add(results, "process waits throughout partial switch", "2.5", manager.getResultRows().get(1)[6]);
         partial.setStopTime(SimTime.parseMillis("10"));
         partial.runToEnd();
         add(results, "resume completes switch without charging twice", "A:0-3;CS:3-4;B:4-6", chart(manager));
      } catch(Exception exception){
         add(results, "tie and partial overhead verification", "no error", exception.toString());
      } finally {
         if(input != null){
            try {
               Files.deleteIfExists(input);
            } catch(Exception exception){
               add(results, "tie input cleanup", "deleted", exception.toString());
            }
         }
      }
   }

   static HashMap<String, String> settings(String policy, String quantum, String cost){
      HashMap<String, String> config = new HashMap<String, String>();
      config.put("policy", policy);
      config.put("quantum", quantum);
      config.put("contextSwitch", cost);
      config.put("agingStep", "0");
      return config;
   }

   static SimulationController controller(String file, HashMap<String, String> config, String stop){
      SimulationController controller = new SimulationController();
      ProcessManager process = new ProcessManager(controller.getLog(), controller.getClock());
      controller.addManager(process);
      if(!process.load(file))
         throw new IllegalStateException("Test input failed: " + process.validate());
      if(!process.configure(config))
         throw new IllegalStateException("Test settings failed: " + process.validate());
      controller.setStopTime(SimTime.parseMillis(stop));
      controller.reset();
      return controller;
   }

   static ProcessManager process(SimulationController controller){
      return (ProcessManager) controller.getManager("Process");
   }

   static ProcessManager run(String file, String policy, String quantum, String cost){
      SimulationController controller = controller(file, settings(policy, quantum, cost), "1000");
      controller.runToEnd();
      return process(controller);
   }

   static String chart(ProcessManager process){
      String result = "";
      ArrayList<GanttSlice> slices = process.getGantt();
      for(int i = 0; i < slices.size(); i++){
         GanttSlice slice = slices.get(i);
         if(i > 0)
            result += ";";
         result += slice.getLabel() + ":" + SimTime.format(slice.getStart()) + "-" + SimTime.format(slice.getEnd());
      }
      return result;
   }

   static void add(ArrayList<TestResult> results, String name, Object expected, Object actual){
      results.add(new TestResult(G, name, "" + expected, "" + actual));
   }

   static void checkTimes(ArrayList<TestResult> results){
      add(results, "0.1 ms is exactly one tick", 1, SimTime.parseMillis("0.1"));
      add(results, "0.5 ms is exactly five ticks", 5, SimTime.parseMillis("0.5"));
      add(results, "12.3 ms is exactly 123 ticks", 123, SimTime.parseMillis("12.3"));
      String[] invalid = {"-1", "0.01", "NaN", "Infinity", "", "2147483648"};
      for(int i = 0; i < invalid.length; i++){
         boolean rejected = false;
         try {
            SimTime.parseMillis(invalid[i]);
         } catch (IllegalArgumentException e){
            rejected = true;
         }
         add(results, "invalid time rejected: " + invalid[i], true, rejected);
      }
   }

   static void checkSchedules(ArrayList<TestResult> results){
      String file = "data/baseline/processes_baseline.csv";
      String[] policies = {"FCFS", "SJF", "SRTF", "RR"};
      String[] expected = {
         "P1:0-8;P2:8-12;P3:12-21;P4:21-26",
         "P1:0-8;P2:8-12;P4:12-17;P3:17-26",
         "P1:0-1;P2:1-5;P4:5-10;P1:10-17;P3:17-26",
         "P1:0-4;P2:4-8;P3:8-12;P4:12-16;P1:16-20;P3:20-24;P4:24-25;P3:25-26"
      };
      for(int i = 0; i < policies.length; i++)
         add(results, policies[i] + " baseline Gantt", expected[i], chart(run(file, policies[i], "4", "0")));

      ProcessManager tie = run("data/samples/processes_rr_tie.csv", "RR", "2", "0");
      add(results, "arrival joins before expired RR process", "A:0-2;B:2-3;A:3-5", chart(tie));
      add(results, "fractional CPU and switch accounting", "A:0-0.3;CS:0.3-0.4;B:0.4-0.6",
         chart(run("data/samples/processes_fractional.csv", "FCFS", "4", "0.1")));
      add(results, "idle dispatch has no switch charge", "A:0-3;IDLE:3-6;B:6-8;CS:8-8.5;C:8.5-12.5",
         chart(run("data/samples/processes_idle_gap.csv", "FCFS", "4", "0.5")));
      add(results, "arrival during switch can win SRTF dispatch", "A:0-1;CS:1-1.5;C:1.5-2;CS:2-2.5;B:2.5-6.5",
         chart(run("data/samples/processes_arrival_during_cs.csv", "SRTF", "4", "0.5")));

      String[] costs = {"0", "0.1", "0.5", "1"};
      int[] completion = {260, 263, 275, 290};
      for(int i = 0; i < costs.length; i++){
         ProcessManager manager = run(file, "FCFS", "4", costs[i]);
         add(results, "FCFS context-switch sensitivity cs=" + costs[i], completion[i],
            manager.getProcesses().get(3).getCompletionTime());
      }
      String[] quanta = {"2", "4", "8", "16"};
      int[] p1Completion = {220, 200, 80, 80};
      for(int i = 0; i < quanta.length; i++){
         ProcessManager manager = run(file, "RR", quanta[i], "0");
         add(results, "RR quantum " + quanta[i] + " P1 completion", p1Completion[i],
            manager.getProcesses().get(0).getCompletionTime());
      }

      HashMap<String, String> aging = settings("Priority (aging)", "4", "0");
      aging.put("priorityPreemptive", "true");
      aging.put("agingInterval", "1");
      SimulationController without = controller("data/samples/processes_aging.csv", aging, "50");
      without.runToEnd();
      aging.put("agingStep", "1");
      SimulationController with = controller("data/samples/processes_aging.csv", aging, "50");
      with.runToEnd();
      add(results, "without aging lower-priority process waits 12ms", 120,
         process(without).getProcesses().get(0).getStartTime());
      add(results, "aging advances the waiting process", true,
         process(with).getProcesses().get(0).getStartTime() < 120);
      add(results, "aging takes effect only after a strictly better priority", 60,
         process(with).getProcesses().get(0).getStartTime());
      add(results, "cumulative READY aging exact schedule", "HIGH:0-6;LOW:6-8;HIGH:8-14", chart(process(with)));
      aging.put("priorityPreemptive", "false");
      SimulationController nonpreemptive = controller("data/samples/processes_aging.csv", aging, "50");
      nonpreemptive.runToEnd();
      add(results, "nonpreemptive Priority lets current CPU burst finish", "HIGH:0-12;LOW:12-14", chart(process(nonpreemptive)));
   }

   static void checkIo(ArrayList<TestResult> results){
      ProcessManager io = run("data/samples/processes_six_io.csv", "FCFS", "4", "0");
      add(results, "six processes with fractional arrivals and blocking", 6, io.getProcesses().size());
      add(results, "FCFS unblock rejoins ready FIFO", "A:0-1;B:1-3;C:3-4;A:4-6;D:6-7;E:7-7.5;F:7.5-9", chart(io));
      ArrayList<String[]> expected = BaselineTests.readCsv("expected_results/m2_six_io_expected.csv");
      ArrayList<String[]> actual = io.getResultRows();
      for(int i = 0; i < expected.size(); i++){
         String[] row = expected.get(i);
         for(int j = 1; j < row.length; j++){
            double wanted = Double.parseDouble(row[j]);
            double got = Double.parseDouble(actual.get(i)[j + 2]);
            add(results, "six-process " + row[0] + " metric " + j, wanted, got);
         }
      }
      ProcessManager single = run("data/samples/processes_single_io.csv", "FCFS", "4", "0.5");
      add(results, "single blocked process leaves idle CPU", "A:0-1;IDLE:1-4;A:4-5", chart(single));
      add(results, "blocked time excluded from waiting", 0.0,
         Double.parseDouble(single.getResultRows().get(0)[6]));
      ProcessManager json = run("data/samples/processes_six_io.json", "FCFS", "4", "0");
      add(results, "JSON and CSV run the same schedule", chart(io), chart(json));
   }

   static void checkHorizonAndReplay(ArrayList<TestResult> results){
      SimulationController controller = controller("data/baseline/processes_baseline.csv", settings("FCFS", "4", "0"), "2.5");
      controller.step();
      add(results, "first Step settles timestamp zero", 0, controller.getClock().getTime());
      controller.step();
      add(results, "next Step jumps to next event", 10, controller.getClock().getTime());
      ProcessManager manager = process(controller);
      String before = controller.getClock().getTime() + "\n" + controller.getLog().toCsv()
         + chart(manager) + Arrays.deepToString(manager.getResultRows().toArray(new String[0][]));
      manager.compare("RR", SimTime.parseMillis("100"), 42);
      String after = controller.getClock().getTime() + "\n" + controller.getLog().toCsv()
         + chart(manager) + Arrays.deepToString(manager.getResultRows().toArray(new String[0][]));
      add(results, "comparison does not mutate live clock/log/results", before, after);
      controller.runToEnd();
      add(results, "fractional horizon is exact", 25, controller.getClock().getTime());
      add(results, "partial burst accounted at horizon", 55, manager.getProcesses().get(0).getRemaining());
      add(results, "partial result does not invent completion", -1, manager.getProcesses().get(0).getCompletionTime());
      add(results, "partial Gantt ends at horizon", "P1:0-2.5", chart(manager));
      String log = controller.getLog().toCsv();
      controller.reset();
      controller.runToEnd();
      add(results, "reset replays the same ordered log", log, controller.getLog().toCsv());
      manager.reset();
      manager.run(SimTime.parseMillis("2.5"));
      add(results, "direct manager reset also invalidates controller queue", log, controller.getLog().toCsv());

      controller.setScenarioName("named-case");
      controller.setSeed(77);
      controller.reset();
      controller.runToEnd();
      String correlation = controller.getLog().getAll().get(0).getCorrelationId();
      add(results, "event correlation includes named scenario", true, correlation.contains("named-case"));
      String namedLog = controller.getLog().toCsv();
      controller.reset();
      controller.runToEnd();
      add(results, "named scenario reset retains deterministic correlation", namedLog, controller.getLog().toCsv());

      SimulationController inclusive = controller("data/samples/processes_fractional.csv", settings("FCFS", "4", "0"), "0.3");
      inclusive.runToEnd();
      add(results, "completion exactly at horizon is processed", 3, process(inclusive).getProcesses().get(0).getCompletionTime());
   }

   static void checkValidation(ArrayList<TestResult> results){
      SimulationController controller = controller("data/baseline/processes_baseline.csv", settings("FCFS", "4", "0"), "100");
      ProcessManager manager = process(controller);
      String[] badFiles = {"data/invalid/processes_too_precise.csv", "data/invalid/processes_bad_io.csv",
         "data/invalid/processes_duplicate_json.json", "data/invalid/processes_bad_json.json"};
      for(int i = 0; i < badFiles.length; i++){
         add(results, "reject " + badFiles[i], false, manager.load(badFiles[i]));
         add(results, "rejected input keeps all four processes", 4, manager.getProcesses().size());
      }
      HashMap<String, String> bad = new HashMap<String, String>();
      bad.put("policy", "RR");
      bad.put("quantum", "0");
      add(results, "atomic config rejects zero quantum", false, manager.configure(bad));
      add(results, "rejected config keeps previous policy", "FCFS", manager.getConfigValue("policy"));
      bad.clear();
      bad.put("contextSwitch", "0.01");
      add(results, "too-precise context switch rejected", false, manager.configure(bad));
      controller.runToEnd();
      add(results, "rejected input/config leaves original schedule usable", 260,
         manager.getProcesses().get(3).getCompletionTime());
   }

   // different seeded small workloads check invariants independently of policy choices
   static void checkConservation(ArrayList<TestResult> results){
      Random rnd = new Random(301);
      String[] policies = {"FCFS", "SJF", "SRTF", "RR", "Priority (aging)"};
      Path input = null;
      try {
         Files.createDirectories(Path.of("data/scenarios"));
         input = Files.createTempFile(Path.of("data/scenarios"), "m2-test-", ".csv");
         for(int trial = 0; trial < 8; trial++){
            String csv = "pid,arrival,burst,priority\n";
            int cpu = 0;
            for(int i = 0; i < 6; i++){
               int burst = rnd.nextInt(5) + 1;
               cpu += burst * 10;
               csv += "P" + i + "," + rnd.nextInt(7) + "," + burst + "," + rnd.nextInt(5) + "\n";
            }
            Files.writeString(input, csv, StandardCharsets.UTF_8);
            for(int policy = 0; policy < policies.length; policy++){
               ProcessManager manager = run(input.toString(), policies[policy], "0.7", "0.1");
               boolean valid = true;
               int useful = 0;
               int end = 0;
               ArrayList<GanttSlice> slices = manager.getGantt();
               for(int i = 0; i < slices.size(); i++){
                  GanttSlice slice = slices.get(i);
                  if(slice.getStart() != end || slice.getLength() <= 0)
                     valid = false;
                  if(!slice.getLabel().equals("IDLE") && !slice.getLabel().equals("CS"))
                     useful += slice.getLength();
                  end = slice.getEnd();
               }
               for(int i = 0; i < manager.getProcesses().size(); i++){
                  SimProcess process = manager.getProcesses().get(i);
                  if(!process.getState().equals("TERMINATED") || process.getRemaining() != 0
                     || process.getCompletionTime() < process.getStartTime() || process.getStartTime() < process.getArrival())
                     valid = false;
               }
               add(results, "conserve CPU/time/states " + policies[policy] + " case " + trial, true, valid && useful == cpu);
            }
         }
      } catch (Exception e){
         add(results, "generated workload verification", "no error", e.toString());
      } finally {
         if(input != null){
            try {
               Files.deleteIfExists(input);
            } catch (Exception e){
               add(results, "temporary test input cleanup", "deleted", e.toString());
            }
         }
      }
   }
}
