/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 3 Process Scheduling and Manager Requests
*/
package managers;

import engine.BaseManager;
import engine.EventLog;
import engine.EventParticipant;
import engine.ScheduledEvent;
import engine.SimClock;
import engine.SimEvent;
import engine.SimTime;
import engine.SimpleJson;
import engine.SimulationController;
import model.GanttSlice;
import model.SimProcess;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

// actual single-CPU scheduling; the shared controller owns all event times
public class ProcessManager extends BaseManager implements EventParticipant {
   public static final int MAX_PROCESSES = 100;
   public static final int MAX_ARRIVAL = 1000;
   public static final int MAX_BURST = 100;
   public static final int MAX_PRIORITY = 99;

   // instance variables
   private ArrayList<SimProcess> processes = new ArrayList<SimProcess>();
   private ArrayList<SimProcess> ready = new ArrayList<SimProcess>();
   private ArrayList<GanttSlice> gantt = new ArrayList<GanttSlice>();
   private ArrayList<String[]> stateRows = new ArrayList<String[]>();
   private SimulationController controller;
   private SimProcess running;
   private String previousPid;
   private boolean switching = false;
   private boolean switchPaid = false;
   private long runToken = 0;
   private long switchToken = 0;
   private long[] ageTokens = new long[MAX_PROCESSES];
   private int decisionTime = -1;
   private int lastTime = 0;
   private int usefulTime = 0;
   private int idleTime = 0;
   private int switchTime = 0;
   private long queueArea = 0;
   private int maxQueueLength = 0;
   private boolean started = false;
   private ArrayList<ProcessRequest> requests = new ArrayList<ProcessRequest>();
   private HashMap<String, String> externalWait = new HashMap<String, String>();

   // Requests are issued after a process consumes the stated amount of CPU time.
   private static class ProcessRequest {
      String pid;
      int cpuTime;
      String kind;
      String value;
      boolean issued;

      ProcessRequest(String pid, int cpuTime, String kind, String value){
         this.pid = pid;
         this.cpuTime = cpuTime;
         this.kind = kind;
         this.value = value;
      }
   }

   public ProcessManager(EventLog log, SimClock clock){
      super("Process", log, clock);
      config.put("policy", "FCFS");
      config.put("quantum", "4");
      config.put("contextSwitch", "0");
      config.put("agingInterval", "5");
      config.put("agingStep", "1");
      config.put("priorityPreemptive", "true");
   }

   // methods
   public String[] getPolicies(){
      return new String[]{"FCFS", "SJF", "SRTF", "RR", "Priority (aging)"};
   }

   public ArrayList<SimProcess> getProcesses(){
      return processes;
   }

   public SimulationController getController(){ return controller; }

   public boolean hasRequests(){ return !requests.isEmpty(); }

   public String requestText(){
      StringBuilder text = new StringBuilder("# pid cpu_ms memory address OR pid cpu_ms file command path [text]\n");
      for(int i = 0; i < requests.size(); i++){
         ProcessRequest request = requests.get(i);
         text.append(request.pid).append(' ').append(SimTime.format(request.cpuTime)).append(' ')
            .append(request.kind).append(' ').append(request.value).append('\n');
      }
      return text.toString();
   }

   public boolean loadRequests(String filePath){
      errors.clear();
      try {
         Path path = Path.of(filePath).toAbsolutePath().normalize();
         Path data = Path.of("data").toAbsolutePath().normalize();
         if(!path.startsWith(data) || !path.toRealPath().startsWith(data.toRealPath()))
            throw new IllegalArgumentException("Request input must be inside data/");
         return loadRequestText(Files.readString(path));
      } catch(Exception exception){
         errors.add(exception.getMessage());
         return false;
      }
   }

