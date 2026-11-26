/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Multicore Task Scheduling and Synchronization
*/
package managers;

import engine.BaseManager;
import engine.EventLog;
import engine.EventParticipant;
import engine.ScheduledEvent;
import engine.SimClock;
import engine.SimTime;
import engine.SimulationController;
import model.ParallelTask;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;

public class ParallelManager extends BaseManager implements EventParticipant {
   public static final String HEADER = "task,job,user,arrival_ms,priority,dependencies,actions";
   private ArrayList<ParallelTask> tasks = new ArrayList<ParallelTask>();
   private ArrayList<String> input = new ArrayList<String>();
   private final ArrayList<String[]> history = new ArrayList<String[]>();
   private final ArrayList<String[]> spans = new ArrayList<String[]>();
   private final HashMap<String, Resource> resources = new LinkedHashMap<String, Resource>();
   private final HashMap<String, String> parentProcesses = new LinkedHashMap<String, String>();
   private SimulationController controller;
   private final int[] busy = new int[4], overhead = new int[4], active = new int[4], from = new int[4];
   private final String[] activity = new String[4];
   private int previous, start, end, counter, writes, done, order, syncWaits;
   private long createLatency, messageLatency;
   private boolean dispatchPending;
   private String deadlock = "";

   private static class Resource {
      ArrayList<Integer> owners = new ArrayList<Integer>();
      ArrayList<Integer> waiters = new ArrayList<Integer>();
   }

   public ParallelManager(EventLog log, SimClock clock){
      super("Parallel", log, clock);
      config.put("policy", "Global ready queue");
      config.put("cores", "2");
      config.put("mode", "standalone");
      config.put("permits", "1");
      config.put("createMs", "0");
      config.put("scheduleMs", "0");
      config.put("syncMs", "0");
      config.put("messageMs", "0");
      reset();
   }

   public void bindController(SimulationController value){
      controller = value;
      clock = value.getClock();
      log = value.getLog();
   }
   public String[] getPolicies(){ return new String[]{"Global ready queue", "Static round robin"}; }
   public boolean hasJob(String job){
      for(ParallelTask task : tasks) if(task.job.equals(job)) return true;
      return false;
   }

   public boolean configure(HashMap<String,String> changes){
      errors.clear();
      HashMap<String,String> next = new LinkedHashMap<String,String>(config);
      try {
         if(changes == null) throw new IllegalArgumentException("Missing settings");
         for(String key : changes.keySet()){
            if(!config.containsKey(key) || changes.get(key) == null) throw new IllegalArgumentException("Unknown parallel setting " + key);
            next.put(key, changes.get(key).trim());
         }
         if(!isPolicy(next.get("policy"))) throw new IllegalArgumentException("Unknown parallel policy");
         int cores = Integer.parseInt(next.get("cores"));
         if(cores != 1 && cores != 2 && cores != 4) throw new IllegalArgumentException("Select 1, 2 or 4 cores");
         int permits = Integer.parseInt(next.get("permits"));
         if(permits < 1 || permits > 128) throw new IllegalArgumentException("Semaphore permits must be 1 through 128");
         if(!next.get("mode").equals("standalone") && !next.get("mode").equals("process")) throw new IllegalArgumentException("Parallel mode must be standalone or process");
         for(String key : new String[]{"createMs","scheduleMs","syncMs","messageMs"}){
            if(SimTime.parseMillis(next.get(key)) > 10000) throw new IllegalArgumentException("Overhead limit is 1000 ms per operation");
         }
      } catch(IllegalArgumentException ex){
         errors.add(ex.getMessage());
         return false;
      }
      config = next;
      reset();
      return true;
   }

   public boolean load(String path){
      errors.clear();
      try {
         Path file = Path.of(path).toRealPath();
         if(!file.startsWith(Path.of("data").toRealPath()) || Files.size(file) > 250000)
            throw new IllegalArgumentException("Choose a parallel CSV under data, at most 250000 bytes");
         return loadText(Files.readString(file, StandardCharsets.UTF_8), path);
      } catch(Exception ex){
         errors.add("Parallel input: " + ex.getMessage());
         return false;
      }
   }

