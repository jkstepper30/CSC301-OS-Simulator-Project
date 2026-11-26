/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 3 Memory Manager
*/
package managers;

import engine.BaseManager;
import engine.EventLog;
import engine.EventParticipant;
import engine.ScheduledEvent;
import engine.SimClock;
import engine.SimEvent;
import engine.SimTime;
import engine.SimulationController;
import model.MemoryReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;

// One serialized memory server. A private page is identified by both owner and number.
public class MemoryManager extends BaseManager implements EventParticipant {
   public static final int MAX_REFERENCES = 10000;
   public static final int MAX_FRAMES = 256;

   // input and shared engine
   private ArrayList<MemoryReference> references = new ArrayList<MemoryReference>();
   private SimulationController controller;
   private long generation = 0;

   // frame slots are stable; empty slots contain -1
   private int[] pages;
   private String[] owners;
   private int[] loadedAt;
   private int[] accessedAt;
   private int[] insertionOrder;
   private int[] useOrder;
   private int accessSequence = 0;
   private ArrayList<Request> pending = new ArrayList<Request>();
   private ArrayList<String[]> history = new ArrayList<String[]>();
   private Request active;
   private boolean startScheduled = false;
   private int nextTrace = 0;
   private int submitted = 0;
   private int completed = 0;
   private int hits = 0;
   private int faults = 0;
   private int evictions = 0;
   private int reclaimed;
   private int lastCompletion = 0;
   private long totalService = 0;
   private long totalAccess = 0;
   private long totalQueueWait = 0;

   private static class Request {
      MemoryReference reference;
      int tracePosition;
      int requested;
      int started;
      int finish;
      int frame;
      int evicted = -1;
      String evictedOwner;
      String parallelTask;
      boolean hit;
      boolean fromProcess;

      Request(MemoryReference reference, int tracePosition, int requested, boolean fromProcess){
         this.reference = reference;
         this.tracePosition = tracePosition;
         this.requested = requested;
         this.fromProcess = fromProcess;
      }
   }

   public MemoryManager(EventLog log, SimClock clock){
      super("Memory", log, clock);
      config.put("policy", "FIFO");
      config.put("mode", "trace");
      config.put("addressSpace", "shared");
      config.put("pageSize", "256");
      config.put("frames", "3");
      config.put("faultLatency", "5");
      config.put("accessLatency", "0.1");
      reset();
   }

   // methods
   public String[] getPolicies(){
      return new String[]{"FIFO", "LRU", "Optimal"};
   }

   public ArrayList<MemoryReference> getReferences(){
      return new ArrayList<MemoryReference>(references);
   }

   public SimulationController getController(){
      return controller;
   }

   public void bindController(SimulationController value){
      controller = value;
      clock = value.getClock();
      log = value.getLog();
   }

   public boolean configure(HashMap<String, String> values){
      errors.clear();
      if(values == null){
         errors.add("Configuration is missing");
         return false;
      }
      HashMap<String, String> next = new LinkedHashMap<String, String>(config);
      for(String key : values.keySet()){
         if(!config.containsKey(key))
            errors.add("Unknown setting: " + key);
         else if(values.get(key) == null)
            errors.add("Missing value for " + key);
         else
            next.put(key, values.get(key).trim());
      }
      try {
         if(!isPolicy(next.get("policy")))
            throw new IllegalArgumentException("Choose FIFO, LRU or Optimal");
         if(!next.get("mode").equals("trace") && !next.get("mode").equals("process"))
            throw new IllegalArgumentException("mode must be trace or process");
         if(!next.get("addressSpace").equals("shared") && !next.get("addressSpace").equals("private"))
            throw new IllegalArgumentException("addressSpace must be shared or private");
         if(next.get("mode").equals("process") && next.get("policy").equals("Optimal"))
            throw new IllegalArgumentException("Optimal requires a complete known trace; it is unavailable in process mode");
         int size = Integer.parseInt(next.get("pageSize"));
         int frames = Integer.parseInt(next.get("frames"));
         if(size < 1 || size > 1048576)
            throw new IllegalArgumentException("pageSize must be 1 to 1048576 bytes");
         if(frames < 1 || frames > MAX_FRAMES)
            throw new IllegalArgumentException("frames must be 1 to " + MAX_FRAMES);
         int access = SimTime.parseMillis(next.get("accessLatency"));
         int fault = SimTime.parseMillis(next.get("faultLatency"));
         if(access < 1 || access > 10000 || fault > 10000)
            throw new IllegalArgumentException("accessLatency must be 0.1-1000 ms and faultLatency must be 0-1000 ms");
      } catch (IllegalArgumentException e){
         errors.add(e.getMessage());
      }
      if(!errors.isEmpty())
         return false;
      // recompute from retained inputs, never reread a file during configuration
      ArrayList<MemoryReference> nextReferences = new ArrayList<MemoryReference>();
      int size = Integer.parseInt(next.get("pageSize"));
      for(int i = 0; i < references.size(); i++){
         MemoryReference reference = references.get(i);
         nextReferences.add(new MemoryReference(reference.getIndex(), reference.getRawAddress(),
            reference.getAddress(), reference.getAddress() / size, reference.getPid()));
      }
      config = next;
      references = nextReferences;
      resetRun();
      logEvent("CONFIG", "memory", "configure", "-", "READY", "OK", 0, "Validated memory settings applied");
      return true;
   }

