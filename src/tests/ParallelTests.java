/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Parallel Scheduling, Correctness and Timing Tests
*/
package tests;

import engine.SimulationController;
import managers.ParallelManager;
import tests.TestRunner.TestResult;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Arrays;

public class ParallelTests {
   private static final String GROUP = "Parallel";
   private static class Run {
      SimulationController sim = new SimulationController();
      ParallelManager manager = new ParallelManager(sim.getLog(), sim.getClock());
      Run(){
         sim.addManager(manager);
         sim.setStopTime(10000);
      }
      void load(String fixture){
         if(!manager.load("data/m4/parallel_" + fixture + ".csv")) throw new IllegalStateException(manager.validate().toString());
      }
      void rows(String... rows){
         ArrayList<String> input = new ArrayList<String>();
         input.add(ParallelManager.HEADER);
         input.addAll(Arrays.asList(rows));
         if(!manager.loadLines(input, "test")) throw new IllegalStateException(manager.validate().toString());
      }
      void configure(String... pairs){
         HashMap<String,String> changes = new HashMap<String,String>();
         for(int i = 0; i < pairs.length; i += 2) changes.put(pairs[i], pairs[i + 1]);
         if(!manager.configure(changes)) throw new IllegalStateException(manager.validate().toString());
      }
      String history(){
         StringBuilder result = new StringBuilder();
         for(String[] row : manager.getHistoryRows()) result.append(Arrays.toString(row)).append('\n');
         return result.toString();
      }
   }