   public boolean loadLines(java.util.List<String> lines, String path){
      errors.clear();
      ArrayList<ParallelTask> next = new ArrayList<ParallelTask>();
      ArrayList<String> text = new ArrayList<String>();
      try {
         for(String raw : lines){
            String line = raw.trim();
            if(line.isEmpty() || line.startsWith("#")) continue;
            if(text.isEmpty()){
               if(!line.equals(HEADER)) throw new IllegalArgumentException("Expected header " + HEADER);
            } else {
               if(next.size() == 128) throw new IllegalArgumentException("At most 128 parallel tasks");
               next.add(new ParallelTask(line));
            }
            text.add(line);
         }
         if(next.isEmpty()) throw new IllegalArgumentException("At least one parallel task is required");
         ParallelTask.checkDependencies(next);
      } catch(IllegalArgumentException ex){
         errors.add("Parallel input row " + (text.size() + 1) + ": " + ex.getMessage());
         return false;
      }
      tasks = next;
      input = text;
      inputSource = String.join("\n", text) + "\n";
      loadedFile = path;
      loaded = true;
      reset();
      return true;
   }

   public void reset(){
      if(controller != null && controller.isInitialized() && !controller.isResetting()){
         controller.reset();
         return;
      }
      super.reset();
      for(ParallelTask task : tasks) task.reset();
      resources.clear();
      parentProcesses.clear();
      spans.clear();
      history.clear();
      Arrays.fill(active, -1);
      Arrays.fill(activity, "Idle");
      Arrays.fill(busy, 0);
      Arrays.fill(overhead, 0);
      Arrays.fill(from, 0);
      previous = end = counter = writes = order = done = syncWaits = 0;
      start = -1;
      createLatency = messageLatency = 0;
      dispatchPending = false;
      deadlock = "";
      status = loaded ? "READY" : "NOT LOADED";
   }

   public void initializeEvents(){
      if(config.get("mode").equals("standalone")){
         for(int i = 0; i < tasks.size(); i++) activate(i, SimulationController.ARRIVAL);
      }
   }

   private void activate(int i, int sameTimePhase){
      ParallelTask task = tasks.get(i);
      if(start < 0) start = clock.getTime();
      end = clock.getTime();
      status = "ACTIVE";
      task.state = "PENDING";
      int time = Math.addExact(clock.getTime(), task.arrival);
      int phase = time == clock.getTime() ? sameTimePhase : SimulationController.ARRIVAL;
      controller.schedule(this, time, phase, "ARRIVE", i, 0);
   }

   // A process request starts the named job once. Its task arrivals are relative to this call.
   public boolean startJob(String pid, String job){
      if(controller == null || !config.get("mode").equals("process") || !hasJob(job)) return false;
      // A child cannot submit I/O with a different identity from its parent.
      if(!(controller.getManager("Process") instanceof ProcessManager)) return false;
      String user = "";
      for(model.SimProcess process : ((ProcessManager) controller.getManager("Process")).getProcesses())
         if(process.getPid().equals(pid)) user = process.getUser();
      for(ParallelTask task : tasks){
         if(task.job.equals(job) && !task.user.equals(user)){
            logEvent("JOB_DENIED", job, "fork", "NEW", "NEW", "DENIED", 0, "Parent and task principals must match");
            return false;
         }
      }
      for(ParallelTask task : tasks) if(task.job.equals(job) && !task.state.equals("NEW")) return false;
      parentProcesses.put(job, pid);
      for(int i = 0; i < tasks.size(); i++) if(tasks.get(i).job.equals(job)) activate(i, SimulationController.SCHEDULING);
      logEvent("JOB_START", job, "fork", "NEW", "PENDING", "OK", 0, "Requested by process " + pid);
      return true;
   }

   public boolean isEventValid(ScheduledEvent event){ return true; }
   public void step(int time){ run(time); }
   public void run(int stop){
      if(controller == null){
         SimulationController own = new SimulationController(clock, log);
         own.addManager(this);
      }
      controller.setStopTime(stop);
      controller.runToEnd();
   }

