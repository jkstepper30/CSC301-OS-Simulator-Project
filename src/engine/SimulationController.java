package engine;

import java.util.ArrayList;
import java.util.Random;

// runs the whole simulation: the clock, the seed, the run state, and steps every manager
public class SimulationController {

   // instance variables
   ArrayList<Manager> managers = new ArrayList<Manager>();
   SimClock clock = new SimClock();
   EventLog log = new EventLog();

   long seed = 42;
   Random random = new Random(seed);
   String runState = "STOPPED";     // STOPPED, RUNNING, PAUSED, FINISHED
   String scenarioName = "none";
   int stopTime = 30;

   // methods
   public void addManager(Manager m){
      managers.add(m);
   }

   public ArrayList<Manager> getManagers(){
      return managers;
   }

   public Manager getManager(String name){
      for(int i = 0; i < managers.size(); i++){
         if(managers.get(i).getName().equals(name))
            return managers.get(i);
      }
      return null;
   }

   public SimClock getClock(){
      return clock;
   }

   public EventLog getLog(){
      return log;
   }

   public long getSeed(){
      return seed;
   }

   // same seed + same input + same settings has to give the same results
   public void setSeed(long seed){
      this.seed = seed;
      random = new Random(seed);
   }

   public Random getRandom(){
      return random;
   }

   public String getRunState(){
      return runState;
   }

   public void setRunState(String runState){
      this.runState = runState;
   }

   public String getScenarioName(){
      return scenarioName;
   }

   public void setScenarioName(String scenarioName){
      this.scenarioName = scenarioName;
   }

   public int getStopTime(){
      return stopTime;
   }

   public void setStopTime(int stopTime){
      this.stopTime = stopTime;
   }

   public boolean isFinished(){
      return runState.equals("FINISHED");
   }

   // one tick: every manager gets the same time, always in the same order (the order they were added)
   // so events that happen at the same time always come out in the same order
   public void step(){
      if(isFinished())
         return;

      int time = clock.getTime();
      for(int i = 0; i < managers.size(); i++){
         managers.get(i).step(time);
      }
      clock.tick();

      if(clock.getTime() > stopTime)
         runState = "FINISHED";
   }

   // keeps stepping until the stop time, the dashboard uses a timer instead so it doesnt freeze
   public void runToEnd(){
      runState = "RUNNING";
      while(!isFinished()){
         step();
      }
   }

   // back to time 0 with the same loaded inputs and the same seed
   public void reset(){
      clock.reset();
      log.clear();
      random = new Random(seed);
      runState = "STOPPED";
      for(int i = 0; i < managers.size(); i++){
         managers.get(i).reset();
      }
   }
}
