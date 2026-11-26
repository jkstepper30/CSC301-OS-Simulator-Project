/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Simulated Role Permissions and Security Audit
*/
package managers;

import engine.BaseManager;
import engine.EventLog;
import engine.EventParticipant;
import engine.ScheduledEvent;
import engine.SimClock;
import engine.SimTime;
import engine.SimpleJson;
import engine.SimulationController;
import model.SimUser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;

public class SecurityManager extends BaseManager implements EventParticipant {
   private static final String[] ACTIONS = {"file.read", "file.write", "device.use", "network.send", "memory.access"};
   private LinkedHashMap<String, SimUser> users = new LinkedHashMap<String, SimUser>();
   private LinkedHashMap<String, LinkedHashSet<String>> original = new LinkedHashMap<String, LinkedHashSet<String>>();
   private LinkedHashMap<String, LinkedHashSet<String>> roles = new LinkedHashMap<String, LinkedHashSet<String>>();
   private HashMap<String, Integer> misses = new HashMap<String, Integer>();
   private ArrayList<String[]> audit = new ArrayList<String[]>();
   private SimulationController controller;
   private String session = "";
   private int setupEvents;
   private int successfulLogins;
   private int failedLogins;
   private int allowed;
   private int denied;
   private int changes;
   private int alerts;

   public SecurityManager(EventLog log, SimClock clock){
      super("Security", log, clock);
      config.put("policy", "RBAC");
      config.put("demoLogin", "");
   }

   public String[] getPolicies(){ return new String[]{"RBAC"}; }
   public String[] getActions(){ return ACTIONS.clone(); }
   public String[] getRoles(){ return roles.keySet().toArray(new String[0]); }
   public String[] getUsers(){ return users.keySet().toArray(new String[0]); }
   public String getSession(){ return session; }
   public boolean knowsUser(String user){ return users.containsKey(user); }
   public boolean isAdministrator(String user){
      return users.containsKey(user) && users.get(user).getRole().equals("administrator");
   }

   private static String name(Object value){
      if(!(value instanceof String) || !((String) value).matches("[A-Za-z][A-Za-z0-9_-]{0,31}"))
         throw new IllegalArgumentException("Use names of 1 to 32 letters, digits, underscores or hyphens.");
      return (String) value;
   }

   private static boolean knownAction(String action){
      for(int i = 0; i < ACTIONS.length; i++){
         if(ACTIONS[i].equals(action)) return true;
      }
      return false;
   }

   public boolean load(String filePath){
      errors.clear();
      try {
         Path source = Path.of(filePath).toRealPath();
         if(!source.startsWith(Path.of("data").toRealPath()) || Files.size(source) > 1000000)
            throw new IllegalArgumentException("Choose a security policy under data/ up to 1 MB.");
         return loadText(Files.readString(source), filePath);
      } catch(Exception exception){
         errors.add(exception.getMessage() == null ? "Could not read policy." : exception.getMessage());
         return false;
      }
   }

   public boolean loadText(String text){ return loadText(text, "embedded security policy"); }

