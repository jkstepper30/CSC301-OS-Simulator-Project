/*
Jonah Goodwine
Dr. Williams
CSC301 Operating Systems
*/
package tests;

import engine.BaseManager;
import engine.EventParticipant;
import engine.ScheduledEvent;
import engine.SimulationController;
import tests.TestRunner.TestResult;
import java.util.ArrayList;
import java.util.PriorityQueue;

// small managers isolate the controller from CPU scheduling policy decisions
public class QueueTests {
   static final String G = "Queue";

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> results = new ArrayList<TestResult>();
      checkOrderingAndReset(results);
      checkHorizon(results);
      checkCanceledEvent(results);
      checkComparisonKeys(results);
      return results;
   }

   // R1: Check the actual polling order, not the heap's printed contents.
   static void checkComparisonKeys(ArrayList<TestResult> results){
      ScheduledEvent early = new ScheduledEvent(1, 3, 9, null, null, "early", 0, 0);
      ScheduledEvent late = new ScheduledEvent(2, 0, 0, null, null, "late", 0, 0);
      ScheduledEvent first = new ScheduledEvent(2, 1, 0, null, null, "first", 0, 0);
      ScheduledEvent last = new ScheduledEvent(2, 1, Long.MAX_VALUE, null, null, "last", 0, 0);
      add(results, "timestamp takes precedence over phase", true, early.compareTo(late) < 0);
      add(results, "phase takes precedence over insertion", true, late.compareTo(first) < 0);
      add(results, "large sequence compares without subtraction overflow", true, first.compareTo(last) < 0);
      add(results, "reverse sequence comparison", true, last.compareTo(first) > 0);
      add(results, "identical event keys compare equally", 0, first.compareTo(first));
      PriorityQueue<ScheduledEvent> queue = new PriorityQueue<ScheduledEvent>();
      queue.add(last);
      queue.add(first);
      queue.add(late);
      queue.add(early);
      String order = "";
      while(!queue.isEmpty()){
         if(!order.equals(""))
            order += ",";
         order += queue.remove().type;
      }
      add(results, "polling follows timestamp phase and sequence", "early,late,first,last", order);
   }

   static void add(ArrayList<TestResult> results, String name, Object expected, Object actual){
      results.add(new TestResult(G, name, "" + expected, "" + actual));
   }

   static void checkOrderingAndReset(ArrayList<TestResult> results){
      SimulationController controller = new SimulationController();
      Probe probe = new Probe(controller, 0);
      controller.addManager(probe);
      controller.setStopTime(100);
      controller.step();
      String first = "10:complete#4;10:arrivalA#3;10:arrivalB#5;10:createdArrival#6;"
         + "10:requeue#2;10:dispatch#1;10:createdDispatch#7";
      add(results, "Step jumps to earliest timestamp", 10, controller.getClock().getTime());
      add(results, "phase then insertion order includes newly scheduled same-time work", first, probe.trace);
      add(results, "advance called once before callbacks at the settled timestamp", "[10]", probe.advanced);
      add(results, "later timestamp is still pending after one Step", "PAUSED", controller.getRunState());
      add(results, "callbacks see the settled shared clock", true, probe.clockMatched);
      controller.step();
      String full = first + ";20:late#0";
      add(results, "later event follows all earlier work", full, probe.trace);
      add(results, "queue exhaustion finishes at the last event", "20 / FINISHED",
         controller.getClock().getTime() + " / " + controller.getRunState());

      controller.reset();
      controller.step();
      // reset with late work still pending, then verify it is not retained twice
      controller.reset();
      add(results, "reset clears participant state and clock", "0 /  / STOPPED",
         controller.getClock().getTime() + " / " + probe.trace + " / " + controller.getRunState());
      controller.runToEnd();
      add(results, "reset clears pending work and restarts insertion sequence", full, probe.trace);
   }

   static void checkHorizon(ArrayList<TestResult> results){
      SimulationController controller = new SimulationController();
      Probe probe = new Probe(controller, 1);
      controller.addManager(probe);
      controller.setStopTime(10);
      controller.runToEnd();
      add(results, "stop time includes an event exactly on the boundary", "5:early#0;10:boundary#1", probe.trace);
      add(results, "no work beyond the horizon runs", "10 / FINISHED",
         controller.getClock().getTime() + " / " + controller.getRunState());
      controller.setStopTime(20);
      controller.runToEnd();
      add(results, "extending the horizon resumes without repeating handled work",
         "5:early#0;10:boundary#1;20:late#2", probe.trace);
      boolean rejected = false;
      try {
         controller.schedule(probe, 19, SimulationController.ARRIVAL, "past", 0, 0);
      } catch (IllegalArgumentException e){
         rejected = true;
      }
      add(results, "work in the past is rejected", true, rejected);

      SimulationController beforeFirst = new SimulationController();
      Probe future = new Probe(beforeFirst, 1);
      beforeFirst.addManager(future);
      beforeFirst.setStopTime(3);
      beforeFirst.runToEnd();
      add(results, "horizon before first event advances time without dispatch", "3 / ",
         beforeFirst.getClock().getTime() + " / " + future.trace);
      add(results, "participants account for a partial interval at the horizon", "[3]", future.advanced);
      beforeFirst.setStopTime(20);
      beforeFirst.runToEnd();
      add(results, "future events survive a horizon before the first event",
         "5:early#0;10:boundary#1;20:late#2", future.trace);
   }

   static void checkCanceledEvent(ArrayList<TestResult> results){
      SimulationController controller = new SimulationController();
      Probe probe = new Probe(controller, 2);
      controller.addManager(probe);
      controller.step();
      add(results, "canceled earlier event does not move the clock", 7, controller.getClock().getTime());
      add(results, "canceled event does not reach its callback", "7:valid#1", probe.trace);
   }

   static class Probe extends BaseManager implements EventParticipant {
      SimulationController controller;
      int scenario;
      String trace = "";
      ArrayList<Integer> advanced = new ArrayList<Integer>();
      boolean clockMatched = true;

      Probe(SimulationController controller, int scenario){
         super("Queue probe", controller.getLog(), controller.getClock());
         this.scenario = scenario;
      }

      public void bindController(SimulationController value){
         controller = value;
      }

      public void initializeEvents(){
         if(scenario == 0){
            controller.schedule(this, 20, SimulationController.SCHEDULING, "late", 0, 0);
            controller.schedule(this, 10, SimulationController.SCHEDULING, "dispatch", 0, 0);
            controller.schedule(this, 10, SimulationController.REQUEUE, "requeue", 0, 0);
            controller.schedule(this, 10, SimulationController.ARRIVAL, "arrivalA", 0, 0);
            controller.schedule(this, 10, SimulationController.COMPLETION, "complete", 0, 0);
            controller.schedule(this, 10, SimulationController.ARRIVAL, "arrivalB", 0, 0);
         } else if(scenario == 1){
            controller.schedule(this, 5, SimulationController.ARRIVAL, "early", 0, 0);
            controller.schedule(this, 10, SimulationController.COMPLETION, "boundary", 0, 0);
            controller.schedule(this, 20, SimulationController.ARRIVAL, "late", 0, 0);
         } else {
            controller.schedule(this, 1, SimulationController.COMPLETION, "canceled", 0, 1);
            controller.schedule(this, 7, SimulationController.COMPLETION, "valid", 0, 0);
         }
      }

      public boolean isEventValid(ScheduledEvent event){
         return event.token != 1;
      }

      public void handleEvent(ScheduledEvent event){
         if(!trace.equals(""))
            trace += ";";
         trace += event.time + ":" + event.type + "#" + event.sequence;
         if(clock.getTime() != event.time || advanced.size() == 0
            || advanced.get(advanced.size() - 1) != event.time)
            clockMatched = false;
         if(event.type.equals("complete"))
            controller.schedule(this, event.time, SimulationController.ARRIVAL, "createdArrival", 0, 0);
         if(event.type.equals("arrivalA"))
            controller.schedule(this, event.time, SimulationController.SCHEDULING, "createdDispatch", 0, 0);
      }

      public void advanceTo(int time){
         advanced.add(time);
      }

      public void reset(){
         super.reset();
         trace = "";
         advanced.clear();
         clockMatched = true;
      }

      public boolean load(String filePath){
         return false;
      }
      public void step(int time){ }
      public String[] getPolicies(){
         return new String[0];
      }
      public String[] getTableHeaders(){
         return new String[0];
      }
      public ArrayList<String[]> getTableRows(){
         return new ArrayList<String[]>();
      }
   }
}