   public void advanceTo(int time){
      int elapsed = time - previous;
      for(int c = 0; c < configInt("cores"); c++){
         if(activity[c].equals("CPU")) busy[c] += elapsed;
         else if(!activity[c].equals("Idle")) overhead[c] += elapsed;
      }
      for(ParallelTask task : tasks){
         if(task.state.equals("CREATING")) createLatency += elapsed;
         else if(task.state.equals("COMMUNICATING")) messageLatency += elapsed;
      }
      previous = time;
      if(started() && !terminal()) end = time;
   }

   private boolean started(){
      for(ParallelTask task : tasks) if(!task.state.equals("NEW")) return true;
      return false;
   }

   private boolean terminal(){
      for(ParallelTask task : tasks){
         if(!task.state.equals("DONE") && !task.state.equals("NEW") && !task.state.equals("ERROR") && !task.state.equals("DEADLOCK")) return false;
      }
      return true;
   }

   private int cost(String key){ return SimTime.parseMillis(config.get(key)); }
   private void event(int i, int delay, String type){
      controller.schedule(this, Math.addExact(clock.getTime(), delay), SimulationController.COMPLETION, type, i, 0);
   }
   private void dispatchSoon(){
      if(!dispatchPending){
         dispatchPending = true;
         controller.schedule(this, clock.getTime(), SimulationController.SCHEDULING, "DISPATCH", -1, 0);
      }
   }

   private void note(ParallelTask task, String action, String detail){
      history.add(new String[]{SimTime.format(clock.getTime()), task.id, action, detail});
      String result = "OK";
      if(action.equals("ERROR") || action.equals("DEADLOCK") || action.equals("REQUEST_ERROR")) result = "ERROR";
      if(action.equals("DENIED")) result = "DENIED";
      logEvent("TASK_" + action, task.id, action, "-", task.state, result, 0, detail);
   }

   public void handleEvent(ScheduledEvent ev){
      if(ev.type.equals("DISPATCH")){
         dispatchPending = false;
         dispatch();
         return;
      }
      ParallelTask task = tasks.get(ev.entity);
      int i = ev.entity;
      if(ev.type.equals("ARRIVE")){
         task.state = "CREATING";
         note(task, "CREATE", "job " + task.job + ", creation latency " + config.get("createMs") + " ms");
         if(cost("createMs") > 0) event(i, cost("createMs"), "CREATED");
         else created(i);
      } else if(ev.type.equals("CREATED")){
         created(i);
      } else if(ev.type.equals("MESSAGE")){
         ready(task, "dependency results arrived");
      } else {
         // End of a CPU or scheduling/synchronization interval.
         slice(task.core, "Idle");
         execute(i);
      }
   }

   private void created(int i){
      tasks.get(i).state = "DEPENDENCIES";
      checkParents(i);
   }

   private void checkParents(int i){
      ParallelTask task = tasks.get(i);
      if(!task.state.equals("DEPENDENCIES")) return;
      for(String parent : task.dependencies){
         ParallelTask source = tasks.get(indexOf(parent));
         if(source.state.equals("ERROR") || source.state.equals("DEADLOCK")){
            fail(i, "dependency failed: " + parent);
            return;
         }
         if(!source.state.equals("DONE")) return;
      }
      if(!task.dependencies.isEmpty() && cost("messageMs") > 0){
         task.state = "COMMUNICATING";
         note(task, "MESSAGE", "dependency transfer " + config.get("messageMs") + " ms");
         event(i, cost("messageMs"), "MESSAGE");
      } else ready(task, "parents satisfied");
   }

   private int indexOf(String id){
      for(int i = 0; i < tasks.size(); i++) if(tasks.get(i).id.equals(id)) return i;
      return -1;
   }

   private void ready(ParallelTask task, String reason){
      task.state = "READY";
      task.waiting = "";
      task.readyOrder = order++;
      note(task, "READY", reason);
      dispatchSoon();
   }