   public boolean loadRequestText(String text){
      errors.clear();
      ArrayList<ProcessRequest> next = new ArrayList<ProcessRequest>();
      HashMap<String, Integer> lastOffset = new HashMap<String, Integer>();
      try {
         if(text.startsWith("\uFEFF"))
            text = text.substring(1);
         String[] lines = text.split("\\R");
         for(int i = 0; i < lines.length; i++){
            String line = lines[i].stripLeading();
            if(line.trim().isEmpty() || line.startsWith("#")) continue;
            String[] fields = line.split("\\s+", 4);
            if(fields.length != 4)
               throw new IllegalArgumentException("Line " + (i + 1) + ": expected pid cpu_ms kind request");
            SimProcess process = findProcess(fields[0]);
            if(process == null) throw new IllegalArgumentException("Unknown request PID: " + fields[0]);
            int offset = SimTime.parseMillis(fields[1]);
            if(offset <= 0 || offset >= process.getBurst() || offset == process.getIoAfter())
               throw new IllegalArgumentException("Request CPU offset must be inside the burst and differ from ioAfter");
            if(lastOffset.containsKey(fields[0]) && offset <= lastOffset.get(fields[0]))
               throw new IllegalArgumentException("Request CPU offsets must increase for each PID");
            if(fields[2].equals("memory")){
               if(MemoryManager.parseAddress(fields[3]) < 0)
                  throw new IllegalArgumentException("Invalid memory address: " + fields[3]);
            } else if(fields[2].equals("file")){
               if(controller == null || !(controller.getManager("File") instanceof FileManager))
                  throw new IllegalArgumentException("Attach a File Manager before loading file requests");
               String problem = ((FileManager) controller.getManager("File")).validateCommand(fields[3]);
               if(!problem.isEmpty()) throw new IllegalArgumentException(problem);
            } else {
               if(controller == null) throw new IllegalArgumentException("Attach a controller first");
               String kind = fields[2];
               if(kind.equals("device") && controller.getManager("Device") instanceof DeviceManager)
                  ((DeviceManager) controller.getManager("Device")).validateRequest(fields[3]);
               else if(kind.equals("network") && controller.getManager("Network") instanceof NetworkManager)
                  ((NetworkManager) controller.getManager("Network")).validateRequest(fields[3]);
               else if(kind.equals("parallel") && controller.getManager("Parallel") instanceof ParallelManager){
                  if(!((ParallelManager) controller.getManager("Parallel")).hasJob(fields[3]))
                     throw new IllegalArgumentException("Unknown parallel job: " + fields[3]);
               } else throw new IllegalArgumentException("Unknown or unavailable request manager: " + kind);
            }
            next.add(new ProcessRequest(fields[0], offset, fields[2], fields[3]));
            lastOffset.put(fields[0], offset);
            if(next.size() > 1000) throw new IllegalArgumentException("At most 1000 process requests are allowed");
         }
         if(next.isEmpty()) throw new IllegalArgumentException("Request script is empty");
      } catch(Exception exception){
         errors.add(exception.getMessage());
         return false;
      }
      requests = next;
      resetRun();
      return true;
   }

   public void clearRequests(){
      requests.clear();
      resetRun();
   }

   private SimProcess findProcess(String pid){
      for(int i = 0; i < processes.size(); i++){
         if(processes.get(i).getPid().equals(pid)) return processes.get(i);
      }
      return null;
   }

   private ProcessRequest nextRequest(SimProcess process){
      for(int i = 0; i < requests.size(); i++){
         ProcessRequest request = requests.get(i);
         if(!request.issued && request.pid.equals(process.getPid())) return request;
      }
      return null;
   }

   public String integrationProblem(){
      for(int i = 0; i < requests.size(); i++){
         ProcessRequest request = requests.get(i);
         String kind = request.kind;
         String name = Character.toUpperCase(kind.charAt(0)) + kind.substring(1);
         if(controller == null || controller.getManager(name) == null)
            return "Attach the " + name + " Manager for process requests.";
         engine.Manager target = controller.getManager(name);
         if(!target.getConfigValue("mode").equals("process"))
            return "Set " + name + " mode to process, or clear process requests.";
         // A new topology, device list, or task file may invalidate previously attached requests.
         try {
            if(target instanceof DeviceManager) ((DeviceManager)target).validateRequest(request.value);
            if(target instanceof NetworkManager) ((NetworkManager)target).validateRequest(request.value);
            if(target instanceof ParallelManager && !((ParallelManager)target).hasJob(request.value))
               throw new IllegalArgumentException("Unknown parallel job: " + request.value);
         } catch(IllegalArgumentException error){
            return request.pid + " " + kind + " request: " + error.getMessage();
         }
      }
      return "";
   }

   // Only the matching service completion can release this process.
   public void completeExternalRequest(String pid, String kind){
      SimProcess process = findProcess(pid);
      if(process == null || !process.getState().equals("BLOCKED") || !kind.equals(externalWait.get(pid)))
         return;
      int time = clock.getTime();
      externalWait.remove(pid);
      process.addBlockedTime(time - process.getBlockedSince());
      makeReady(process, time, kind + " service complete");
   }

   public void bindController(SimulationController value){
      controller = value;
      clock = value.getClock();
      log = value.getLog();
   }

   public boolean configure(HashMap<String, String> values){
      errors.clear();
      HashMap<String, String> next = new LinkedHashMap<String, String>(config);
      if(values == null){
         errors.add("Configuration is missing");
         return false;
      }
      for(String key : values.keySet()){
         String value = values.get(key);
         if(!config.containsKey(key))
            errors.add("Unknown setting: " + key);
         else if(value == null)
            errors.add("Missing value for " + key);
         else
            next.put(key, value.trim());
      }
      try {
         if(!isPolicy(next.get("policy")))
            throw new IllegalArgumentException("Unknown scheduling policy");
         String[] keys = {"quantum", "contextSwitch", "agingInterval"};
         for(int i = 0; i < keys.length; i++){
            int ticks = SimTime.parseMillis(next.get(keys[i]));
            if(ticks > MAX_ARRIVAL * 10 || (ticks == 0 && !keys[i].equals("contextSwitch")))
               throw new IllegalArgumentException(keys[i] + " must be positive (contextSwitch may be zero), at most 1000 ms");
         }
         int aging = Integer.parseInt(next.get("agingStep"));
         if(aging < 0 || aging > 1000000)
            throw new IllegalArgumentException("agingStep must be 0 to 1000000");
         String preemptive = next.get("priorityPreemptive");
         if(!preemptive.equals("true") && !preemptive.equals("false"))
            throw new IllegalArgumentException("priorityPreemptive must be true or false");
      } catch (IllegalArgumentException e){
         errors.add(e.getMessage());
      }
      if(!errors.isEmpty())
         return false;
      config = next;
      resetRun();
      logEvent("CONFIG", name, "configure", "-", "-", "OK", 0, "Validated process settings applied");
      return true;
   }