   public boolean loadText(String text, String filePath){
      errors.clear();
      LinkedHashMap<String, SimUser> nextUsers = new LinkedHashMap<String, SimUser>();
      LinkedHashMap<String, LinkedHashSet<String>> nextRoles = new LinkedHashMap<String, LinkedHashSet<String>>();
      try {
         if(text == null || text.length() > 1000000) throw new IllegalArgumentException("Invalid policy size.");
         String parsed = text;
         if(parsed.startsWith("\uFEFF")) parsed = parsed.substring(1);
         Object input = new SimpleJson(parsed).read();
         if(!(input instanceof Map)) throw new IllegalArgumentException("Expected a security policy object.");
         Map<?, ?> policy = (Map<?, ?>) input;
         if(!(policy.get("roles") instanceof Map) || !(policy.get("users") instanceof ArrayList))
            throw new IllegalArgumentException("Expected a roles object and users list.");
         Map<?, ?> definitions = (Map<?, ?>) policy.get("roles");
         for(Object key : definitions.keySet()){
            String role = name(key);
            if(!(definitions.get(key) instanceof ArrayList)) throw new IllegalArgumentException("Expected permissions list for " + role);
            ArrayList<?> actions = (ArrayList<?>) definitions.get(key);
            LinkedHashSet<String> permissions = new LinkedHashSet<String>();
            for(int i = 0; i < actions.size(); i++){
               if(!(actions.get(i) instanceof String) || !knownAction((String) actions.get(i))
                     || !permissions.add((String) actions.get(i)))
                  throw new IllegalArgumentException("Unknown or duplicate permission for " + role);
            }
            nextRoles.put(role, permissions);
         }
         ArrayList<?> accounts = (ArrayList<?>) policy.get("users");
         boolean hasAdmin = false;
         for(int i = 0; i < accounts.size(); i++){
            if(!(accounts.get(i) instanceof Map)) throw new IllegalArgumentException("Expected a user object.");
            Map<?, ?> account = (Map<?, ?>) accounts.get(i);
            String user = name(account.get("name"));
            String role = name(account.get("role"));
            Object password = account.get("demoPassword");
            if(nextUsers.containsKey(user) || !nextRoles.containsKey(role))
               throw new IllegalArgumentException("Duplicate account or undefined role for " + user);
            if(!(password instanceof String) || !((String) password).matches("demo-[A-Za-z0-9_-]{1,32}"))
               throw new IllegalArgumentException("Use an invented demo- credential for " + user);
            nextUsers.put(user, new SimUser(user, role, role, (String) password));
            if(role.equals("administrator")) hasAdmin = true;
         }
         if(!hasAdmin) throw new IllegalArgumentException("At least one administrator account is required.");
      } catch(Exception exception){
         errors.add(exception.getMessage() == null ? "Invalid security policy." : exception.getMessage());
         return false;
      }
      original = nextRoles;
      users = nextUsers;
      inputSource = text;
      loadedFile = filePath;
      loaded = true;
      if(controller == null) reset();
      else controller.reset();
      return true;
   }

   public void reset(){
      if(controller != null && !controller.isResetting()){
         controller.reset();
         return;
      }
      super.reset();
      roles.clear();
      for(String role : original.keySet())
         roles.put(role, new LinkedHashSet<String>(original.get(role)));
      for(SimUser user : users.values()) user.setLoggedIn(false);
      session = "";
      misses.clear();
      audit.clear();
      setupEvents = 0;
      successfulLogins = 0;
      failedLogins = 0;
      allowed = 0;
      denied = 0;
      changes = 0;
      alerts = 0;
   }

   public boolean login(String user, String password){
      if(!loaded) return false;
      if(user == null || user.isBlank()) user = "(unknown)";
      if(!session.isEmpty()) logout();
      SimUser account = users.get(user);
      if(account != null && account.checkPassword(password)){
         account.setLoggedIn(true);
         session = user;
         misses.remove(user);
         successfulLogins++;
         record("INFO", "LOGIN", user, "login", "session", "OK");
         return true;
      }
      failedLogins++;
      int count = misses.getOrDefault(user, 0) + 1;
      misses.put(user, count);
      record("WARNING", "LOGIN", user, "login", "session", "FAILED");
      if(count == 3) alert(user, "three consecutive failed logins", "session");
      return false;
   }

   public void logout(){
      if(session.isEmpty()) return;
      record("INFO", "LOGOUT", session, "logout", "session", "OK");
      users.get(session).setLoggedIn(false);
      session = "";
   }

   public boolean changePermission(String role, String action, boolean grant){
      if(!loaded) return false;
      String operation = grant ? "grant" : "revoke";
      String resource = role + "/" + action;
      if(!isAdministrator(session)){
         decision(session, operation, resource, false);
         return false;
      }
      if(!roles.containsKey(role) || !knownAction(action)) return false;
      boolean changed;
      if(grant) changed = roles.get(role).add(action);
      else changed = roles.get(role).remove(action);
      if(changed) changes++;
      record("INFO", "POLICY", session, operation, resource, changed ? "CHANGED" : "UNCHANGED");
      return true;
   }

   public boolean roleAllows(String role, String action){
      return roles.containsKey(role) && roles.get(role).contains(action);
   }

   public boolean configure(HashMap<String, String> settings){
      errors.clear();
      if(settings == null){ errors.add("Missing security settings."); return false; }
      for(String key : settings.keySet()){
         String value = settings.get(key);
         if(!config.containsKey(key) || value == null) errors.add("Unknown or missing security setting: " + key);
         else if(key.equals("policy") && !value.trim().equals("RBAC")) errors.add("Security policy must be RBAC.");
         else if(key.equals("demoLogin") && !value.trim().isEmpty() && !knowsUser(value.trim()))
            errors.add("Choose a loaded demo user for automatic sign-in.");
      }
      if(!errors.isEmpty()) return false;
      for(String key : settings.keySet()) config.put(key, settings.get(key).trim());
      if(controller == null) reset();
      else controller.reset();
      return true;
   }