   private void dispatch(){
      int cores = configInt("cores");
      for(int c = 0; c < cores; c++){
         if(active[c] >= 0) continue;
         int best = -1;
         for(int i = 0; i < tasks.size(); i++){
            ParallelTask task = tasks.get(i);
            if(!task.state.equals("READY")) continue;
            if(config.get("policy").equals("Static round robin") && i % cores != c) continue;
            if(best < 0 || task.priority < tasks.get(best).priority ||
               (task.priority == tasks.get(best).priority && task.readyOrder < tasks.get(best).readyOrder)) best = i;
         }
         if(best < 0) continue;
         ParallelTask task = tasks.get(best);
         active[c] = best;
         task.core = task.lastCore = c;
         task.state = "RUNNING";
         note(task, "DISPATCH", "core " + c);
         if(cost("scheduleMs") > 0) timed(best, "Scheduling", cost("scheduleMs"));
         else execute(best);
      }
   }

   private void slice(int core, String next){
      if(core < 0) return;
      if(clock.getTime() > from[core] && !activity[core].equals("Idle")){
         spans.add(new String[]{"" + core, tasks.get(active[core]).id, activity[core], "" + from[core], "" + clock.getTime()});
      }
      activity[core] = next;
      from[core] = clock.getTime();
   }

   private void timed(int i, String kind, int ticks){
      slice(tasks.get(i).core, kind);
      event(i, ticks, "CONTINUE");
   }

   private void releaseCore(ParallelTask task){
      if(task.core < 0) return;
      slice(task.core, "Idle");
      active[task.core] = -1;
      task.core = -1;
      dispatchSoon();
   }

   private void execute(int i){
      ParallelTask task = tasks.get(i);
      if(task.grantPending){
         task.grantPending = false;
         if(cost("syncMs") > 0){ timed(i, "Synchronization", cost("syncMs")); return; }
      }
      while(task.index < task.actions.size()){
         String op = task.actions.get(task.index);
         String arg = task.arguments.get(task.index++);
         if(op.equals("cpu")){
            timed(i, "CPU", SimTime.parseMillis(arg));
            return;
         } else if(op.equals("read")){
            task.savedCounter = counter;
            task.readCounter = true;
            note(task, "READ", "counter = " + counter);
         } else if(op.equals("write")){
            if(!task.readCounter){ fail(i, "write without a counter read"); return; }
            counter = task.savedCounter + 1;
            writes++;
            task.readCounter = false;
            note(task, "WRITE", "counter = " + counter + ", completed increments = " + writes);
         } else if(op.equals("lock") || op.equals("wait")){
            if(!acquire(i, (op.equals("lock") ? "mutex/" : "sem/") + arg)) return;
         } else if(op.equals("unlock") || op.equals("signal")){
            String key = (op.equals("unlock") ? "mutex/" : "sem/") + arg;
            if(!release(i, key)){ fail(i, "release without ownership: " + key); return; }
         } else {
            external(i, op, arg);
            return;
         }
         if(cost("syncMs") > 0){ timed(i, "Synchronization", cost("syncMs")); return; }
      }
      for(String key : resources.keySet()){
         if(resources.get(key).owners.contains(i)){ fail(i, "task ended holding " + key); return; }
      }
      if(controller.getManager("Memory") instanceof MemoryManager)
         ((MemoryManager) controller.getManager("Memory")).releaseProcess("task:" + task.id);
      task.state = "DONE";
      task.completion = clock.getTime();
      done++;
      note(task, "COMPLETE", "job " + task.job);
      releaseCore(task);
      settleJob(task.job);
   }

   private void settleJob(String job){
      for(int j = 0; j < tasks.size(); j++) if(tasks.get(j).job.equals(job)) checkParents(j);
      boolean finished = true;
      boolean failed = false;
      for(ParallelTask task : tasks){
         if(!task.job.equals(job)) continue;
         if(task.state.equals("ERROR") || task.state.equals("DEADLOCK")) failed = true;
         else if(!task.state.equals("DONE")) finished = false;
      }
      if(finished && parentProcesses.containsKey(job)){
         String pid = parentProcesses.remove(job);
         logEvent("JOB_JOIN", job, "join", "ACTIVE", failed ? "FAILED" : "DONE", failed ? "ERROR" : "OK", 0, "Wake process " + pid);
         if(controller.getManager("Process") instanceof ProcessManager)
            ((ProcessManager) controller.getManager("Process")).completeExternalRequest(pid, "parallel");
      }
      updateStatus();
   }