   public int pageNumber(int address){
      if(address < 0)
         throw new IllegalArgumentException("Address cannot be negative");
      return address / configInt("pageSize");
   }

   public static int parseAddress(String text){
      if(text == null)
         return -1;
      String value = text.trim();
      try {
         if(value.matches("0[xX][0-9a-fA-F]+"))
            return Integer.parseInt(value.substring(2), 16);
         if(value.matches("[0-9]+"))
            return Integer.parseInt(value);
      } catch (NumberFormatException e){
         return -1;
      }
      return -1;
   }

   public boolean load(String filePath){
      errors.clear();
      ArrayList<MemoryReference> next = new ArrayList<MemoryReference>();
      try {
         Path path = Path.of(filePath).toAbsolutePath().normalize();
         Path data = Path.of("data").toRealPath();
         if(!path.toRealPath().startsWith(data))
            throw new IllegalArgumentException("Memory traces must be inside data/");
         if(Files.size(path) > 1000000)
            throw new IllegalArgumentException("Trace file exceeds the 1 MB input limit");
         String text = Files.readString(path);
         if(text.startsWith("\uFEFF"))
            text = text.substring(1);
         String[] lines = text.split("\\R");
         for(int i = 0; i < lines.length; i++){
            String line = lines[i];
            int comment = line.indexOf('#');
            if(comment >= 0)
               line = line.substring(0, comment);
            line = line.trim();
            if(line.isEmpty())
               continue;
            String[] parts = line.split("\\s+");
            if(parts.length < 1 || parts.length > 2)
               throw new IllegalArgumentException("Line " + (i + 1) + ": expected address or pid address");
            String pid = "-";
            if(parts.length == 2)
               pid = parts[0];
            if(!pid.matches("[A-Za-z0-9_-]+"))
               throw new IllegalArgumentException("Line " + (i + 1) + ": invalid PID");
            String raw = parts[parts.length - 1];
            int address = parseAddress(raw);
            if(address < 0)
               throw new IllegalArgumentException("Line " + (i + 1) + ": invalid hex or decimal address");
            if(next.size() == MAX_REFERENCES)
               throw new IllegalArgumentException("Trace exceeds " + MAX_REFERENCES + " references");
            next.add(new MemoryReference(next.size() + 1, raw, address, pageNumber(address), pid));
         }
         if(next.isEmpty())
            throw new IllegalArgumentException("Trace has no addresses");
         inputSource = text;
      } catch (Exception e){
         errors.add(e.getMessage() == null ? "Could not read trace" : e.getMessage());
         return false;
      }
      references = next;
      loadedFile = filePath;
      loaded = true;
      resetRun();
      logEvent("LOAD", "trace", "load", "-", "READY", "OK", 0, references.size() + " references loaded");
      return true;
   }

   private void resetRun(){
      if(controller == null)
         reset();
      else
         controller.reset();
   }

