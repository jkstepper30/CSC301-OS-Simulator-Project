/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 4 - Portable scenario inputs and settings
*/
package engine;

import managers.DeviceManager;
import managers.FileManager;
import managers.MemoryManager;
import managers.NetworkManager;
import managers.ParallelManager;
import managers.ProcessManager;
import managers.SecurityManager;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

public class ScenarioFile {
   public static SimulationController newController(){
      SimulationController sim = new SimulationController();
      EventLog log = sim.getLog();
      SimClock clock = sim.getClock();
      sim.addManager(new ProcessManager(log, clock));
      sim.addManager(new MemoryManager(log, clock));
      sim.addManager(new FileManager(log, clock));
      sim.addManager(new SecurityManager(log, clock));
      sim.addManager(new DeviceManager(log, clock));
      sim.addManager(new NetworkManager(log, clock));
      sim.addManager(new ParallelManager(log, clock));
      return sim;
   }

   public static Properties capture(SimulationController sim){
      Properties p = new Properties();
      p.setProperty("version", "1");
      p.setProperty("name", sim.getScenarioName());
      p.setProperty("seed", Long.toString(sim.getSeed()));
      p.setProperty("stopMs", SimTime.format(sim.getStopTime()));
      for(Manager manager : sim.getManagers()){
         BaseManager base = (BaseManager) manager;
         String name = manager.getName();
         for(String key : manager.getConfigKeys())
            p.setProperty(name + ".config." + key, manager.getConfigValue(key));
         if(!base.getInputSource().isEmpty()){
            p.setProperty(name + ".input", base.getInputSource());
            if(name.equals("Process") && base.getLoadedFile().toLowerCase(java.util.Locale.ROOT).endsWith(".json"))
               p.setProperty("Process.format", "json");
         }
      }
      ProcessManager cpu = (ProcessManager) sim.getManager("Process");
      if(cpu.hasRequests()) p.setProperty("requests", cpu.requestText());
      return p;
   }

   // A rejected scenario never reaches the live dashboard.
   public static SimulationController restore(Properties p) throws IOException {
      if(!"1".equals(p.getProperty("version"))) throw new IOException("Unsupported scenario version");
      SimulationController sim = newController();
      java.util.HashSet<String> known = new java.util.HashSet<String>();
      java.util.Collections.addAll(known, "version", "name", "seed", "stopMs", "Process.format", "requests");
      try {
         String name = p.getProperty("name", "").trim();
         if(name.isEmpty()) throw new IllegalArgumentException("Missing scenario name");
         sim.setScenarioName(name);
         sim.setSeed(Long.parseLong(p.getProperty("seed")));
         sim.setStopTime(SimTime.parseMillis(p.getProperty("stopMs")));
         for(Manager manager : sim.getManagers()){
            String prefix = manager.getName();
            HashMap<String, String> settings = new HashMap<String, String>();
            for(String key : manager.getConfigKeys()){
               String field = prefix + ".config." + key;
               known.add(field);
               if(p.containsKey(field)) settings.put(key, p.getProperty(field));
            }
            String field = prefix + ".input";
            known.add(field);
            if(p.containsKey(field)){
               String extension = ".json";
               if(prefix.equals("Process")){
                  String format = p.getProperty("Process.format", "csv");
                  if(!format.equals("csv") && !format.equals("json")) throw new IOException("Unknown process input format");
                  extension = "." + format;
               }
               if(prefix.equals("Memory") || prefix.equals("File")) extension = ".txt";
               if(prefix.equals("Parallel")) extension = ".csv";
               if(!((BaseManager) manager).loadScenarioInput(p.getProperty(field), extension))
                  throw new IOException(prefix + " input: " + manager.validate());
            }
            if(!settings.isEmpty() && !manager.configure(settings)) throw new IOException(prefix + " settings: " + manager.validate());
         }
         for(String key : p.stringPropertyNames())
            if(!known.contains(key)) throw new IOException("Unknown scenario setting: " + key);
         ProcessManager cpu = (ProcessManager) sim.getManager("Process");
         if(p.containsKey("requests") && !cpu.loadRequestText(p.getProperty("requests")))
            throw new IOException("Process requests: " + cpu.validate());
         String problem = cpu.integrationProblem();
         if(!problem.isEmpty()) throw new IOException(problem);
         sim.reset();
      } catch(IllegalArgumentException exception){
         throw new IOException("Invalid scenario: " + exception.getMessage(), exception);
      }
      return sim;
   }

   public static void save(Path path, SimulationController sim) throws IOException {
      String problem = ((ProcessManager)sim.getManager("Process")).integrationProblem();
      if(!problem.isEmpty()) throw new IOException(problem);
      Properties settings = capture(sim);
      Path target = path.toAbsolutePath();
      Path temp = Files.createTempFile(target.getParent(), "os-scenario-", ".tmp");
      try {
         try(Writer writer = Files.newBufferedWriter(temp)){
            settings.store(writer, "Group 6 OS Simulator - applied inputs and initial settings");
         }
         try {
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
         } catch(java.nio.file.AtomicMoveNotSupportedException exception){
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
         }
      } finally {
         Files.deleteIfExists(temp);
      }
   }

   public static SimulationController open(Path path) throws IOException {
      if(Files.size(path) > 16000000) throw new IOException("Scenario exceeds 16 MB");
      Properties p = new Properties();
      if(path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".json")){
         try {
            Object parsed = new SimpleJson(Files.readString(path)).read();
            if(!(parsed instanceof Map<?,?>)) throw new IOException("Scenario JSON must contain an object");
            Map<?,?> fields = (Map<?,?>) parsed;
            for(Map.Entry<?,?> entry : fields.entrySet()){
               if(!(entry.getValue() instanceof String))
                  throw new IOException("Expected scenario field value for " + entry.getKey());
               p.setProperty((String)entry.getKey(), (String)entry.getValue());
            }
         } catch(IllegalArgumentException error){
            throw new IOException("Invalid scenario JSON: " + error.getMessage(), error);
         }
      } else {
         try(Reader reader = Files.newBufferedReader(path)){
            p.load(reader);
         }
      }
      return restore(p);
   }
}
