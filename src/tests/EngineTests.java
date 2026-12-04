/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 2 Engine Tests
*/
package tests;

import tests.TestRunner.TestResult;
import engine.EventLog;
import engine.SimClock;
import engine.SimEvent;
import engine.SimulationController;
import managers.FileManager;
import managers.MemoryManager;
import managers.ProcessManager;

import java.util.ArrayList;
import java.util.HashMap;

// tests for the clock, event log, controller and config validation
public class EngineTests {

   static final String G = "Engine";

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> r = new ArrayList<TestResult>();

      // clock
      SimClock clock = new SimClock();
      r.add(new TestResult(G, "clock starts at 0", "0", "" + clock.getTime()));
      clock.tick();
      clock.tick();
      clock.advance(3);
      r.add(new TestResult(G, "tick twice + advance 3", "5", "" + clock.getTime()));
      boolean backwardRejected = false;
      try {
         clock.advance(-4);
      } catch (IllegalArgumentException e){
         backwardRejected = true;
      }
      r.add(new TestResult(G, "negative advance rejected without changing clock", "true / 5", backwardRejected + " / " + clock.getTime()));
      clock.reset();
      r.add(new TestResult(G, "clock reset", "0", "" + clock.getTime()));

      // event record has every field from section 3.1
      String header = SimEvent.csvHeader();
      String[] needed = {"timestamp", "manager", "eventType", "entityId", "action", "previousState",
                         "newState", "outcome", "cost", "message", "correlationId"};
      boolean allThere = true;
      for(int i = 0; i < needed.length; i++){
         if(!header.contains(needed[i]))
            allThere = false;
      }
      r.add(new TestResult(G, "event record has all required fields", "true", "" + allThere));

      // event log gives sequence numbers in order
      EventLog log = new EventLog();
      log.add(new SimEvent(0, "Process", "ARRIVAL", "P1", "admit", "NEW", "READY", "OK", 0, "a", "SCN-1"));
      log.add(new SimEvent(0, "Memory", "REFERENCE", "ref1", "translate", "-", "page 0", "PENDING", 0, "b", "SCN-1"));
      r.add(new TestResult(G, "sequence numbers in order", "1,2", log.getAll().get(0).getSequence() + "," + log.getAll().get(1).getSequence()));
      r.add(new TestResult(G, "filter by manager", "1", "" + log.filter("Memory", "").size()));
      r.add(new TestResult(G, "filter by text", "1", "" + log.filter("All", "p1").size()));
      log.add(new SimEvent(72, "Security", "AUTHZ", "guest", "file.write", "-", "WARNING", "DENY", 0, "/docs/x", "SCN-1"));
      r.add(new TestResult(G, "search finds event time, outcome and severity", "1/1/1",
            log.filter("Security", "7.2").size() + "/" + log.filter("Security", "deny").size() + "/"
            + log.filter("Security", "warning").size()));

      // a bad setting is rejected and nothing changes
      ProcessManager pm = new ProcessManager(new EventLog(), new SimClock());
      HashMap<String, String> bad = new HashMap<String, String>();
      bad.put("quantum", "-3");
      boolean ok = pm.configure(bad);
      r.add(new TestResult(G, "negative quantum rejected", "false / 4", ok + " / " + pm.getConfigValue("quantum")));
      HashMap<String, String> badPolicy = new HashMap<String, String>();
      badPolicy.put("policy", "LIFO");
      r.add(new TestResult(G, "unknown policy rejected", "false", "" + pm.configure(badPolicy)));

      // same seed + same input = same event log (deterministic replay)
      String run1 = runBaselineScenario(7);
      String run2 = runBaselineScenario(7);
      r.add(new TestResult(G, "same seed gives identical event log", "true", "" + run1.equals(run2)));

      // reset goes back to time 0 with an empty log
      SimulationController c = buildController();
      c.step();
      c.step();
      c.reset();
      r.add(new TestResult(G, "controller reset", "0 / 0 / STOPPED", c.getClock().getTime() + " / " + c.getLog().size() + " / " + c.getRunState()));

      // stops at the stop time
      SimulationController c2 = buildController();
      c2.getManager("Process").load("data/baseline/processes_baseline.csv");
      c2.reset();
      c2.setStopTime(5);
      c2.runToEnd();
      r.add(new TestResult(G, "runs until stop time then finishes", "5 / FINISHED", c2.getClock().getTime() + " / " + c2.getRunState()));

      return r;
   }

   static SimulationController buildController(){
      SimulationController c = new SimulationController();
      c.addManager(new ProcessManager(c.getLog(), c.getClock()));
      c.addManager(new MemoryManager(c.getLog(), c.getClock()));
      c.addManager(new FileManager(c.getLog(), c.getClock()));
      return c;
   }

   static String runBaselineScenario(long seed){
      SimulationController c = buildController();
      c.setSeed(seed);
      c.getManager("Process").load("data/baseline/processes_baseline.csv");
      c.getManager("Memory").load("data/baseline/trace_baseline.txt");
      c.getManager("File").load("data/baseline/fs_script_baseline.txt");
      c.reset();
      c.setStopTime(200);
      c.runToEnd();
      return c.getLog().toCsv();
   }
}