   private void resetRun(){
      if(controller == null)
         reset();
      else
         controller.reset();
   }

   public boolean load(String filePath){
      errors.clear();
      ArrayList<SimProcess> next = new ArrayList<SimProcess>();
      try {
         Path path = Path.of(filePath).toAbsolutePath().normalize();
         Path data = Path.of("data").toAbsolutePath().normalize();
         if(!path.startsWith(data) || !path.toRealPath().startsWith(data.toRealPath()))
            throw new IllegalArgumentException("Process input must be inside data/");
         String text = Files.readString(path);
         if(text.startsWith("\uFEFF"))
            text = text.substring(1);
         if(filePath.toLowerCase(Locale.ROOT).endsWith(".json"))
            readJson(text, next);
         else
            readCsv(text, next);
         if(next.isEmpty())
            throw new IllegalArgumentException("No processes in file");
         if(next.size() > MAX_PROCESSES)
            throw new IllegalArgumentException("Too many processes (max " + MAX_PROCESSES + ")");
         inputSource = text;
      } catch (Exception e){
         errors.add(e.getMessage() == null ? "Could not read input" : e.getMessage());
         return false;
      }
      processes = next;
      requests.clear();
      loaded = true;
      loadedFile = filePath;
      resetRun();
      logEvent("LOAD", "processes", "load", "-", "LOADED", "OK", 0, processes.size() + " processes loaded");
      return true;
   }

   private void readCsv(String text, ArrayList<SimProcess> next){
      String[] lines = text.split("\\R", -1);
      ArrayList<String> headers = null;
      for(int i = 0; i < lines.length; i++){
         if(lines[i].trim().isEmpty())
            continue;
         ArrayList<String> fields = csvFields(lines[i]);
         if(headers == null){
            headers = fields;
            for(int j = 0; j < headers.size(); j++)
               headers.set(j, normalizeKey(headers.get(j)));
            validateKeys(headers);
         } else {
            if(fields.size() != headers.size())
               throw new IllegalArgumentException("Line " + (i + 1) + ": wrong field count");
            HashMap<String, String> row = new HashMap<String, String>();
            for(int j = 0; j < headers.size(); j++)
               row.put(headers.get(j), fields.get(j));
            addInput(row, next);
         }
      }
   }

   private ArrayList<String> csvFields(String line){
      ArrayList<String> result = new ArrayList<String>();
      StringBuilder field = new StringBuilder();
      boolean quoted = false;
      boolean closed = false;
      for(int i = 0; i < line.length(); i++){
         char ch = line.charAt(i);
         if(quoted){
            if(ch == '"'){
               if(i + 1 < line.length() && line.charAt(i + 1) == '"'){
                  field.append('"');
                  i++;
               } else {
                  quoted = false;
                  closed = true;
               }
            } else {
               field.append(ch);
            }
         } else if(ch == ','){
            result.add(field.toString().trim());
            field.setLength(0);
            closed = false;
         } else if(ch == '"' && field.toString().trim().isEmpty() && !closed){
            field.setLength(0);
            quoted = true;
         } else if(ch == '"' || (closed && !Character.isWhitespace(ch))){
            throw new IllegalArgumentException("Malformed CSV quoting");
         } else {
            field.append(ch);
         }
      }
      if(quoted)
         throw new IllegalArgumentException("Unclosed CSV quote");
      result.add(field.toString().trim());
      return result;
   }

   private String normalizeKey(String key){
      return key.trim().toLowerCase(Locale.ROOT);
   }

   private void validateKeys(ArrayList<String> keys){
      String[] required = {"pid", "arrival", "burst", "priority"};
      for(int i = 0; i < required.length; i++){
         if(!keys.contains(required[i]))
            throw new IllegalArgumentException("Missing process field: " + required[i]);
      }
      for(int i = 0; i < keys.size(); i++){
         String key = keys.get(i);
         if(!key.equals("pid") && !key.equals("arrival") && !key.equals("burst") && !key.equals("priority")
            && !key.equals("ioafter") && !key.equals("ioduration") && !key.equals("user"))
            throw new IllegalArgumentException("Unknown process field: " + key);
         if(keys.indexOf(key) != i)
            throw new IllegalArgumentException("Duplicate process field: " + key);
      }
      if(keys.contains("ioafter") != keys.contains("ioduration"))
         throw new IllegalArgumentException("Supply both ioAfter and ioDuration");
   }