   private void updateStatus(){
      if(!deadlock.isEmpty()) status = "DEADLOCK";
      else {
         for(ParallelTask task : tasks) if(task.state.equals("ERROR")){ status = "ERROR"; return; }
         status = terminal() ? "COMPLETE" : "ACTIVE";
      }
   }

   private boolean acquire(int i, String key){
      Resource resource = resources.get(key);
      if(resource == null){ resource = new Resource(); resources.put(key, resource); }
      ParallelTask task = tasks.get(i);
      if(resource.owners.contains(i)){ fail(i, "repeated acquisition: " + key); return false; }
      int limit = key.startsWith("mutex/") ? 1 : configInt("permits");
      if(resource.owners.size() < limit){
         resource.owners.add(i);
         note(task, "ACQUIRE", key);
         return true;
      }
      resource.waiters.add(i);
      syncWaits++;
      task.waiting = key;
      task.state = "WAITING";
      note(task, "WAIT", key);
      releaseCore(task);
      detectDeadlock();
      return false;
   }

   private boolean release(int i, String key){
      Resource resource = resources.get(key);
      if(resource == null || !resource.owners.remove(Integer.valueOf(i))) return false;
      note(tasks.get(i), "RELEASE", key);
      if(!resource.waiters.isEmpty()){
         int next = resource.waiters.remove(0);
         resource.owners.add(next);
         tasks.get(next).grantPending = true;
         note(tasks.get(next), "ACQUIRE", key + " (FIFO handoff)");
         ready(tasks.get(next), key + " released");
      }
      return true;
   }

   // A multiple-permit semaphore is stuck only if every current holder is stuck.
   // Repeatedly remove tasks which can run, or whose wait can eventually be satisfied.
   private void detectDeadlock(){
      ArrayList<Integer> stuck = new ArrayList<Integer>();
      for(int i = 0; i < tasks.size(); i++){
         String state = tasks.get(i).state;
         if(state.equals("WAITING") || state.equals("DEADLOCK")) stuck.add(i);
      }
      boolean changed;
      do {
         changed = false;
         for(int pos = stuck.size() - 1; pos >= 0; pos--){
            Resource resource = resources.get(tasks.get(stuck.get(pos)).waiting);
            if(!stuck.containsAll(resource.owners)){
               stuck.remove(pos);
               changed = true;
            }
         }
      } while(changed);
      if(stuck.isEmpty()) return;
      boolean newWait = false;
      for(int i : stuck) if(tasks.get(i).state.equals("WAITING")) newWait = true;
      if(!newWait) return;
      StringBuilder reason = new StringBuilder();
      for(int i : stuck){
         ParallelTask task = tasks.get(i);
         if(reason.length() > 0) reason.append("; ");
         reason.append(task.id).append(" waits for ").append(task.waiting).append(" held by ");
         for(int owner : resources.get(task.waiting).owners) reason.append(tasks.get(owner).id).append(' ');
         task.state = "DEADLOCK";
      }
      deadlock = reason.toString().trim();
      status = "DEADLOCK";
      for(int i : stuck) note(tasks.get(i), "DEADLOCK", deadlock);
      for(int i : stuck) settleJob(tasks.get(i).job);
   }

   private void fail(int i, String detail){
      ParallelTask task = tasks.get(i);
      task.state = "ERROR";
      note(task, "ERROR", detail);
      if(controller.getManager("Memory") instanceof MemoryManager)
         ((MemoryManager) controller.getManager("Memory")).releaseProcess("task:" + task.id);
      releaseCore(task);
      for(String key : resources.keySet()) if(resources.get(key).owners.contains(i)) release(i, key);
      settleJob(task.job);
   }