   private static void check(ArrayList<TestResult> results, String name, Object expected, Object actual){
      results.add(new TestResult(GROUP, name, "" + expected, "" + actual));
   }

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> results = new ArrayList<TestResult>();
      try {
         benchmark(results);
         correctness(results);
         overhead(results);
         validation(results);
         serviceRequests(results);
      } catch(Exception ex){
         check(results, "Complete parallel tests", "no exception", ex.toString());
      }
      return results;
   }

   private static void benchmark(ArrayList<TestResult> r){
      Run run = new Run();
      run.load("tasks");
      run.sim.step();
      check(r,"Simultaneous ready tasks dispatched to cores zero and one","A:0 B:1",
         "A:" + run.manager.getTableRows().get(0)[8] + " B:" + run.manager.getTableRows().get(1)[8]);
      check(r,"Join waits for three predecessors","DEPENDENCIES",run.manager.getTableRows().get(3)[7]);
      run.sim.setStopTime(30);
      run.sim.runToEnd();
      check(r,"Truncated CPU usage at 3 ms", "30,30", run.manager.usefulTicks(0) + "," + run.manager.usefulTicks(1));
      String before = run.history();
      ArrayList<String[]> rows = run.manager.compare();
      check(r,"Six policy/core comparisons",6,rows.size());
      String[] times = {"14","8","8","14","10","8"};
      String[] speeds = {"1.000","1.750","1.750","1.000","1.400","1.750"};
      String[] efficiency = {"1.000","0.875","0.438","1.000","0.700","0.438"};
      for(int i = 0; i < times.length; i++){
         String[] line = rows.get(i);
         check(r,line[0] + " " + line[1] + " cores T1/Tp/speedup/efficiency","14/" + times[i] + "/" + speeds[i] + "/" + efficiency[i],
            line[2] + "/" + line[3] + "/" + line[4] + "/" + line[5]);
      }
      check(r,"Comparisons preserve paused dashboard state",before,run.history());
      run.sim.setStopTime(200);
      run.sim.runToEnd();
      check(r,"Completed tasks and finish ticks","4/80",run.manager.getDone() + "/" + run.manager.getElapsedTicks());
      check(r,"Two-core balance, useful/idle time and throughput","2/14.000/2.000/0.500",
         run.manager.metrics().get("load imbalance, max-minus-min useful time (ms)") + "/" + run.manager.metrics().get("useful core time (ms)") +
         "/" + run.manager.metrics().get("idle core time (ms)") + "/" + run.manager.metrics().get("throughput (tasks/ms)"));
      String history = run.history();
      run.sim.reset(); run.sim.runToEnd();
      check(r,"Equal-time events replay in identical order",true,history.equals(run.history()));
      run.configure("cores","1");
      run.rows("Low,J,student,0,5,-,cpu:1","High,J,student,0,0,-,cpu:1");
      run.sim.runToEnd();
      check(r,"Lower priority number wins an arrival tie","1",run.manager.getTableRows().get(1)[9]);
   }

   private static void correctness(ArrayList<TestResult> r){
      Run run = new Run();
      run.load("race");
      run.sim.runToEnd();
      check(r,"Two reads before competing writes lose an update","1/2",run.manager.getCounter() + "/" + run.manager.getWrites());
      check(r,"Two-core race ends at 1 ms",10,run.manager.getElapsedTicks());
      run.load("mutex");
      run.sim.runToEnd();
      check(r,"Mutex restores expected counter and takes 2 ms","2/2/20",
         run.manager.getCounter() + "/" + run.manager.getWrites() + "/" + run.manager.getElapsedTicks());
      check(r,"Mutex wait and FIFO handoff",true,run.history().contains("mutex/counter (FIFO handoff)"));
      run.configure("cores","4","permits","2");
      run.rows("A,J,student,0,1,-,wait:door;cpu:1;signal:door","B,J,student,0,1,-,wait:door;cpu:1;signal:door",
         "C,J,student,0,1,-,wait:door;cpu:1;signal:door");
      run.sim.runToEnd();
      check(r,"Two semaphore permits allow two tasks then wake the third","1/1/2",
         run.manager.getTableRows().get(0)[9]+"/"+run.manager.getTableRows().get(1)[9]+"/"+run.manager.getTableRows().get(2)[9]);
      check(r,"Semaphore is fully released","owners [], waiting []",run.manager.metrics().get("sem/door"));
      run.load("deadlock"); run.sim.runToEnd();
      String message = run.manager.getDeadlock();
      check(r,"Both deadlocked tasks and requested resources reported",true,
         message.contains("Left waits for mutex/B held by Right") && message.contains("Right waits for mutex/A held by Left"));
      check(r,"Deadlock settles event queue without spinning","DEADLOCK/10",run.manager.getStatus() + "/" + run.manager.getElapsedTicks());
      run.configure("cores","1"); run.sim.runToEnd();
      check(r,"Same lock order scenario finishes on sequential replay",2,run.manager.getDone());
      run.rows("A,J,student,0,1,-,cpu:1;unlock:X","B,J,student,0,1,A,cpu:1"); run.sim.runToEnd();
      check(r,"Releasing an unowned mutex fails task and dependent","ERROR/ERROR",
         run.manager.getTableRows().get(0)[7]+"/"+run.manager.getTableRows().get(1)[7]);
      run.rows("A,J,student,0,1,-,cpu:1;wait:X;wait:X"); run.sim.runToEnd();
      check(r,"Repeated acquisition safely reports misuse",true,run.history().contains("repeated acquisition"));
   }

   private static void overhead(ArrayList<TestResult> r){
      Run run = new Run();
      run.configure("cores","1","createMs","0.2","scheduleMs","0.1","messageMs","0.3");
      run.rows("A,J,student,0,1,-,cpu:1","B,J,student,0,1,A,cpu:0.5");
      run.sim.runToEnd();
      check(r,"Create, two dispatches and dependency communication affect makespan",22,run.manager.getElapsedTicks());
      check(r,"Separate core costs and overlapping per-task delays","0.200/0.400/0.300/0.500",
         run.manager.metrics().get("core overhead (ms)")+"/"+run.manager.metrics().get("creation latency (summed task-ms)")+"/"+
         run.manager.metrics().get("dependency transfers (summed task-ms)")+"/"+run.manager.metrics().get("idle core time (ms)"));
      run.configure("createMs","0","scheduleMs","0","messageMs","0","syncMs","0.1");
      run.rows("T,J,student,0,1,-,lock:X;read;cpu:1;write;unlock:X"); run.sim.runToEnd();
      check(r,"Four shared counter and lock operations add 0.4 core-ms","14/4",run.manager.getElapsedTicks()+"/"+run.manager.overheadTicks(0));
   }

   private static void validation(ArrayList<TestResult> r){
      Run run = new Run();
      run.load("tasks");
      String[][] invalid = {
         {"A,J,student,0,1,B,cpu:1","B,J,student,0,1,A,cpu:1"},
         {"A,J,student,0,1,-,cpu:1","A,J,student,0,1,-,cpu:2"},
         {"A,J,student,0,1,Z,cpu:1"},
         {"A,J,student,0,1,-,cpu:0.05"},
         {"A,J,student,0,1,-,cpu:1;memory:-1"}
      };
      String[] names={"dependency cycle","duplicate ID","unknown predecessor","subtick work","invalid memory reference"};
      for(int i=0; i<invalid.length; i++){
         ArrayList<String> lines = new ArrayList<String>();
         lines.add(ParallelManager.HEADER); lines.addAll(Arrays.asList(invalid[i]));
         check(r,"Atomic input rejection: " + names[i],"false/4",run.manager.loadLines(lines,"invalid") + "/" + run.manager.getTableRows().size());
      }
      HashMap<String,String> bad = new HashMap<String,String>();
      bad.put("cores","3"); bad.put("scheduleMs","0.5");
      check(r,"Invalid core count preserves all previous settings","false/2/0",
         run.manager.configure(bad)+"/"+run.manager.getConfigValue("cores")+"/"+run.manager.getConfigValue("scheduleMs"));
      run.configure("mode","process"); run.sim.runToEnd();
      check(r,"Process-triggered jobs stay dormant until fork","NEW",run.manager.getTableRows().get(0)[7]);
   }

   private static void serviceRequests(ArrayList<TestResult> r) throws Exception {
      SimulationController sim = dashboard.MilestoneDemo.scenario();
      sim.runToEnd();
      ParallelManager manager = (ParallelManager) sim.getManager("Parallel");
      check(r, "Parent-triggered DAG completes once", 3, manager.getDone());
      ArrayList<String> callbacks = new ArrayList<String>();
      for(String[] row : manager.getHistoryRows()){
         if(row[2].equals("READY") && row[3].endsWith(" service returned")) callbacks.add(row[0] + "/" + row[1] + "/" + row[3].split(" ")[0]);
      }
      String joined = String.join(" ", callbacks);
      for(String service : new String[]{"MapA/memory","MapA/file","MapB/device","MapB/network"})
         check(r,"Child receives completion from " + service,true,joined.contains("/" + service));
      String log = sim.getLog().toCsv();
      ArrayList<String[]> rows = manager.compare();
      check(r,"Integrated two-core replay reproduces live fork-to-join time",manager.metrics().get("elapsed (ms)"),rows.get(1)[3]);
      check(r,"Parallel comparisons preserve actual integrated event log",true,log.equals(sim.getLog().toCsv()));
      sim.reset();
      check(r,"Guest cannot launch student tasks under their declared identity",false,manager.startJob("P2","J1"));
   }
}