   private void readJson(String text, ArrayList<SimProcess> next){
      Object value = new SimpleJson(text).read();
      if(value instanceof Map){
         Map<?, ?> wrapper = (Map<?, ?>) value;
         if(wrapper.size() != 1 || !wrapper.containsKey("processes"))
            throw new IllegalArgumentException("JSON object must contain only a processes array");
         value = wrapper.get("processes");
      }
      if(!(value instanceof ArrayList))
         throw new IllegalArgumentException("Expected a JSON process array");
      ArrayList<?> rows = (ArrayList<?>) value;
      for(int i = 0; i < rows.size(); i++){
         if(!(rows.get(i) instanceof Map))
            throw new IllegalArgumentException("Each process must be a JSON object");
         Map<?, ?> object = (Map<?, ?>) rows.get(i);
         HashMap<String, String> row = new HashMap<String, String>();
         ArrayList<String> keys = new ArrayList<String>();
         for(Object originalKey : object.keySet()){
            String key = normalizeKey(originalKey.toString());
            Object entry = object.get(originalKey);
            if(!(entry instanceof String))
               throw new IllegalArgumentException("Process fields must be strings or numbers");
            keys.add(key);
            row.put(key, entry.toString());
         }
         validateKeys(keys);
         addInput(row, next);
      }
   }

   private void addInput(HashMap<String, String> row, ArrayList<SimProcess> next){
      String pid = row.get("pid").trim();
      if(!pid.matches("[A-Za-z0-9_-]+") || pid.equalsIgnoreCase("IDLE") || pid.equalsIgnoreCase("CS"))
         throw new IllegalArgumentException("PID must use letters, digits, _ or -; IDLE and CS are reserved");
      int arrival = SimTime.parseMillis(row.get("arrival"));
      int burst = SimTime.parseMillis(row.get("burst"));
      int priority;
      try {
         priority = Integer.parseInt(row.get("priority").trim());
      } catch (NumberFormatException e){
         throw new IllegalArgumentException("Priority must be a whole number");
      }
      if(arrival > MAX_ARRIVAL * 10 || burst == 0 || burst > MAX_BURST * 10)
         throw new IllegalArgumentException("Arrival must be 0-1000 ms and burst must be positive, at most 100 ms");
      if(priority < 0 || priority > MAX_PRIORITY)
         throw new IllegalArgumentException("Priority must be 0-99");
      int ioAfter = 0;
      int ioDuration = 0;
      if(row.containsKey("ioafter")){
         ioAfter = SimTime.parseMillis(row.get("ioafter"));
         ioDuration = SimTime.parseMillis(row.get("ioduration"));
      }
      if((ioAfter != 0 || ioDuration != 0)
         && (ioAfter <= 0 || ioAfter >= burst || ioDuration <= 0 || ioDuration > MAX_ARRIVAL * 10))
         throw new IllegalArgumentException("I/O requires 0 < ioAfter < burst and 0 < ioDuration <= 1000 ms");
      for(int i = 0; i < next.size(); i++){
         if(next.get(i).getPid().equals(pid))
            throw new IllegalArgumentException("Duplicate PID: " + pid);
      }
      if(next.size() >= MAX_PROCESSES)
         throw new IllegalArgumentException("Too many processes (max " + MAX_PROCESSES + ")");
      String user = row.getOrDefault("user", "student").trim();
      if(!user.equals("student") && !user.equals("guest") && !user.equals("root"))
         throw new IllegalArgumentException("Process user must be student, guest or root");
      SimProcess process = new SimProcess(pid, arrival, burst, priority, next.size(), ioAfter, ioDuration);
      process.setUser(user);
      next.add(process);
   }

   public void reset(){
      if(controller != null && !controller.isResetting()){
         controller.reset();
         return;
      }
      super.reset();
      ready.clear();
      gantt.clear();
      stateRows.clear();
      running = null;
      previousPid = null;
      switching = false;
      switchPaid = false;
      runToken++;
      switchToken++;
      decisionTime = -1;
      lastTime = 0;
      usefulTime = 0;
      idleTime = 0;
      switchTime = 0;
      queueArea = 0;
      maxQueueLength = 0;
      started = false;
      externalWait.clear();
      for(int i = 0; i < requests.size(); i++) requests.get(i).issued = false;
      for(int i = 0; i < processes.size(); i++){
         processes.get(i).reset();
         ageTokens[i]++;
      }
   }

   public void initializeEvents(){
      String problem = integrationProblem();
      if(!problem.isEmpty()) throw new IllegalStateException(problem);
      started = true;
      for(int i = 0; i < processes.size(); i++){
         SimProcess process = processes.get(i);
         stateRows.add(new String[]{"0", process.getPid(), "-", "NEW", "Loaded input"});
         controller.schedule(this, process.getArrival(), SimulationController.ARRIVAL, "ARRIVAL", i, 0);
      }
   }