   private void external(int i, String kind, String value){
      ParallelTask task = tasks.get(i);
      String service = Character.toUpperCase(kind.charAt(0)) + kind.substring(1);
      if(controller.getManager(service) == null || !controller.getManager(service).getConfigValue("mode").equals("process")){
         fail(i, service + " must be attached in process mode");
         return;
      }
      task.state = "BLOCKED";
      task.waiting = kind;
      note(task, "REQUEST", kind + " " + value);
      releaseCore(task);
      boolean accepted = false;
      try {
         if(kind.equals("device") && controller.getManager("Device") instanceof DeviceManager)
            accepted = ((DeviceManager) controller.getManager("Device")).requestParallel(task.id, task.user, value);
         if(kind.equals("network") && controller.getManager("Network") instanceof NetworkManager)
            accepted = ((NetworkManager) controller.getManager("Network")).requestParallel(task.id, task.user, value);
         if(kind.equals("memory") && controller.getManager("Memory") instanceof MemoryManager)
            accepted = ((MemoryManager) controller.getManager("Memory")).requestParallel(task.id, task.user, MemoryManager.parseAddress(value));
         if(kind.equals("file") && controller.getManager("File") instanceof FileManager)
            accepted = ((FileManager) controller.getManager("File")).requestParallel(task.id, task.user, value);
      } catch(IllegalArgumentException ex){
         note(task, "REQUEST_ERROR", ex.getMessage());
      }
      if(!accepted){
         note(task, "DENIED", "request declined: " + kind);
         completeExternalRequest(task.id, kind);
      }
   }

   public void completeExternalRequest(String id, String kind){
      int i = indexOf(id);
      if(i < 0) return;
      ParallelTask task = tasks.get(i);
      if(task.state.equals("BLOCKED") && task.waiting.equals(kind)) ready(task, kind + " service returned");
   }



   public boolean loadText(String text, String label){
      if(text == null || text.length() > 250000){ errors.clear(); errors.add("Missing or oversized parallel input"); return false; }
      if(text.startsWith("\uFEFF")) text = text.substring(1);
      if(!loadLines(Arrays.asList(text.split("\\R")), label)) return false;
      inputSource = text;
      return true;
   }
   public boolean loadScenarioInput(String source, String extension){ return loadText(source, "scenario/Parallel.csv"); }

