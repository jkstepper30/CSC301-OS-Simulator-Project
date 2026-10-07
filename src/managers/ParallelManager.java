package managers;

import engine.BaseManager;
import engine.EventLog;
import engine.SimClock;
import model.ParallelTask;

import java.util.ArrayList;
import java.util.HashMap;

// parallel computing component - PLACEHOLDER for milestone 1
// the project doc says this part is REQUIRED (section 4.7) so it gets its own tab from the start
// multicore scheduling, locks/semaphores, race demo, deadlock detection, speedup come later
public class ParallelManager extends BaseManager {

   // instance variables
   ArrayList<ParallelTask> tasks = new ArrayList<ParallelTask>();

   public ParallelManager(EventLog log, SimClock clock){
      super("Parallel", log, clock);
      config.put("policy", "Global ready queue");
      config.put("cores", "2");
      loadDemo();
   }

   // methods
   public String[] getPolicies(){
      String[] policies = {"Global ready queue", "Least loaded"};
      return policies;
   }

   // only 1, 2 or 4 cores for now
   public boolean configure(HashMap<String, String> newConfig){
      if(newConfig.containsKey("cores")){
         String cores = newConfig.get("cores").trim();
         if(!cores.equals("1") && !cores.equals("2") && !cores.equals("4")){
            errors.clear();
            errors.add("cores must be 1, 2 or 4");
            return false;
         }
      }
      return super.configure(newConfig);
   }

   public void loadDemo(){
      tasks.clear();
      ParallelTask t1 = new ParallelTask("T1", "J1", 0, 4, 1);
      ParallelTask t2 = new ParallelTask("T2", "J1", 0, 6, 1);
      ParallelTask t3 = new ParallelTask("T3", "J1", 0, 3, 1);
      t3.addDependency("T1");
      t3.addDependency("T2");
      tasks.add(t1);
      tasks.add(t2);
      tasks.add(t3);
      status = "DEMO DATA";
   }

   public boolean load(String filePath){
      errors.clear();
      errors.add("Loading parallel jobs is planned for a later milestone (showing a demo job for now)");
      return false;
   }

   public void step(int time){
      // nothing yet
   }

   public String[] getTableHeaders(){
      String[] headers = {"Task", "Job", "Arrival", "Work (ms)", "Depends On", "Core"};
      return headers;
   }

   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < tasks.size(); i++){
         ParallelTask t = tasks.get(i);
         String deps = String.join(" ", t.getDependencies());
         if(deps.equals(""))
            deps = "-";
         String core = "-";
         if(t.getAssignedCore() >= 0)
            core = "" + t.getAssignedCore();
         String[] row = {t.getTaskId(), t.getParentJob(), "" + t.getArrival(), "" + t.getWork(), deps, core};
         rows.add(row);
      }
      return rows;
   }
}