   public boolean isEventValid(ScheduledEvent event){
      if(event.type.equals("DECIDE"))
         return event.time == decisionTime;
      if(event.type.equals("SWITCH_END"))
         return switching && event.token == switchToken;
      if(event.entity < 0 || event.entity >= processes.size())
         return false;
      SimProcess process = processes.get(event.entity);
      if(event.type.equals("ARRIVAL"))
         return process.getState().equals("NEW");
      if(event.type.equals("UNBLOCK"))
         return process.getState().equals("BLOCKED");
      if(event.type.equals("AGE"))
         return process.getState().equals("READY") && event.token == ageTokens[event.entity];
      if(event.type.equals("REQUEUE"))
         return process.getState().equals("RUNNING") && event.token == runToken;
      return event.type.equals("RUN_END") && running == process && event.token == runToken;
   }

   public void handleEvent(ScheduledEvent event){
      int time = event.time;
      if(event.type.equals("DECIDE")){
         decisionTime = -1;
         chooseProcess(time);
      } else if(event.type.equals("SWITCH_END")){
         switching = false;
         switchPaid = true;
         logEventAt(time, "DISPATCHER", "CPU", "finish switch", "CS", "READY", "OK", 0,
            "Dispatcher overhead complete; choose from current ready processes");
         scheduleDecision(time);
      } else {
         SimProcess process = processes.get(event.entity);
         if(event.type.equals("ARRIVAL")){
            makeReady(process, time, "ARRIVAL");
         } else if(event.type.equals("UNBLOCK")){
            process.addBlockedTime(time - process.getBlockedSince());
            makeReady(process, time, "I/O completion");
         } else if(event.type.equals("AGE")){
            logEventAt(time, "AGING", process.getPid(), "improve priority", "READY", "READY", "OK", 0,
               "Effective priority " + effectivePriority(process, time));
            scheduleAge(process, time);
            scheduleDecision(time);
         } else if(event.type.equals("REQUEUE")){
            if(!ready.isEmpty())
               process.addPreemption();
            makeReady(process, time, "Quantum expired");
         } else {
            finishSlice(process, time);
         }
      }
   }

   private void scheduleDecision(int time){
      if(decisionTime != time){
         decisionTime = time;
         controller.schedule(this, time, SimulationController.SCHEDULING, "DECIDE", -1, 0);
      }
   }

   private void transition(SimProcess process, String state, int time, String reason){
      String previous = process.getState();
      process.setState(state);
      stateRows.add(new String[]{SimTime.format(time), process.getPid(), previous, state, reason});
      logEventAt(time, "STATE", process.getPid(), reason, previous, state, "OK", 0, reason);
   }

   private void makeReady(SimProcess process, int time, String reason){
      transition(process, "READY", time, reason);
      process.setReadySince(time);
      ready.add(process);
      if(ready.size() > maxQueueLength)
         maxQueueLength = ready.size();
      ageTokens[process.getInputOrder()]++;
      scheduleAge(process, time);
      scheduleDecision(time);
   }

   private int timeConfig(String key){
      return SimTime.parseMillis(config.get(key));
   }

   private void scheduleAge(SimProcess process, int time){
      if(!config.get("policy").equals("Priority (aging)") || configInt("agingStep") == 0)
         return;
      int interval = timeConfig("agingInterval");
      int waited = process.getWaiting() + time - process.getReadySince();
      int next = time + interval - waited % interval;
      controller.schedule(this, next, SimulationController.ARRIVAL, "AGE",
         process.getInputOrder(), ageTokens[process.getInputOrder()]);
   }

   // priority improves with cumulative READY waiting; it is not clamped at zero
   private long effectivePriority(SimProcess process, int time){
      int waited = process.getWaiting();
      if(process.getState().equals("READY"))
         waited += time - process.getReadySince();
      return (long) process.getPriority()
         - (long) (waited / timeConfig("agingInterval")) * configInt("agingStep");
   }

   private SimProcess bestReady(int time){
      if(ready.isEmpty())
         return null;
      String policy = config.get("policy");
      SimProcess best = ready.get(0);
      if(policy.equals("FCFS") || policy.equals("RR"))
         return best;
      for(int i = 1; i < ready.size(); i++){
         SimProcess candidate = ready.get(i);
         long first = candidate.getRemaining();
         long second = best.getRemaining();
         if(policy.equals("Priority (aging)")){
            first = effectivePriority(candidate, time);
            second = effectivePriority(best, time);
         }
         if(first < second || (first == second && comesFirst(candidate, best)))
            best = candidate;
      }
      return best;
   }

   private boolean comesFirst(SimProcess first, SimProcess second){
      return first.getArrival() < second.getArrival()
         || (first.getArrival() == second.getArrival() && first.getInputOrder() < second.getInputOrder());
   }

