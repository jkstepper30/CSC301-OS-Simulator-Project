/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Event-driven Device and Network Service
*/
package managers;

import engine.*;
import java.util.*;
import java.nio.file.Files;
import java.nio.file.Path;

// Common fixture validation and shared-clock support for the two queued services.
public abstract class QueuedIOManager extends BaseManager implements EventParticipant {
   protected SimulationController controller;
   protected int previousTime;
   protected int serial;

   protected QueuedIOManager(String name, String policy, EventLog log, SimClock clock){
      super(name, log, clock);
      config.put("policy", policy);
      config.put("mode", "fixture");
   }

   protected abstract void readFixture(Map<?, ?> data);
   protected abstract void clearRuntime();
   protected abstract void prepareEvents();
   protected abstract void validateSettings(Map<String, String> next);
   public abstract void validateRequest(String value);
   public abstract String[] getHistoryHeaders();
   public abstract ArrayList<String[]> getHistoryRows();

   public String inputText(){ return inputSource; }

   public String getStatus(){
      if(controller != null && controller.isInitialized()) return controller.getRunState();
      return super.getStatus();
   }

   public void bindController(SimulationController value){
      controller = value;
      clock = value.getClock();
      log = value.getLog();
   }

   public void run(int horizon){
      if(controller == null){
         SimulationController local = new SimulationController(clock, log);
         local.addManager(this);
      }
      controller.setStopTime(horizon);
      controller.runToEnd();
   }

   public void step(int horizon){
      if(controller == null){
         SimulationController local = new SimulationController(clock, log);
         local.addManager(this);
      }
      controller.setStopTime(horizon);
      controller.step();
   }

   public boolean load(String file){
      try {
         Path path = Path.of(file).toRealPath();
         if(!path.startsWith(Path.of("data").toRealPath()) || Files.size(path) > 2000000)
            throw new IllegalArgumentException("Choose a fixture under data (2 MB maximum)");
         if(!loadText(Files.readString(path))) return false;
         loadedFile = file;
         return true;
      } catch(Exception ex){
         errors.clear();
         errors.add(ex.getMessage());
         return false;
      }
   }

   public boolean loadText(String value){
      errors.clear();
      try {
         if(value == null || value.length() > 2000000) throw new IllegalArgumentException("Fixture too large or missing");
         readFixture(object(new SimpleJson(value).read()));
      } catch(IllegalArgumentException ex){
         errors.add(ex.getMessage());
         return false;
      }
      inputSource = value;
      loadedFile = "(scenario)";
      loaded = true;
      reset();
      return true;
   }

   public boolean configure(HashMap<String,String> settings){
      errors.clear();
      HashMap<String,String> next = new LinkedHashMap<String,String>(config);
      try {
         if(settings == null) throw new IllegalArgumentException("Missing settings");
         for(String key : settings.keySet()){
            if(!config.containsKey(key) || settings.get(key) == null) throw new IllegalArgumentException("Unknown setting " + key);
            next.put(key, settings.get(key).trim());
         }
         if(!isPolicy(next.get("policy"))) throw new IllegalArgumentException("Unknown policy");
         if(!next.get("mode").equals("fixture") && !next.get("mode").equals("process"))
            throw new IllegalArgumentException("Mode must be fixture or process");
         validateSettings(next);
      } catch(IllegalArgumentException ex){
         errors.add(ex.getMessage());
         return false;
      }
      config = next;
      reset();
      return true;
   }

   public void reset(){
      if(controller != null && !controller.isResetting() && controller.isInitialized()){
         controller.reset();
         return;
      }
      super.reset();
      previousTime = 0;
      serial = 0;
      clearRuntime();
      status = "READY";
   }

   public void initializeEvents(){
      previousTime = 0;
      prepareEvents();
   }

   protected void schedule(int time, int phase, String type, int entity){
      controller.schedule(this, time, phase, type, entity, 0);
   }

   protected void completed(String owner, String pid){
      Manager manager = controller.getManager(owner);
      if("Process".equals(owner) && manager instanceof ProcessManager)
         ((ProcessManager) manager).completeExternalRequest(pid, name.toLowerCase(Locale.ROOT));
      if("Parallel".equals(owner) && manager instanceof ParallelManager)
         ((ParallelManager) manager).completeExternalRequest(pid, name.toLowerCase(Locale.ROOT));
   }

   protected boolean allowed(String user, String action, String resource){
      return SecurityManager.check(controller, user, action, resource);
   }

   protected static Map<?,?> object(Object value){
      if(!(value instanceof Map)) throw new IllegalArgumentException("Expected a JSON object");
      return (Map<?,?>) value;
   }

   protected static List<?> list(Map<?,?> map, String key, int limit){
      Object value = map.get(key);
      if(!(value instanceof List) || ((List<?>) value).size() > limit)
         throw new IllegalArgumentException("Invalid or oversized " + key + " array");
      return (List<?>) value;
   }

   protected static String word(Object value){
      if(!(value instanceof String) || !((String)value).matches("[A-Za-z0-9_-]{1,40}"))
         throw new IllegalArgumentException("Invalid or missing identifier: " + value);
      return (String)value;
   }

   protected static int number(Object value, int min, int max){
      try {
         int n = Integer.parseInt(String.valueOf(value));
         if(n >= min && n <= max) return n;
      } catch(NumberFormatException ex){
         // report the expected range below
      }
      throw new IllegalArgumentException("Expected integer from " + min + " to " + max + ", got " + value);
   }

   protected static int ticks(Object value, boolean zero){
      int t = SimTime.parseMillis(String.valueOf(value));
      if(t > 10000000 || (!zero && t == 0)) throw new IllegalArgumentException("Invalid or oversized time");
      return t;
   }

   protected static String ms(int tick){
      return tick < 0 ? "-" : SimTime.format(tick);
   }

   protected static String ratio(double n, double d){
      if(d == 0) return "0.000";
      return String.format(Locale.ROOT, "%.3f", n / d);
   }
}
