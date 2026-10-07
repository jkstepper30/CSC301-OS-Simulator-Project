package managers;

import engine.BaseManager;
import engine.EventLog;
import engine.SimClock;
import model.GanttSlice;
import model.SimProcess;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Scanner;

// process manager
// milestone 1: loads + validates processes.csv, moves processes NEW -> READY on arrival,
// and has an FCFS preview so the dashboard can show the gantt/results layout
// the real scheduling algorithms (SJF, SRTF, RR, priority w/ aging) come in milestone 2
public class ProcessManager extends BaseManager {

   // limits (same as lab 5)
   public static final int MAX_PROCESSES = 100;
   public static final int MAX_ARRIVAL = 1000;
   public static final int MAX_BURST = 100;
   public static final int MAX_PRIORITY = 99;

   // instance variables
   ArrayList<SimProcess> processes = new ArrayList<SimProcess>();

   public ProcessManager(EventLog log, SimClock clock){
      super("Process", log, clock);
      config.put("policy", "FCFS");
      config.put("quantum", "4");
      config.put("contextSwitch", "0");
   }

   // methods
   public String[] getPolicies(){
      String[] policies = {"FCFS", "SJF", "SRTF", "RR", "Priority (aging)"};
      return policies;
   }

   public ArrayList<SimProcess> getProcesses(){
      return processes;
   }

   // reads a csv with the header pid,arrival,burst,priority
   // if anything is wrong nothing gets replaced, the old processes stay loaded
   public boolean load(String filePath){
      errors.clear();
      ArrayList<SimProcess> temp = new ArrayList<SimProcess>();
      Scanner in;

      try {
         in = new Scanner(new File(filePath));
      } catch (FileNotFoundException e){
         errors.add("File not found: " + filePath);
         return false;
      }

      boolean headerFound = false;
      int lineNum = 0;

      while(in.hasNextLine()){
         String line = in.nextLine().trim();
         lineNum++;

         if(line.equals(""))   // blank lines are ignored
            continue;

         if(!headerFound){
            if(!line.equalsIgnoreCase("pid,arrival,burst,priority")){
               errors.add("Line " + lineNum + ": header must be pid,arrival,burst,priority");
               break;
            }
            headerFound = true;
            continue;
         }

         SimProcess p = parseLine(line, lineNum, temp.size());
         if(p == null)
            continue;

         // duplicate pid check
         for(int i = 0; i < temp.size(); i++){
            if(temp.get(i).getPid().equals(p.getPid())){
               errors.add("Line " + lineNum + ": duplicate pid " + p.getPid());
               p = null;
               break;
            }
         }
         if(p != null)
            temp.add(p);
      }
      in.close();

      if(!headerFound && errors.size() == 0)
         errors.add("File is empty");
      if(errors.size() == 0 && temp.size() == 0)
         errors.add("No processes in file");
      if(temp.size() > MAX_PROCESSES)
         errors.add("Too many processes (max " + MAX_PROCESSES + ")");

      if(errors.size() > 0){
         logEvent("LOAD", "processes", "load", status, status, "REJECTED", 0, errors.size() + " error(s) in " + filePath);
         return false;
      }

      processes = temp;
      loaded = true;
      loadedFile = filePath;
      status = "READY";
      logEvent("LOAD", "processes", "load", "-", "LOADED", "OK", 0, processes.size() + " processes loaded from " + filePath);
      return true;
   }

   // returns null (and adds an error) if the line is bad
   private SimProcess parseLine(String line, int lineNum, int inputOrder){
      String[] parts = line.split(",");

      if(parts.length != 4){
         errors.add("Line " + lineNum + ": expected 4 fields but found " + parts.length);
         return null;
      }

      String pid = parts[0].trim();
      if(!pid.matches("[A-Za-z0-9_-]+")){
         errors.add("Line " + lineNum + ": pid \"" + pid + "\" can only use letters, digits, _ or -");
         return null;
      }

      int arrival, burst, priority;
      try {
         arrival = Integer.parseInt(parts[1].trim());
         burst = Integer.parseInt(parts[2].trim());
         priority = Integer.parseInt(parts[3].trim());
      } catch (NumberFormatException e){
         errors.add("Line " + lineNum + ": arrival, burst and priority must be whole numbers");
         return null;
      }

      if(arrival < 0 || arrival > MAX_ARRIVAL){
         errors.add("Line " + lineNum + ": arrival must be 0 to " + MAX_ARRIVAL);
         return null;
      }
      if(burst < 1 || burst > MAX_BURST){
         errors.add("Line " + lineNum + ": burst must be 1 to " + MAX_BURST);
         return null;
      }
      if(priority < 0 || priority > MAX_PRIORITY){
         errors.add("Line " + lineNum + ": priority must be 0 to " + MAX_PRIORITY);
         return null;
      }

      return new SimProcess(pid, arrival, burst, priority, inputOrder);
   }