   public boolean checkSession(String action, String resource){
      if(!loaded) return false;
      return authorize(session, action, resource, true);
   }

   private boolean authorize(String user, String action, String resource, boolean resourceAllows){
      SimUser account = users.get(user);
      boolean ok = account != null && roleAllows(account.getRole(), action) && resourceAllows;
      return decision(user, action, resource, ok);
   }

   private boolean decision(String user, String action, String resource, boolean ok){
      if(user == null || user.isEmpty()) user = "(no session)";
      if(ok) allowed++;
      else denied++;
      record(ok ? "INFO" : "WARNING", "AUTHORIZATION", user, action, resource, ok ? "ALLOW" : "DENY");
      if(!ok) alert(user, "forbidden " + action, resource);
      return ok;
   }

   // Scenario requests carry a simulated principal from the process or workload.
   public static SecurityManager active(SimulationController controller){
      if(controller == null || !(controller.getManager("Security") instanceof SecurityManager)) return null;
      SecurityManager manager = (SecurityManager) controller.getManager("Security");
      if(manager.isLoaded()) return manager;
      return null;
   }

   public static boolean check(SimulationController controller, String user, String action, String resource){
      SecurityManager manager = active(controller);
      return manager == null || manager.authorize(user, action, resource, true);
   }

   static boolean checkFile(SimulationController controller, String user, String action, String path, boolean inodeAllows){
      SecurityManager manager = active(controller);
      if(manager == null) return inodeAllows;
      return manager.authorize(user, action, path, inodeAllows);
   }

   private void alert(String user, String action, String resource){
      alerts++;
      record("HIGH", "ALERT", user, action, resource, "ALERT");
   }

   private void record(String severity, String type, String user, String action, String resource, String outcome){
      String[] row = {"" + (audit.size() + 1), SimTime.format(clock.getTime()), severity, type, user, action, resource, outcome};
      audit.add(row);
      publish(row);
      if(controller != null && !controller.isInitialized()) setupEvents++;
   }

   private void publish(String[] row){
      logEventAt(SimTime.parseMillis(row[1]), row[3], row[4], row[5], "-", row[2], row[7], 0, row[6]);
   }

   public void bindController(SimulationController value){
      controller = value;
      clock = value.getClock();
      log = value.getLog();
   }

   public void initializeEvents(){
      // The controller clears setup messages at Run. Keep pre-run session decisions in the shared log.
      for(int i = 0; i < setupEvents; i++) publish(audit.get(i));
      setupEvents = 0;
      String demo = config.get("demoLogin");
      if(loaded && session.isEmpty() && !demo.isEmpty()) login(demo, "demo-" + demo);
   }
   public void advanceTo(int time){}
   public boolean isEventValid(ScheduledEvent event){ return false; }
   public void handleEvent(ScheduledEvent event){}
   public void step(int time){}

   public String[] getAuditHeaders(){
      return new String[]{"#", "Time (ms)", "Severity", "Event", "User", "Action", "Resource", "Outcome"};
   }

   public ArrayList<String[]> getAuditRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < audit.size(); i++) rows.add(audit.get(i).clone());
      return rows;
   }

   public String[] getTableHeaders(){
      String[] columns = new String[ACTIONS.length + 1];
      columns[0] = "Role";
      for(int i = 0; i < ACTIONS.length; i++) columns[i + 1] = ACTIONS[i];
      return columns;
   }

   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(String role : roles.keySet()){
         String[] row = new String[ACTIONS.length + 1];
         row[0] = role;
         for(int i = 0; i < ACTIONS.length; i++) row[i + 1] = roleAllows(role, ACTIONS[i]) ? "Allow" : "Deny";
         rows.add(row);
      }
      return rows;
   }

   public HashMap<String, String> metrics(){
      HashMap<String, String> result = new LinkedHashMap<String, String>();
      result.put("successful logins", "" + successfulLogins);
      result.put("failed logins", "" + failedLogins);
      result.put("allowed operations", "" + allowed);
      result.put("denied operations", "" + denied);
      result.put("policy changes", "" + changes);
      result.put("alerts", "" + alerts);
      result.put("INFO", "" + (audit.size() - failedLogins - denied - alerts));
      result.put("WARNING", "" + (failedLogins + denied));
      result.put("HIGH", "" + alerts);
      return result;
   }
}