   private void chooseProcess(int time){
      if(switching)
         return;
      SimProcess candidate = bestReady(time);
      if(running != null){
         if(candidate == null)
            return;
         boolean preempt = false;
         if(config.get("policy").equals("SRTF"))
            preempt = candidate.getRemaining() < running.getRemaining();
         if(config.get("policy").equals("Priority (aging)") && config.get("priorityPreemptive").equals("true"))
            preempt = effectivePriority(candidate, time) < effectivePriority(running, time);
         if(!preempt)
            return;
         SimProcess old = running;
         running = null;
         runToken++;
         previousPid = old.getPid();
         old.addPreemption();
         makeReady(old, time, "Preempted");
         candidate = bestReady(time);
      }
      if(candidate == null){
         previousPid = null;
         return;
      }
      int cost = timeConfig("contextSwitch");
      if(!switchPaid && previousPid != null && !previousPid.equals(candidate.getPid()) && cost > 0){
         switching = true;
         switchToken++;
         logEventAt(time, "DISPATCHER", "CPU", "start switch", previousPid, "CS", "OK", cost,
            "Context-switch cost; final target is selected after the overhead");
         controller.schedule(this, time + cost, SimulationController.COMPLETION, "SWITCH_END", -1, switchToken);
         return;
      }
      switchPaid = false;
      ready.remove(candidate);
      ageTokens[candidate.getInputOrder()]++;
      candidate.addWaiting(time - candidate.getReadySince());
      if(candidate.getStartTime() < 0)
         candidate.setStartTime(time);
      candidate.addDispatch();
      transition(candidate, "RUNNING", time, "Dispatch");
      running = candidate;
      status = "RUNNING";
      runToken++;
      int length = candidate.getRemaining();
      if(!candidate.isIoDone() && candidate.getIoAfter() > 0)
         length = Math.min(length, candidate.getIoAfter() - (candidate.getBurst() - candidate.getRemaining()));
      if(config.get("policy").equals("RR"))
         length = Math.min(length, timeConfig("quantum"));
      ProcessRequest request = nextRequest(candidate);
      if(request != null)
         length = Math.min(length, request.cpuTime - (candidate.getBurst() - candidate.getRemaining()));
      controller.schedule(this, time + length, SimulationController.COMPLETION,
         "RUN_END", candidate.getInputOrder(), runToken);
   }

   private void finishSlice(SimProcess process, int time){
      running = null;
      previousPid = process.getPid();
      if(process.getRemaining() == 0){
         process.setCompletionTime(time);
         transition(process, "TERMINATED", time, "CPU work complete");
         if(controller.getManager("Memory") instanceof MemoryManager)
            ((MemoryManager) controller.getManager("Memory")).releaseProcess(process.getPid());
      } else if(nextRequest(process) != null
                && nextRequest(process).cpuTime == process.getBurst() - process.getRemaining()){
         ProcessRequest request = nextRequest(process);
         request.issued = true;
         process.setBlockedSince(time);
         externalWait.put(process.getPid(), request.kind);
         transition(process, "BLOCKED", time, request.kind + " request: " + request.value);
         String pid = process.getPid();
         String user = process.getUser();
         boolean accepted = true;
         if(request.kind.equals("memory"))
            ((MemoryManager) controller.getManager("Memory")).requestReference(pid, user, MemoryManager.parseAddress(request.value));
         else if(request.kind.equals("file"))
            accepted = ((FileManager) controller.getManager("File")).requestCommand(pid, user, request.value);
         else if(request.kind.equals("device"))
            accepted = ((DeviceManager) controller.getManager("Device")).request(pid, user, request.value);
         else if(request.kind.equals("network"))
            accepted = ((NetworkManager) controller.getManager("Network")).request(pid, user, request.value);
         else if(request.kind.equals("parallel"))
            accepted = ((ParallelManager) controller.getManager("Parallel")).startJob(pid, request.value);
         if(!accepted) completeExternalRequest(pid, request.kind);
      } else if(!process.isIoDone() && process.getIoAfter() > 0
                && process.getBurst() - process.getRemaining() == process.getIoAfter()){
         process.setIoDone(true);
         process.setBlockedSince(time);
         transition(process, "BLOCKED", time, "Simulated I/O request");
         controller.schedule(this, time + process.getIoDuration(), SimulationController.COMPLETION,
            "UNBLOCK", process.getInputOrder(), 0);
      } else {
         controller.schedule(this, time, SimulationController.REQUEUE, "REQUEUE",
            process.getInputOrder(), runToken);
      }
      boolean done = true;
      for(int i = 0; i < processes.size(); i++){
         if(!processes.get(i).getState().equals("TERMINATED"))
            done = false;
      }
      if(done)
         status = "COMPLETE";
      scheduleDecision(time);
   }