   public void reset(){
      if(controller != null && !controller.isResetting()){
         controller.reset();
         return;
      }
      super.reset();
      generation++;
      int count = configInt("frames");
      pages = new int[count];
      owners = new String[count];
      loadedAt = new int[count];
      accessedAt = new int[count];
      insertionOrder = new int[count];
      useOrder = new int[count];
      for(int i = 0; i < count; i++){
         pages[i] = -1;
         loadedAt[i] = -1;
         accessedAt[i] = -1;
      }
      pending.clear();
      history.clear();
      active = null;
      startScheduled = false;
      nextTrace = 0;
      submitted = 0;
      completed = 0;
      hits = 0;
      faults = 0;
      evictions = 0;
      reclaimed = 0;
      accessSequence = 0;
      lastCompletion = 0;
      totalService = 0;
      totalAccess = 0;
      totalQueueWait = 0;
      status = loaded || config.get("mode").equals("process") ? "READY" : "NOT LOADED";
   }

   public void initializeEvents(){
      if(config.get("mode").equals("trace") && !references.isEmpty())
         issueNextTrace();
   }

   private void issueNextTrace(){
      if(nextTrace < references.size()){
         MemoryReference reference = references.get(nextTrace);
         pending.add(new Request(reference, nextTrace, clock.getTime(), false));
         nextTrace++;
         submitted++;
         scheduleStart();
      }
   }

   // the Process manager blocks its caller before submitting this request
   public void requestReference(String pid, int address){
      requestReference(pid, null, address);
   }

   public void requestReference(String pid, String user, int address){
      if(!config.get("mode").equals("process"))
         throw new IllegalStateException("Process requests require memory mode=process");
      if(address < 0 || pid == null || !pid.matches("[A-Za-z0-9_-]+"))
         throw new IllegalArgumentException("A request needs a valid PID and nonnegative address");
      if(controller == null || !(controller.getManager("Process") instanceof ProcessManager))
         throw new IllegalStateException("A bound Process manager is required");
      ProcessManager process = (ProcessManager) controller.getManager("Process");
      for(int i = 0; i < process.getProcesses().size(); i++){
         if(process.getProcesses().get(i).getPid().equals(pid)){
            String principal = process.getProcesses().get(i).getUser();
            if(user != null && !user.equals(principal)) throw new IllegalArgumentException("Process identity mismatch");
            if(!queueReference(pid, principal, address, null)) process.completeExternalRequest(pid, "memory");
            return;
         }
      }
      throw new IllegalArgumentException("Unknown requesting process: " + pid);
   }

   public boolean requestParallel(String task, String user, int address){
      if(!config.get("mode").equals("process") || address < 0 || task == null || task.isBlank()
            || controller == null || !(controller.getManager("Parallel") instanceof ParallelManager)) return false;
      return queueReference("task:" + task, user, address, task);
   }

   private boolean queueReference(String pid, String user, int address, String task){
      if(submitted >= MAX_REFERENCES) throw new IllegalArgumentException("Memory request limit reached");
      if(active != null && active.reference.getPid().equals(pid))
         throw new IllegalArgumentException("Process already has a pending memory request");
      for(int i = 0; i < pending.size(); i++){
         if(pending.get(i).reference.getPid().equals(pid))
            throw new IllegalArgumentException("Process already has a pending memory request");
      }
      if(!SecurityManager.check(controller, user, "memory.access", pid + "/" + pageNumber(address))) return false;
      submitted++;
      MemoryReference reference = new MemoryReference(submitted, "" + address, address, pageNumber(address), pid);
      Request request = new Request(reference, -1, clock.getTime(), true);
      request.parallelTask = task;
      pending.add(request);
      logEvent("REQUEST", pid, "memory request", "BLOCKED", "QUEUED", "PENDING", 0,
         "Page " + reference.getPageNumber() + " queued for serialized memory service");
      scheduleStart();
      return true;
   }

   private void scheduleStart(){
      if(active == null && !pending.isEmpty() && !startScheduled){
         startScheduled = true;
         controller.schedule(this, clock.getTime(), SimulationController.SCHEDULING, "MEMORY_START", -1, generation);
      }
   }

