/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Parallel Task Input and Execution State
*/
package model;

import engine.SimTime;
import managers.MemoryManager;
import java.util.ArrayList;
import java.util.HashSet;

// A task keeps its fixed input when Reset clears its execution state.
public class ParallelTask {
   public final String id, job, user;
   public final int arrival, priority;
   public int work;
   public final ArrayList<String> dependencies = new ArrayList<String>();
   public final ArrayList<String> actions = new ArrayList<String>();
   public final ArrayList<String> arguments = new ArrayList<String>();
   public int index, core, completion, savedCounter, readyOrder, lastCore;
   public String state, waiting;
   public boolean readCounter, grantPending;

   public ParallelTask(String line){
      String[] fields = line.split(",", -1);
      if(fields.length != 7) throw new IllegalArgumentException("Expected task,job,user,arrival_ms,priority,dependencies,actions");
      id = identifier(fields[0]);
      job = identifier(fields[1]);
      user = identifier(fields[2]);
      arrival = SimTime.parseMillis(fields[3]);
      priority = Integer.parseInt(fields[4].trim());
      if(priority < 0 || arrival > 1000000) throw new IllegalArgumentException("Priority must be nonnegative; arrival limit is 100000 ms");
      String parents = fields[5].trim();
      if(!parents.isEmpty() && !parents.equals("-")){
         for(String parent : parents.split("\\s+")){
            identifier(parent);
            if(dependencies.contains(parent)) throw new IllegalArgumentException("Repeated dependency " + parent);
            dependencies.add(parent);
         }
      }
      for(String action : fields[6].split(";", -1)) addAction(action.trim());
      if(work <= 0 || actions.size() > 80) throw new IllegalArgumentException("A task needs CPU work and at most 80 actions");
      reset();
   }

   private static String identifier(String input){
      String value = input.trim();
      if(!value.matches("[a-zA-Z0-9_-]{1,40}")) throw new IllegalArgumentException("Invalid identifier: " + input);
      return value;
   }

   private void addAction(String text){
      String[] parts = text.split(":", 2);
      String op = parts[0].trim();
      String value = "";
      if(parts.length == 2) value = parts[1].trim();
      if(op.equals("cpu")){
         int ticks = SimTime.parseMillis(value);
         if(ticks < 1 || ticks > 100000 || work > 100000 - ticks) throw new IllegalArgumentException("CPU work must be positive, at most 10000 ms per task");
         work += ticks;
      } else if(op.equals("lock") || op.equals("unlock") || op.equals("wait") || op.equals("signal")){
         identifier(value);
      } else if(op.equals("read") || op.equals("write")){
         if(parts.length != 1) throw new IllegalArgumentException(op + " uses the shared counter and takes no argument");
      } else if(op.equals("memory")){
         if(MemoryManager.parseAddress(value) < 0) throw new IllegalArgumentException("Invalid memory address " + value);
      } else if(op.equals("device") || op.equals("network") || op.equals("file")){
         if(value.isEmpty()) throw new IllegalArgumentException("Missing " + op + " request");
      } else {
         throw new IllegalArgumentException("Unknown parallel action: " + op);
      }
      actions.add(op);
      arguments.add(value);
   }

   public static void checkDependencies(ArrayList<ParallelTask> tasks){
      HashSet<String> seen = new HashSet<String>();
      for(ParallelTask task : tasks){
         if(!seen.add(task.id)) throw new IllegalArgumentException("Duplicate task " + task.id);
         for(String dep : task.dependencies){
            boolean found = false;
            for(ParallelTask other : tasks){
               if(other.job.equals(task.job) && other.id.equals(dep)){
                  found = true;
                  break;
               }
            }
            if(!found) throw new IllegalArgumentException("Unknown dependency " + dep + " in job " + task.job);
         }
      }
      // Remove tasks whose parents are finished. Leftover tasks are on or behind a cycle.
      seen.clear();
      int previous;
      do {
         previous = seen.size();
         for(ParallelTask task : tasks){
            if(seen.containsAll(task.dependencies)) seen.add(task.id);
         }
      } while(seen.size() > previous);
      if(seen.size() != tasks.size()) throw new IllegalArgumentException("Task dependency cycle");
   }

   public void reset(){
      index = 0;
      core = -1;
      lastCore = -1;
      completion = -1;
      state = "NEW";
      waiting = "";
      readyOrder = 0;
      savedCounter = 0;
      readCounter = false;
      grantPending = false;
   }
}
