/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Shared Manager Helpers
*/
package engine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;

// shared code for all the managers so each one only writes what is different
public abstract class BaseManager implements Manager {

   // instance variables
   protected String name;
   protected String status = "NOT LOADED";
   protected boolean loaded = false;
   protected String inputSource = "";

   public String getInputSource(){ return inputSource; }

   // Replay the same importer used by the dashboard, even when the original file is gone.
   public boolean loadScenarioInput(String source, String extension) throws java.io.IOException {
      java.nio.file.Path temp = java.nio.file.Files.createTempFile(java.nio.file.Path.of("data"), "scenario-", extension);
      try {
         java.nio.file.Files.writeString(temp, source);
         if(!load(temp.toString())) return false;
         loadedFile = "scenario/" + name + extension;
         return true;
      } finally {
         java.nio.file.Files.deleteIfExists(temp);
      }
   }

   protected String loadedFile = "";
   protected EventLog log;
   protected SimClock clock;
   protected String correlationId = "SCN-1";
   protected HashMap<String, String> config = new LinkedHashMap<String, String>();
   protected ArrayList<String> errors = new ArrayList<String>();

   public BaseManager(String name, EventLog log, SimClock clock){
      this.name = name;
      this.log = log;
      this.clock = clock;
   }

   // methods
   public String getName(){
      return name;
   }

   public String getStatus(){
      return status;
   }

   public boolean isLoaded(){
      return loaded;
   }

   public String getLoadedFile(){
      return loadedFile;
   }

   public void setCorrelationId(String correlationId){
      this.correlationId = correlationId;
   }

   public String[] getConfigKeys(){
      String[] keys = new String[config.size()];
      int i = 0;
      for(String key : config.keySet()){
         keys[i] = key;
         i++;
      }
      return keys;
   }

   public String getConfigValue(String key){
      if(config.containsKey(key))
         return config.get(key);
      return "";
   }

   // copies over the keys we know about, anything else is reported as an error
   public boolean configure(HashMap<String, String> newConfig){
      errors.clear();
      boolean ok = true;

      for(String key : newConfig.keySet()){
         String value = newConfig.get(key).trim();

         if(!config.containsKey(key)){
            errors.add("Unknown setting: " + key);
            ok = false;
         } else if(key.equals("policy") && !isPolicy(value)){
            errors.add("Unknown policy: " + value);
            ok = false;
         } else if(!key.equals("policy") && !isNonNegativeNumber(value)){
            errors.add(key + " must be a whole number 0 or more (got \"" + value + "\")");
            ok = false;
         }
      }

      // only apply if everything was valid so a bad setting doesnt half change things
      if(ok){
         for(String key : newConfig.keySet())
            config.put(key, newConfig.get(key).trim());
         logEvent("CONFIG", name, "configure", "-", "-", "OK", 0, "Settings applied: " + config);
      }
      return ok;
   }

   protected boolean isPolicy(String value){
      String[] policies = getPolicies();
      for(int i = 0; i < policies.length; i++){
         if(policies[i].equals(value))
            return true;
      }
      return false;
   }

   protected boolean isNonNegativeNumber(String value){
      try {
         int num = Integer.parseInt(value);
         return num >= 0;
      } catch (NumberFormatException e){
         return false;
      }
   }

   protected int configInt(String key){
      return Integer.parseInt(config.get(key));
   }

   // default reset just clears the errors, managers add their own stuff
   public void reset(){
      errors.clear();
      if(loaded)
         status = "READY";
   }

   // M1 parser observations are one row per ms; Process overrides this with its event engine
   public void run(int stopTime){
      for(int t = 0; t <= stopTime; t += SimTime.TICKS_PER_MS){
         step(t);
         if(stopTime - t < SimTime.TICKS_PER_MS)
            break;
      }
   }

   public ArrayList<String> validate(){
      ArrayList<String> problems = new ArrayList<String>();
      for(int i = 0; i < errors.size(); i++)
         problems.add("ERROR: " + errors.get(i));
      if(!loaded && status.equals("DEMO DATA"))
         problems.add("INFO: showing demo data, real input loading comes in a later milestone");
      else if(!loaded && !"process".equals(config.get("mode")))
         problems.add("WARNING: no input loaded yet");
      return problems;
   }

   public HashMap<String, String> metrics(){
      HashMap<String, String> m = new LinkedHashMap<String, String>();
      m.put("items loaded (count)", "" + getTableRows().size());
      m.put("events logged (count)", "" + log.countForManager(name));
      return m;
   }

   public String snapshot(){
      String str = name + " - " + status + "\n";
      str += "file: " + loadedFile + "\n";
      str += "settings: " + config + "\n";
      str += "rows: " + getTableRows().size();
      return str;
   }

   // turns the table into csv, only csv for now
   public String export(String format){
      if(!format.equalsIgnoreCase("csv"))
         return "Only csv export is supported right now.";

      String[] headers = getTableHeaders();
      String csv = String.join(",", headers) + "\n";
      ArrayList<String[]> rows = getTableRows();

      for(int i = 0; i < rows.size(); i++){
         csv += String.join(",", rows.get(i)) + "\n";
      }
      return csv;
   }

   // small helper so each manager doesnt have to build the whole SimEvent every time
   protected void logEvent(String eventType, String entityId, String action, String prevState,
                           String newState, String outcome, int cost, String message){
      int time = 0;
      if(clock != null)
         time = clock.getTime();
      logEventAt(time, eventType, entityId, action, prevState, newState, outcome, cost, message);
   }

   protected void logEventAt(int time, String eventType, String entityId, String action, String prevState,
                             String newState, String outcome, int cost, String message){
      log.add(new SimEvent(time, name, eventType, entityId, action, prevState, newState, outcome, cost, message, correlationId));
   }
}
