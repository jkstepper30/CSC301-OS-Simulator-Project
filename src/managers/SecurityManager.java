package managers;

import engine.BaseManager;
import engine.EventLog;
import engine.SimClock;
import model.SimUser;

import java.util.ArrayList;

// security manager - PLACEHOLDER for milestone 1
// shows demo users so the dashboard tab has something in it
// real users/roles/permissions/audit log (security.json) come in milestone 4
// these are fake demo logins, never put real passwords in here
public class SecurityManager extends BaseManager {

   // instance variables
   ArrayList<SimUser> users = new ArrayList<SimUser>();

   public SecurityManager(EventLog log, SimClock clock){
      super("Security", log, clock);
      config.put("policy", "rwx permissions");
      config.put("maxFailedLogins", "3");
      loadDemo();
   }

   // methods
   public String[] getPolicies(){
      String[] policies = {"rwx permissions", "Role-based (RBAC)"};
      return policies;
   }

   public void loadDemo(){
      users.clear();
      users.add(new SimUser("admin", "administrator", "staff", "demo-admin"));
      users.add(new SimUser("alice", "student", "users", "demo-alice"));
      users.add(new SimUser("bob", "student", "users", "demo-bob"));
      status = "DEMO DATA";
   }

   public boolean load(String filePath){
      errors.clear();
      errors.add("Loading security.json is planned for milestone 4 (showing demo users for now)");
      return false;
   }

   public void step(int time){
      // nothing yet - authorization checks come in milestone 4
   }

   public String[] getTableHeaders(){
      String[] headers = {"User", "Role", "Group", "Logged In"};
      return headers;
   }

   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < users.size(); i++){
         SimUser u = users.get(i);
         String[] row = {u.getUsername(), u.getRole(), u.getGroup(), "" + u.isLoggedIn()};
         rows.add(row);
      }
      return rows;
   }
}