   // account the open interval before processing events at its right endpoint
   public void advanceTo(int time){
      if(!started || processes.isEmpty() || status.equals("COMPLETE"))
         return;
      int elapsed = time - lastTime;
      if(elapsed <= 0)
         return;
      queueArea += (long) ready.size() * elapsed;
      String label = "IDLE";
      if(running != null){
         running.setRemaining(running.getRemaining() - elapsed);
         usefulTime += elapsed;
         label = running.getPid();
      } else if(switching){
         switchTime += elapsed;
         label = "CS";
      } else {
         idleTime += elapsed;
      }
      if(!gantt.isEmpty() && gantt.get(gantt.size() - 1).getLabel().equals(label)
         && gantt.get(gantt.size() - 1).getEnd() == lastTime){
         gantt.get(gantt.size() - 1).setEnd(time);
      } else {
         gantt.add(new GanttSlice(label, lastTime, time));
      }
      lastTime = time;
   }

   private void ensureController(){
      if(controller == null){
         SimulationController local = new SimulationController(clock, log);
         local.addManager(this);
      }
   }

   public void step(int time){
      if(time < 0)
         throw new IllegalArgumentException("Time cannot be negative");
      ensureController();
      controller.setStopTime(time);
      controller.runToEnd();
   }

   public void run(int stopTime){
      ensureController();
      controller.setStopTime(stopTime);
      controller.runToEnd();
   }

   public ProcessManager compare(String policy, int stopTicks, long seed){
      String problem = integrationProblem();
      if(!problem.isEmpty())
         throw new IllegalStateException(problem);
      if(controller != null && controller.getManager("Security") != null){
         try {
            SimulationController replay = engine.ScenarioFile.restore(engine.ScenarioFile.capture(controller));
            ProcessManager cpu = (ProcessManager) replay.getManager("Process");
            HashMap<String, String> settings = new HashMap<String, String>();
            settings.put("policy", policy);
            if(!cpu.configure(settings)) throw new IllegalArgumentException(cpu.validate().toString());
            replay.setSeed(seed);
            replay.setStopTime(stopTicks);
            replay.reset();
            replay.runToEnd();
            return cpu;
         } catch(java.io.IOException exception){
            throw new IllegalArgumentException(exception.getMessage(), exception);
         }
      }
      SimulationController copyController = new SimulationController();
      ProcessManager copy = new ProcessManager(copyController.getLog(), copyController.getClock());
      copyController.addManager(copy);
      // Integrated comparisons keep the same memory/file settings and requests.
      if(!requests.isEmpty()){
         MemoryManager memory = new MemoryManager(copyController.getLog(), copyController.getClock());
         FileManager files = new FileManager(copyController.getLog(), copyController.getClock());
         copyController.addManager(memory);
         copyController.addManager(files);
         if(!memory.configure(managerSettings(controller.getManager("Memory")))
            || !files.configure(managerSettings(controller.getManager("File"))))
            throw new IllegalArgumentException("Cannot copy integrated manager settings");
         for(int i = 0; i < requests.size(); i++){
            ProcessRequest request = requests.get(i);
            copy.requests.add(new ProcessRequest(request.pid, request.cpuTime, request.kind, request.value));
         }
      }
      for(int i = 0; i < processes.size(); i++)
         copy.processes.add(processes.get(i).copyInput());
      copy.loaded = loaded;
      copy.loadedFile = loadedFile;
      HashMap<String, String> settings = new LinkedHashMap<String, String>(config);
      settings.put("policy", policy);
      if(!copy.configure(settings))
         throw new IllegalArgumentException(copy.validate().toString());
      if(controller != null)
         copyController.setScenarioName(controller.getScenarioName());
      else
         copyController.setScenarioName(loadedFile);
      copyController.setSeed(seed);
      copyController.setStopTime(stopTicks);
      copyController.reset();
      copyController.runToEnd();
      return copy;
   }

   private HashMap<String, String> managerSettings(engine.Manager manager){
      HashMap<String, String> values = new HashMap<String, String>();
      if(manager == null) return values;
      String[] keys = manager.getConfigKeys();
      for(int i = 0; i < keys.length; i++) values.put(keys[i], manager.getConfigValue(keys[i]));
      return values;
   }

   // retained for older callers; it cannot change live process objects
   public ArrayList<GanttSlice> fcfsPreview(){
      return compare("FCFS", 1100000000, 42).getGantt();
   }

   public ArrayList<GanttSlice> getGantt(){
      ArrayList<GanttSlice> result = new ArrayList<GanttSlice>();
      for(int i = 0; i < gantt.size(); i++){
         GanttSlice slice = gantt.get(i);
         result.add(new GanttSlice(slice.getLabel(), slice.getStart(), slice.getEnd()));
      }
      return result;
   }

   public ArrayList<SimEvent> getEvents(){
      return new ArrayList<SimEvent>(log.getAll());
   }

   public String[] getStateHeaders(){
      return new String[]{"Time (ms)", "PID", "Previous state", "New state", "Reason"};
   }

   public ArrayList<String[]> getStateRows(){
      ArrayList<String[]> result = new ArrayList<String[]>();
      for(int i = 0; i < stateRows.size(); i++)
         result.add(stateRows.get(i).clone());
      return result;
   }

