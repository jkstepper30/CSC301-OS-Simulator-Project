package tests;

import tests.TestRunner.TestResult;
import engine.EventLog;
import engine.SimClock;
import managers.ProcessManager;
import model.GanttSlice;

import java.util.ArrayList;
import java.util.HashMap;

// tests for loading/validating processes.csv and the FCFS preview
public class ProcessTests {

   static final String G = "Process";

   static ProcessManager fresh(){
      return new ProcessManager(new EventLog(), new SimClock());
   }

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> r = new ArrayList<TestResult>();

      // normal case
      ProcessManager pm = fresh();
      boolean ok = pm.load("data/baseline/processes_baseline.csv");
      r.add(new TestResult(G, "baseline loads", "true", "" + ok));
      r.add(new TestResult(G, "baseline has 4 processes", "4", "" + pm.getProcesses().size()));
      r.add(new TestResult(G, "P3 read correctly", "P3(2,9,4)", pm.getProcesses().get(2).toString()));

      // invalid files are rejected
      r.add(new TestResult(G, "duplicate pid rejected", "false", "" + fresh().load("data/invalid/processes_duplicate_pid.csv")));
      r.add(new TestResult(G, "negative arrival rejected", "false", "" + fresh().load("data/invalid/processes_negative_arrival.csv")));
      r.add(new TestResult(G, "bad header rejected", "false", "" + fresh().load("data/invalid/processes_bad_header.csv")));
      r.add(new TestResult(G, "non number rejected", "false", "" + fresh().load("data/invalid/processes_not_a_number.csv")));
      r.add(new TestResult(G, "missing file rejected", "false", "" + fresh().load("data/nope.csv")));

      // a bad file doesnt wipe out what was already loaded
      ProcessManager keep = fresh();
      keep.load("data/baseline/processes_baseline.csv");
      keep.load("data/invalid/processes_duplicate_pid.csv");
      r.add(new TestResult(G, "bad load keeps old data", "4", "" + keep.getProcesses().size()));

      // arrivals move NEW -> READY on the shared clock
      ProcessManager arrive = fresh();
      arrive.load("data/baseline/processes_baseline.csv");
      arrive.run(1);
      r.add(new TestResult(G, "P1 and P2 ready at t=1, P3 still new", "READY READY NEW",
         arrive.getProcesses().get(0).getState() + " " + arrive.getProcesses().get(1).getState() + " " + arrive.getProcesses().get(2).getState()));
      arrive.reset();
      r.add(new TestResult(G, "reset puts states back to NEW", "NEW", arrive.getProcesses().get(0).getState()));

      // FCFS preview with an idle gap (A 0-3, idle 3-6, B 6-8, C 8-12)
      ProcessManager idle = fresh();
      idle.load("data/samples/processes_idle_gap.csv");
      r.add(new TestResult(G, "FCFS gantt shows idle gap", "[A 0-3, IDLE 3-6, B 6-8, C 8-12]", idle.fcfsPreview().toString()));

      // context switch cost shows up as CS blocks between back to back processes
      ProcessManager cs = fresh();
      cs.load("data/baseline/processes_baseline.csv");
      HashMap<String, String> setting = new HashMap<String, String>();
      setting.put("contextSwitch", "1");
      cs.configure(setting);
      ArrayList<GanttSlice> chart = cs.fcfsPreview();
      r.add(new TestResult(G, "FCFS with cs=1 ends at 29", "29", "" + chart.get(chart.size() - 1).getEnd()));

      return r;
   }
}