   public int getCoreCount(){ return configInt("cores"); }
   public int getEndTicks(){ return end; }
   public int getStartTicks(){ return Math.max(0, start); }
   public int getElapsedTicks(){ return end - getStartTicks(); }
   public int usefulTicks(int core){ return busy[core]; }
   public int overheadTicks(int core){ return overhead[core]; }
   public String getDeadlock(){ return deadlock; }
   public int getCounter(){ return counter; }
   public int getWrites(){ return writes; }
   public int getDone(){ return done; }
   public ArrayList<String[]> getHistoryRows(){ return new ArrayList<String[]>(history); }
   public String[] getHistoryHeaders(){ return new String[]{"Time (ms)","Task","Action","Detail"}; }
   public ArrayList<String[]> getGanttRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>(spans);
      for(int c = 0; c < getCoreCount(); c++){
         if(active[c] >= 0 && !activity[c].equals("Idle") && clock.getTime() > from[c]){
            rows.add(new String[]{"" + c,tasks.get(active[c]).id,activity[c],"" + from[c],"" + clock.getTime()});
         }
      }
      return rows;
   }

   public String[] getTableHeaders(){
      return new String[]{"Task","Job","User","Arrival (ms)","Work (ms)","Priority","Depends on","State","Assigned core","Completion (ms)","Waiting on"};
   }
   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(ParallelTask t : tasks){
         rows.add(new String[]{t.id, t.job, t.user, SimTime.format(t.arrival), SimTime.format(t.work), "" + t.priority,
            String.join(" ", t.dependencies),t.state,t.lastCore < 0 ? "-" : "" + t.lastCore,
            t.completion < 0 ? "-" : SimTime.format(t.completion),t.waiting});
      }
      return rows;
   }
   private static String decimal(double n){ return String.format(Locale.ROOT, "%.3f", n); }

   public HashMap<String,String> metrics(){
      HashMap<String,String> values = new LinkedHashMap<String,String>();
      int cores = getCoreCount(), elapsed = getElapsedTicks();
      int min = Integer.MAX_VALUE, max = 0;
      long totalBusy = 0, totalOverhead = 0;
      for(int c = 0; c < cores; c++){
         totalBusy += busy[c];
         totalOverhead += overhead[c];
         min = Math.min(min, busy[c]);
         max = Math.max(max, busy[c]);
         values.put("core " + c + " useful utilization (%)", decimal(elapsed == 0 ? 0 : 100.0 * busy[c] / elapsed));
      }
      values.put("tasks complete", done + "/" + tasks.size());
      values.put("elapsed (ms)", SimTime.format(elapsed));
      values.put("throughput (tasks/ms)", decimal(elapsed == 0 ? 0 : 10.0 * done / elapsed));
      values.put("useful core time (ms)", decimal(totalBusy / 10.0));
      values.put("core overhead (ms)", decimal(totalOverhead / 10.0));
      values.put("idle core time (ms)", decimal(((long) cores * elapsed - totalBusy - totalOverhead) / 10.0));
      values.put("creation latency (summed task-ms)", decimal(createLatency / 10.0));
      values.put("dependency transfers (summed task-ms)", decimal(messageLatency / 10.0));
      values.put("load imbalance, max-minus-min useful time (ms)", SimTime.format(max - min));
      values.put("shared counter / completed increments", counter + "/" + writes);
      values.put("synchronization waits", "" + syncWaits);
      values.put("deadlock", deadlock.isEmpty() ? "none" : deadlock);
      for(String key : resources.keySet()){
         Resource res = resources.get(key);
         ArrayList<String> owners = new ArrayList<String>();
         ArrayList<String> waiting = new ArrayList<String>();
         for(int n : res.owners) owners.add(tasks.get(n).id);
         for(int n : res.waiters) waiting.add(tasks.get(n).id);
         values.put(key, "owners " + owners + ", waiting " + waiting);
      }
      return values;
   }

   public String[] comparisonHeaders(){
      return new String[]{"Policy","Cores","T1 (ms)","Tp (ms)","Speedup","Efficiency","Throughput (tasks/ms)","Idle core-ms","Overhead core-ms","Imbalance (ms)","Outcome"};
   }

   // Replay the same task input in private controllers; comparisons cannot change a live run.
   public ArrayList<String[]> compare(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      if(input.isEmpty()) return rows;
      boolean shared = config.get("mode").equals("process");
      for(ParallelTask task : tasks){
         for(String op : task.actions){
            if(op.equals("device") || op.equals("network") || op.equals("file") || op.equals("memory")) shared = true;
         }
      }
      for(String policy : getPolicies()){
         int sequential = 0;
         for(int cores : new int[]{1,2,4}){
            SimulationController isolated = new SimulationController();
            ParallelManager copy;
            if(shared){
               if(controller == null || controller.getManager("Process") == null){
                  rows.add(new String[]{"Shared services","-","-","-","-","-","-","-","-","-","Use the integrated controller to compare service requests"});
                  return rows;
               }
               try {
                  isolated = engine.ScenarioFile.restore(engine.ScenarioFile.capture(controller));
               } catch(java.io.IOException ex){
                  rows.add(new String[]{policy,"" + cores,"-","-","-","-","-","-","-","-",ex.getMessage()});
                  return rows;
               }
               copy = (ParallelManager) isolated.getManager("Parallel");
            } else {
               copy = new ParallelManager(isolated.getLog(), isolated.getClock());
               isolated.addManager(copy);
               copy.loadLines(input, loadedFile);
            }
            HashMap<String,String> settings = new LinkedHashMap<String,String>(config);
            settings.put("cores", "" + cores);
            settings.put("policy", policy);
            copy.configure(settings);
            isolated.setStopTime(Integer.MAX_VALUE);
            isolated.runToEnd();
            boolean complete = copy.done == tasks.size();
            int elapsed = copy.getElapsedTicks();
            if(cores == 1 && complete) sequential = elapsed;
            String speed = "-", efficiency = "-";
            if(complete && sequential > 0){
               speed = decimal((double) sequential / elapsed);
               efficiency = decimal((double) sequential / elapsed / cores);
            }
            HashMap<String,String> m = copy.metrics();
            String outcome = copy.getStatus();
            if(complete && copy.writes > copy.counter) outcome = "LOST UPDATE";
            rows.add(new String[]{policy,"" + cores,sequential == 0 ? "-" : SimTime.format(sequential),
               complete ? SimTime.format(elapsed) : "-",speed,efficiency,m.get("throughput (tasks/ms)"),m.get("idle core time (ms)"),
               m.get("core overhead (ms)"),m.get("load imbalance, max-minus-min useful time (ms)"),outcome});
         }
      }
      return rows;
   }
}