   public String[] getResultHeaders(){
      return new String[]{"PID", "Arrival (ms)", "Burst (ms)", "Start (ms)", "Completion (ms)",
         "Turnaround (ms)", "Waiting (ms)", "Response (ms)", "Dispatches", "Preemptions", "Final state"};
   }

   private int waitingAt(SimProcess process){
      int value = process.getWaiting();
      if(process.getState().equals("READY"))
         value += lastTime - process.getReadySince();
      return value;
   }

   public ArrayList<String[]> getResultRows(){
      ArrayList<String[]> result = new ArrayList<String[]>();
      for(int i = 0; i < processes.size(); i++){
         SimProcess process = processes.get(i);
         String start = "-";
         String completion = "-";
         String turnaround = "-";
         String response = "-";
         if(process.getStartTime() >= 0){
            start = SimTime.format(process.getStartTime());
            response = SimTime.format(process.getStartTime() - process.getArrival());
         }
         if(process.getCompletionTime() >= 0){
            completion = SimTime.format(process.getCompletionTime());
            turnaround = SimTime.format(process.getCompletionTime() - process.getArrival());
         }
         result.add(new String[]{process.getPid(), SimTime.format(process.getArrival()),
            SimTime.format(process.getBurst()), start, completion, turnaround,
            SimTime.format(waitingAt(process)), response, "" + process.getDispatchCount(),
            "" + process.getPreemptionCount(), process.getState()});
      }
      return result;
   }

   // averages use completed processes only, with times returned in milliseconds
   public double average(String which){
      long total = 0;
      int count = 0;
      for(int i = 0; i < processes.size(); i++){
         SimProcess process = processes.get(i);
         if(process.getCompletionTime() < 0)
            continue;
         if(which.equals("turnaround"))
            total += process.getCompletionTime() - process.getArrival();
         else if(which.equals("waiting"))
            total += process.getWaiting();
         else
            total += process.getStartTime() - process.getArrival();
         count++;
      }
      if(count == 0)
         return 0;
      return total / (10.0 * count);
   }

   private String number(double value){
      return String.format(Locale.ROOT, "%.4f", value);
   }

   public HashMap<String, String> metrics(){
      HashMap<String, String> result = new LinkedHashMap<String, String>();
      int completed = 0;
      int dispatches = 0;
      int preemptions = 0;
      for(int i = 0; i < processes.size(); i++){
         SimProcess process = processes.get(i);
         if(process.getState().equals("TERMINATED"))
            completed++;
         dispatches += process.getDispatchCount();
         preemptions += process.getPreemptionCount();
      }
      result.put("processes (count)", "" + processes.size());
      result.put("completed (count)", "" + completed);
      result.put("ready queue (count)", "" + ready.size());
      result.put("maximum ready queue (count)", "" + maxQueueLength);
      result.put("average ready queue (count)", number(lastTime == 0 ? 0 : queueArea / (double) lastTime));
      result.put("elapsed time (ms)", SimTime.format(lastTime));
      result.put("useful CPU time (ms)", SimTime.format(usefulTime));
      result.put("idle time (ms)", SimTime.format(idleTime));
      result.put("context-switch overhead (ms)", SimTime.format(switchTime));
      result.put("useful CPU utilization (%)", number(lastTime == 0 ? 0 : 100.0 * usefulTime / lastTime));
      result.put("throughput (processes/ms)", number(lastTime == 0 ? 0 : completed * 10.0 / lastTime));
      result.put("average turnaround (ms)", number(average("turnaround")));
      result.put("average waiting (ms)", number(average("waiting")));
      result.put("average response (ms)", number(average("response")));
      result.put("dispatches (count)", "" + dispatches);
      result.put("preemptions (count)", "" + preemptions);
      result.put("time unit", "1 tick = 0.1 ms");
      result.put("average population", "completed processes only");
      return result;
   }

   public String[] getTableHeaders(){
      return new String[]{"PID", "Arrival (ms)", "Burst (ms)", "Priority", "State",
         "Remaining (ms)", "I/O after (ms)", "I/O duration (ms)"};
   }

   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < processes.size(); i++){
         SimProcess process = processes.get(i);
         rows.add(new String[]{process.getPid(), SimTime.format(process.getArrival()),
            SimTime.format(process.getBurst()), "" + process.getPriority(), process.getState(),
            SimTime.format(process.getRemaining()), SimTime.format(process.getIoAfter()),
            SimTime.format(process.getIoDuration())});
      }
      return rows;
   }

   public String export(String format){
      if(!format.equalsIgnoreCase("csv"))
         return "Only csv export is supported.";
      StringBuilder result = new StringBuilder(String.join(",", getResultHeaders()) + "\n");
      ArrayList<String[]> rows = getResultRows();
      for(int i = 0; i < rows.size(); i++)
         result.append(String.join(",", rows.get(i))).append("\n");
      return result.toString();
   }
}