   public void reset(){
      super.reset();
      for(int i = 0; i < processes.size(); i++)
         processes.get(i).reset();
   }

   // milestone 1: just arrivals so the shared clock does something visible
   public void step(int time){
      for(int i = 0; i < processes.size(); i++){
         SimProcess p = processes.get(i);
         if(p.getArrival() == time && p.getState().equals("NEW")){
            p.setState("READY");
            logEventAt(time, "ARRIVAL", p.getPid(), "admit", "NEW", "READY", "OK", 0,
               p.getPid() + " arrived (burst " + p.getBurst() + ", priority " + p.getPriority() + ")");
         }
      }
   }

   // FCFS preview for the results layout
   // order = earlier arrival, then input order (our tie breaker)
   public ArrayList<GanttSlice> fcfsPreview(){
      ArrayList<GanttSlice> chart = new ArrayList<GanttSlice>();
      ArrayList<SimProcess> order = sortedByArrival();
      int cs = configInt("contextSwitch");
      int time = 0;

      for(int i = 0; i < order.size(); i++){
         SimProcess p = order.get(i);

         if(time < p.getArrival()){
            chart.add(new GanttSlice("IDLE", time, p.getArrival()));
            time = p.getArrival();
         } else if(i > 0 && cs > 0){
            // cpu goes straight from one process to the next so charge a context switch
            chart.add(new GanttSlice("CS", time, time + cs));
            time += cs;
         }

         p.setStartTime(time);
         chart.add(new GanttSlice(p.getPid(), time, time + p.getBurst()));
         time += p.getBurst();
         p.setCompletionTime(time);
      }
      return chart;
   }

   // simple selection sort, doesnt touch the original list
   private ArrayList<SimProcess> sortedByArrival(){
      ArrayList<SimProcess> list = new ArrayList<SimProcess>(processes);

      for(int i = 0; i < list.size() - 1; i++){
         int min = i;
         for(int j = i + 1; j < list.size(); j++){
            SimProcess a = list.get(j);
            SimProcess b = list.get(min);
            if(a.getArrival() < b.getArrival() || (a.getArrival() == b.getArrival() && a.getInputOrder() < b.getInputOrder()))
               min = j;
         }
         SimProcess temp = list.get(i);
         list.set(i, list.get(min));
         list.set(min, temp);
      }
      return list;
   }

   // per process results after fcfsPreview has been called
   public String[] getResultHeaders(){
      String[] headers = {"PID", "Arrival", "Burst", "Start", "Completion", "Turnaround", "Waiting", "Response"};
      return headers;
   }

   public ArrayList<String[]> getResultRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < processes.size(); i++){
         SimProcess p = processes.get(i);
         if(p.getCompletionTime() < 0)
            continue;
         int turnaround = p.getCompletionTime() - p.getArrival();
         int waiting = turnaround - p.getBurst();
         int response = p.getStartTime() - p.getArrival();
         String[] row = {p.getPid(), "" + p.getArrival(), "" + p.getBurst(), "" + p.getStartTime(),
                         "" + p.getCompletionTime(), "" + turnaround, "" + waiting, "" + response};
         rows.add(row);
      }
      return rows;
   }

   // which = "turnaround", "waiting" or "response"
   public double average(String which){
      double total = 0;
      int count = 0;

      for(int i = 0; i < processes.size(); i++){
         SimProcess p = processes.get(i);
         if(p.getCompletionTime() < 0)
            continue;
         int turnaround = p.getCompletionTime() - p.getArrival();

         if(which.equals("turnaround"))
            total += turnaround;
         else if(which.equals("waiting"))
            total += turnaround - p.getBurst();
         else
            total += p.getStartTime() - p.getArrival();
         count++;
      }

      if(count == 0)
         return 0;
      return total / count;
   }

   public HashMap<String, String> metrics(){
      HashMap<String, String> m = super.metrics();
      int ready = 0;
      for(int i = 0; i < processes.size(); i++){
         if(processes.get(i).getState().equals("READY"))
            ready++;
      }
      m.put("processes (count)", "" + processes.size());
      m.put("arrived so far (count)", "" + ready);
      m.put("time unit", "1 tick = 1 ms");
      return m;
   }

   public String[] getTableHeaders(){
      String[] headers = {"PID", "Arrival (ms)", "Burst (ms)", "Priority", "State"};
      return headers;
   }

   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < processes.size(); i++){
         SimProcess p = processes.get(i);
         String[] row = {p.getPid(), "" + p.getArrival(), "" + p.getBurst(), "" + p.getPriority(), p.getState()};
         rows.add(row);
      }
      return rows;
   }
}
