/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 2 Discrete Event Controller
*/
package engine;

import java.util.ArrayList;
import java.util.PriorityQueue;
import java.util.Random;

// one shared event queue orders completions, arrivals, RR requeues, then scheduling
public class SimulationController {
   public static final int COMPLETION = 0;
   public static final int ARRIVAL = 1;
   public static final int REQUEUE = 2;
   public static final int SCHEDULING = 3;

   // instance variables
   private ArrayList<Manager> managers = new ArrayList<Manager>();
   private SimClock clock = new SimClock();
   private EventLog log = new EventLog();
   private PriorityQueue<ScheduledEvent> pending = new PriorityQueue<ScheduledEvent>();
   private long sequence = 0;
   private long seed = 42;
   private Random rnd = new Random(seed);
   private String runState = "STOPPED";
   private String scenarioName = "none";
   private int stopTime = 300;
   private boolean initialized = false;
   private boolean resetting = false;
   private int currentPhase = -1;

   public SimulationController(){
   }

   public SimulationController(SimClock clock, EventLog log){
      this.clock = clock;
      this.log = log;
   }

   // methods
   public void addManager(Manager manager){
      managers.add(manager);
      if(manager instanceof EventParticipant)
         ((EventParticipant) manager).bindController(this);
      updateCorrelation();
      if(initialized)
         reset();
   }

   public ArrayList<Manager> getManagers(){ return managers; }
   public SimClock getClock(){ return clock; }
   public EventLog getLog(){ return log; }
   public long getSeed(){ return seed; }
   public Random getRandom(){ return rnd; }
   public String getRunState(){ return runState; }
   public void setRunState(String value){ runState = value; }
   public String getScenarioName(){ return scenarioName; }
   public void setScenarioName(String value){
      if(value == null || value.trim().isEmpty())
         scenarioName = "none";
      else
         scenarioName = value.trim();
      updateCorrelation();
   }
   public int getStopTime(){ return stopTime; }
   public boolean isFinished(){ return runState.equals("FINISHED"); }
   public boolean isResetting(){ return resetting; }
   public boolean isInitialized(){ return initialized; }

   public Manager getManager(String name){
      for(int i = 0; i < managers.size(); i++){
         if(managers.get(i).getName().equals(name))
            return managers.get(i);
      }
      return null;
   }

   public void setSeed(long value){
      seed = value;
      rnd = new Random(seed);
      updateCorrelation();
   }

   private void updateCorrelation(){
      String id = "SCN-" + scenarioName + "-seed-" + seed;
      for(int i = 0; i < managers.size(); i++){
         if(managers.get(i) instanceof BaseManager)
            ((BaseManager) managers.get(i)).setCorrelationId(id);
      }
   }

   public void setStopTime(int value){
      if(value < 0 || value < clock.getTime())
         throw new IllegalArgumentException("Stop time cannot precede the current time");
      stopTime = value;
      if(isFinished() && value > clock.getTime() && !pending.isEmpty())
         runState = "PAUSED";
   }

   public void schedule(EventParticipant target, int time, int phase, String type, int entity, long token){
      if(time < clock.getTime())
         throw new IllegalArgumentException("Cannot schedule work in the past");
      if(phase < COMPLETION || phase > SCHEDULING)
         throw new IllegalArgumentException("Invalid event phase");
      if(time == clock.getTime() && phase < currentPhase)
         throw new IllegalArgumentException("Cannot schedule an earlier phase at the current timestamp");
      pending.add(new ScheduledEvent(time, phase, sequence++, target, null, type, entity, token));
      // A live file command may add work after the previous queue finished.
      if(isFinished() && clock.getTime() < stopTime)
         runState = "PAUSED";
   }

   private void initialize(){
      updateCorrelation();
      // import/config messages are setup activity; each execution starts a reproducible trace
      log.clear();
      initialized = true;
      for(int i = 0; i < managers.size(); i++){
         Manager manager = managers.get(i);
         if(manager instanceof EventParticipant){
            ((EventParticipant) manager).initializeEvents();
         } else {
            // M1 import-only managers get finite observations, one input row per ms
            int rows = manager.getTableRows().size();
            for(int j = 0; j < rows; j++){
               pending.add(new ScheduledEvent(j * SimTime.TICKS_PER_MS, ARRIVAL, sequence++,
                  null, manager, "OBSERVE", j, 0));
            }
         }
      }
   }

   private void discardCanceled(){
      while(!pending.isEmpty()){
         ScheduledEvent event = pending.peek();
         if(event.target == null || event.target.isEventValid(event))
            break;
         pending.remove();
      }
   }

   // a Step settles one complete timestamp, including work created at that time
   public void step(){
      if(isFinished())
         return;
      if(!initialized){
         try {
            initialize();
         } catch(RuntimeException ex){
            // A failed participant must not leave a partially initialized queue.
            reset();
            throw ex;
         }
      }
      discardCanceled();
      if(pending.isEmpty()){
         runState = "FINISHED";
         return;
      }
      int time = Math.min(pending.peek().time, stopTime);
      clock.setTime(time);
      for(int i = 0; i < managers.size(); i++){
         if(managers.get(i) instanceof EventParticipant)
            ((EventParticipant) managers.get(i)).advanceTo(time);
      }
      discardCanceled();
      while(!pending.isEmpty() && pending.peek().time == time){
         ScheduledEvent event = pending.remove();
         currentPhase = event.phase;
         if(event.target != null){
            if(event.target.isEventValid(event))
               event.target.handleEvent(event);
         } else {
            event.legacy.step(time);
         }
         discardCanceled();
      }
      currentPhase = -1;
      if(time == stopTime || pending.isEmpty())
         runState = "FINISHED";
      else if(!runState.equals("RUNNING"))
         runState = "PAUSED";
   }

   public void runToEnd(){
      if(isFinished())
         return;
      runState = "RUNNING";
      while(!isFinished())
         step();
   }

   // successful input/config changes also use reset to invalidate queued work
   public void reset(){
      pending.clear();
      sequence = 0;
      currentPhase = -1;
      initialized = false;
      clock.reset();
      log.clear();
      rnd = new Random(seed);
      runState = "STOPPED";
      updateCorrelation();
      resetting = true;
      try {
         for(int i = 0; i < managers.size(); i++)
            managers.get(i).reset();
      } finally {
         resetting = false;
      }
   }
}