   public boolean isEventValid(ScheduledEvent event){
      if(event.token != generation)
         return false;
      if(event.type.equals("MEMORY_START"))
         return startScheduled && active == null && !pending.isEmpty();
      return event.type.equals("MEMORY_COMPLETE") && active != null
         && active.reference.getIndex() == event.entity;
   }

   public void handleEvent(ScheduledEvent event){
      if(event.type.equals("MEMORY_START"))
         startService();
      else
         finishService();
   }

   private void startService(){
      startScheduled = false;
      active = pending.remove(0);
      active.started = clock.getTime();
      int page = active.reference.getPageNumber();
      active.frame = -1;
      for(int i = 0; i < pages.length; i++){
         if(samePage(i, active.reference)){
            active.frame = i;
            break;
         }
      }
      active.hit = active.frame >= 0;
      if(!active.hit){
         active.frame = replacementFrame(active.tracePosition);
         active.evicted = pages[active.frame];
         active.evictedOwner = owners[active.frame];
      }
      int cost = SimTime.parseMillis(config.get("accessLatency"));
      if(!active.hit)
         cost += SimTime.parseMillis(config.get("faultLatency"));
      active.finish = Math.addExact(active.started, cost);
      status = "RUNNING";
      logEvent("REFERENCE", active.reference.getPid(), "start memory service", "QUEUED",
         active.hit ? "HIT" : "FAULT", "PENDING", cost, "Page " + page + ", frame " + active.frame);
      controller.schedule(this, active.finish, SimulationController.COMPLETION, "MEMORY_COMPLETE",
         active.reference.getIndex(), generation);
   }

   private boolean samePage(int frame, MemoryReference reference){
      return pages[frame] == reference.getPageNumber() && (!config.get("addressSpace").equals("private")
         || reference.getPid().equals(owners[frame]));
   }

   private String label(String owner, int page){
      if(page < 0) return "-";
      if(config.get("addressSpace").equals("private")) return owner + ":" + page;
      return "" + page;
   }

   public void releaseProcess(String pid){
      if(pid == null || !config.get("addressSpace").equals("private")) return;
      int count = 0;
      for(int i = 0; i < pages.length; i++){
         if(!pid.equals(owners[i])) continue;
         pages[i] = -1;
         owners[i] = null;
         loadedAt[i] = -1;
         accessedAt[i] = -1;
         if(active != null && active.frame == i) active.evicted = -1;
         count++;
      }
      if(count > 0){
         reclaimed += count;
         logEvent("FRAME_RECLAIM", pid, "release private frames", "MAPPED", "FREE", "OK", 0, count + " frames released");
      }
   }

   private int replacementFrame(int tracePosition){
      for(int i = 0; i < pages.length; i++){
         if(pages[i] < 0)
            return i;
      }
      int chosen = 0;
      String policy = config.get("policy");
      if(policy.equals("Optimal")){
         int farthest = -1;
         for(int i = 0; i < pages.length; i++){
            int nextUse = Integer.MAX_VALUE;
            for(int j = tracePosition + 1; j < references.size(); j++){
               if(samePage(i, references.get(j))){
                  nextUse = j;
                  break;
               }
            }
            if(nextUse > farthest){
               farthest = nextUse;
               chosen = i;
            }
         }
      } else {
         for(int i = 1; i < pages.length; i++){
            if(policy.equals("FIFO") && insertionOrder[i] < insertionOrder[chosen])
               chosen = i;
            if(policy.equals("LRU") && useOrder[i] < useOrder[chosen])
               chosen = i;
         }
      }
      return chosen;
   }

   private void finishService(){
      Request request = active;
      int frame = request.frame;
      accessSequence++;
      if(request.hit){
         hits++;
      } else {
         faults++;
         if(request.evicted >= 0)
            evictions++;
         pages[frame] = request.reference.getPageNumber();
         owners[frame] = request.reference.getPid();
         insertionOrder[frame] = accessSequence;
         loadedAt[frame] = clock.getTime();
      }
      useOrder[frame] = accessSequence;
      accessedAt[frame] = clock.getTime();
      completed++;
      lastCompletion = clock.getTime();
      totalService += request.finish - request.started;
      totalAccess += request.finish - request.requested;
      totalQueueWait += request.started - request.requested;
      history.add(historyRow(request));
      logEvent("MEMORY_COMPLETE", request.reference.getPid(), "finish memory service", "SERVICING", "COMPLETE",
         request.hit ? "HIT" : "FAULT", request.finish - request.started,
         "Page " + request.reference.getPageNumber() + " in frame " + frame
         + (request.evicted >= 0 ? "; evicted page " + label(request.evictedOwner, request.evicted) : ""));
      active = null;
      if(request.parallelTask != null){
         ((ParallelManager) controller.getManager("Parallel")).completeExternalRequest(request.parallelTask, "memory");
      } else if(request.fromProcess){
         ((ProcessManager) controller.getManager("Process")).completeExternalRequest(request.reference.getPid(), "memory");
      } else {
         issueNextTrace();
      }
      scheduleStart();
      if(active == null && pending.isEmpty())
         status = config.get("mode").equals("trace") ? "COMPLETE" : "READY";
   }

   public void advanceTo(int time){
      // an incomplete service does not install a page or count as a completed reference
   }

   private void ensureController(){
      if(controller == null){
         SimulationController local = new SimulationController(clock, log);
         local.addManager(this);
      }
   }

   public void run(int stopTicks){
      ensureController();
      controller.setStopTime(stopTicks);
      controller.runToEnd();
   }

   public void step(int time){
      if(time < 0)
         throw new IllegalArgumentException("Time cannot be negative");
      run(time);
   }

   public MemoryManager compare(String policy, int stopTicks, long seed){
      if(!config.get("mode").equals("trace") || !loaded)
         throw new IllegalStateException("Memory comparison requires a loaded trace in trace mode");
      SimulationController copyController = new SimulationController();
      MemoryManager copy = new MemoryManager(copyController.getLog(), copyController.getClock());
      copyController.addManager(copy);
      for(int i = 0; i < references.size(); i++){
         MemoryReference reference = references.get(i);
         copy.references.add(new MemoryReference(reference.getIndex(), reference.getRawAddress(),
            reference.getAddress(), reference.getPageNumber(), reference.getPid()));
      }
      copy.loaded = true;
      copy.loadedFile = loadedFile;
      HashMap<String, String> settings = new LinkedHashMap<String, String>(config);
      settings.put("policy", policy);
      if(!copy.configure(settings))
         throw new IllegalArgumentException(copy.validate().toString());
      copyController.setScenarioName(controller == null ? loadedFile : controller.getScenarioName());
      copyController.setSeed(seed);
      copyController.setStopTime(stopTicks);
      copyController.reset();
      copyController.runToEnd();
      return copy;
   }

   public ArrayList<String> validate(){
      ArrayList<String> result = new ArrayList<String>();
      for(int i = 0; i < errors.size(); i++)
         result.add("ERROR: " + errors.get(i));
      if(!loaded && config.get("mode").equals("trace"))
         result.add("WARNING: no trace loaded");
      return result;
   }

   public ArrayList<SimEvent> getEvents(){
      return new ArrayList<SimEvent>(log.filter("Memory", ""));
   }

   private String frameContents(){
      StringBuilder result = new StringBuilder();
      for(int i = 0; i < pages.length; i++){
         if(i > 0)
            result.append("|");
         result.append(label(owners[i], pages[i]));
      }
      return result.toString();
   }

   public String[] getHistoryHeaders(){
      return new String[]{"#", "PID", "Address", "Page", "Requested (ms)", "Started (ms)",
         "Completed (ms)", "Result", "Frame", "Evicted page", "Queue wait (ms)",
         "Service (ms)", "Access time (ms)", "Frames"};
   }

   private String[] historyRow(Request request){
      return new String[]{"" + request.reference.getIndex(), request.reference.getPid(),
         request.reference.getRawAddress(), "" + request.reference.getPageNumber(),
         SimTime.format(request.requested), SimTime.format(request.started), SimTime.format(request.finish),
         request.hit ? "HIT" : "FAULT", "" + request.frame, label(request.evictedOwner, request.evicted),
         SimTime.format(request.started - request.requested), SimTime.format(request.finish - request.started),
         SimTime.format(request.finish - request.requested), frameContents()};
   }

   public ArrayList<String[]> getHistoryRows(){
      ArrayList<String[]> result = new ArrayList<String[]>();
      for(int i = 0; i < history.size(); i++)
         result.add(history.get(i).clone());
      return result;
   }

   public String[] getFrameHeaders(){
      return new String[]{"Frame", "Page", "Loaded at (ms)", "Last access (ms)", "Pending page"};
   }

   public ArrayList<String[]> getFrameRows(){
      ArrayList<String[]> result = new ArrayList<String[]>();
      for(int i = 0; i < pages.length; i++){
         String incoming = "-";
         if(active != null && active.frame == i)
            incoming = label(active.reference.getPid(), active.reference.getPageNumber());
         result.add(new String[]{"" + i, label(owners[i], pages[i]),
            loadedAt[i] < 0 ? "-" : SimTime.format(loadedAt[i]),
            accessedAt[i] < 0 ? "-" : SimTime.format(accessedAt[i]), incoming});
      }
      return result;
   }

   public String[] getPageTableHeaders(){
      return new String[]{"Page", "Frame"};
   }

   public ArrayList<String[]> getPageTableRows(){
      ArrayList<String[]> result = new ArrayList<String[]>();
      for(int i = 0; i < pages.length; i++){
         if(pages[i] >= 0)
            result.add(new String[]{label(owners[i], pages[i]), "" + i});
      }
      return result;
   }

   private String number(double value){
      return String.format(Locale.ROOT, "%.4f", value);
   }

   public HashMap<String, String> metrics(){
      HashMap<String, String> result = new LinkedHashMap<String, String>();
      result.put("references (count)", "" + completed);
      result.put("submitted references (count)", "" + submitted);
      result.put("loaded trace references (count)", "" + references.size());
      result.put("hits (count)", "" + hits);
      result.put("faults (count)", "" + faults);
      result.put("evictions (count)", "" + evictions);
      result.put("hit rate (%)", number(completed == 0 ? 0 : hits * 100.0 / completed));
      result.put("fault rate (%)", number(completed == 0 ? 0 : faults * 100.0 / completed));
      result.put("average access time (ms)", number(completed == 0 ? 0 : totalAccess / (10.0 * completed)));
      result.put("average service time (ms)", number(completed == 0 ? 0 : totalService / (10.0 * completed)));
      result.put("average queue wait (ms)", number(completed == 0 ? 0 : totalQueueWait / (10.0 * completed)));
      result.put("completed service cost (ms)", SimTime.format((int) totalService));
      result.put("last completion (ms)", SimTime.format(lastCompletion));
      result.put("queued requests (count)", "" + pending.size());
      result.put("active requests (count)", active == null ? "0" : "1");
      result.put("page size (bytes)", config.get("pageSize"));
      result.put("frames (count)", "" + pages.length);
      result.put("mode", config.get("mode"));
      result.put("page identity", config.get("addressSpace").equals("private")
         ? "private page number per owner" : "global page number; PID is request metadata");
      result.put("frames reclaimed (count)", "" + reclaimed);
      result.put("time unit", "1 tick = 0.1 ms");
      result.put("metric population", "completed references only; access time includes queue wait");
      return result;
   }

   // the generic table remains the imported trace; execution history has its own view
   public String[] getTableHeaders(){
      return new String[]{"#", "PID", "Address", "Decimal", "Page"};
   }

   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < references.size(); i++){
         MemoryReference reference = references.get(i);
         rows.add(new String[]{"" + reference.getIndex(), reference.getPid(), reference.getRawAddress(),
            "" + reference.getAddress(), "" + reference.getPageNumber()});
      }
      return rows;
   }

   public String export(String format){
      if(!format.equalsIgnoreCase("csv"))
         return "Only csv export is supported.";
      StringBuilder result = new StringBuilder(String.join(",", getHistoryHeaders()) + "\n");
      for(int i = 0; i < history.size(); i++)
         result.append(String.join(",", history.get(i))).append("\n");
      return result.toString();
   }
}
