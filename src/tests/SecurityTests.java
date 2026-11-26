/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Security Policy and Audit Verification
*/
package tests;

import engine.SimulationController;
import managers.FileManager;
import managers.MemoryManager;
import managers.ProcessManager;
import managers.SecurityManager;
import tests.TestRunner.TestResult;
import java.util.ArrayList;
import java.util.HashMap;

public class SecurityTests {
   private static final String POLICY = "data/m4/security.json";

   private static void check(ArrayList<TestResult> results, String name, Object expected, Object actual){
      results.add(new TestResult("Security", name, "" + expected, "" + actual));
   }

   private static SecurityManager attach(SimulationController controller){
      SecurityManager security = new SecurityManager(controller.getLog(), controller.getClock());
      controller.addManager(security);
      if(!security.load(POLICY)) throw new IllegalStateException(security.validate().toString());
      return security;
   }

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> results = new ArrayList<TestResult>();
      try {
         policyCase(results);
         fileCase(results, "student", 3, 0);
         fileCase(results, "guest", 0, 2);
         integrationCase(results);
      } catch(Exception exception){
         check(results, "security checks complete without exception", "no exception", exception.toString());
      }
      return results;
   }

   private static void policyCase(ArrayList<TestResult> results){
      SimulationController controller = new SimulationController();
      SecurityManager security = attach(controller);
      for(int i = 1; i <= 3; i++)
         check(results, "incorrect demo login " + i, false, security.login("root", "incorrect"));
      check(results, "third consecutive failure raises one alert", "1", security.metrics().get("alerts"));
      check(results, "root authenticates", true, security.login("root", "demo-root"));
      security.logout();
      check(results, "logout clears session", "", security.getSession());
      security.login("guest", "demo-guest");
      check(results, "guest printer request denied", false, security.checkSession("device.use", "printer"));
      check(results, "guest cannot grant a permission", false, security.changePermission("guest", "device.use", true));
      check(results, "unsuccessful grant leaves matrix unchanged", false, security.roleAllows("guest", "device.use"));
      security.login("root", "demo-root");
      check(results, "administrator grants device permission", true, security.changePermission("guest", "device.use", true));
      check(results, "grant applies to trusted guest job", true, SecurityManager.check(controller, "guest", "device.use", "printer"));
      check(results, "administrator revokes device permission", true, security.changePermission("guest", "device.use", false));
      check(results, "revocation applies to next request", false, SecurityManager.check(controller, "guest", "device.use", "printer"));
      String[] names = {"successful logins", "failed logins", "allowed operations", "denied operations", "policy changes", "alerts", "INFO", "WARNING", "HIGH"};
      int[] expected = {3, 3, 1, 3, 2, 4, 8, 6, 4};
      for(int i = 0; i < names.length; i++) check(results, "worked audit " + names[i], expected[i], security.metrics().get(names[i]));
      check(results, "worked audit length", 18, security.getAuditRows().size());
      ArrayList<String[]> copy = security.getAuditRows();
      copy.get(0)[7] = "changed";
      copy.remove(1);
      check(results, "views cannot rewrite recorded decisions", "FAILED", security.getAuditRows().get(0)[7]);
      controller.runToEnd();
      check(results, "pre-run audit survives shared engine initialization", 18, controller.getLog().countForManager("Security"));
      check(results, "credentials excluded from event log", false, controller.getLog().toCsv().contains("demo-"));
      check(results, "malformed replacement rejected", false, security.loadText("{\"users\":[]}"));
      check(results, "rejected replacement retains audit", 18, security.getAuditRows().size());
      check(results, "rejected replacement retains loaded filename", POLICY, security.getLoadedFile());
      check(results, "unknown actor denied", false, SecurityManager.check(controller, "nobody", "file.read", "/"));
      check(results, "unknown action denied", false, SecurityManager.check(controller, "root", "unknown", "/"));
      check(results, "bad account switch signs out prior administrator", false, security.login("guest", "wrong"));
      check(results, "failed switch leaves no session", "", security.getSession());
      controller.reset();
      check(results, "new run restores initial guest role", false, security.roleAllows("guest", "device.use"));
      check(results, "new run starts with empty audit", 0, security.getAuditRows().size());
   }

   private static void fileCase(ArrayList<TestResult> results, String user, int successes, int denied){
      SimulationController controller = new SimulationController();
      FileManager file = new FileManager(controller.getLog(), controller.getClock());
      controller.addManager(file);
      SecurityManager security = attach(controller);
      HashMap<String, String> settings = new HashMap<String, String>();
      settings.put("user", "root");
      if(!file.configure(settings)) throw new IllegalStateException(file.validate().toString());
      check(results, "signed-out command rejected before queueing (" + user + ")", false, file.queueCommand("mkfile /unauthenticated"));
      check(results, "signed-out rejection is audited (" + user + ")", "1", security.metrics().get("denied operations"));
      controller.reset();
      security.login(user, "demo-" + user);
      file.queueCommand("mkfile /record");
      file.queueCommand("write /record hello");
      file.queueCommand("cat /record");
      controller.runToEnd();
      ArrayList<String[]> rows = file.getHistoryRows();
      int count = 0;
      for(int i = 0; i < rows.size(); i++){
         if(rows.get(i)[7].equals("OK")) count++;
      }
      check(results, user + " identical script successful commands", successes, count);
      check(results, user + " identical script denied by policy", denied, security.metrics().get("denied operations"));
      check(results, user + " file creation state", user.equals("student"), file.getRoot().getChildren().containsKey("record"));
      if(user.equals("student")) check(results, "permitted bytes round-trip", "hello", rows.get(2)[8]);
   }

   private static void integrationCase(ArrayList<TestResult> results){
      SimulationController controller = IntegrationTests.scenario();
      SecurityManager security = attach(controller);
      security.login("root", "demo-root");
      security.changePermission("guest", "memory.access", false);
      security.changePermission("guest", "file.write", true);
      controller.runToEnd();
      ProcessManager process = (ProcessManager) controller.getManager("Process");
      MemoryManager memory = (MemoryManager) controller.getManager("Memory");
      FileManager file = (FileManager) controller.getManager("File");
      check(results, "two denied guest references change no frames", "2", memory.metrics().get("submitted references (count)"));
      check(results, "guest resumes after denied memory service", "TERMINATED", process.getProcesses().get(1).getState());
      check(results, "file inode rules still protect contents after a role grant", "Hello",
         file.getRoot().getChildren().get("docs").getChildren().get("notes.txt").getContent());
      check(results, "two memory denials plus one file denial in shared audit", "3", security.metrics().get("denied operations"));
      check(results, "rejected operations each produced an alert", "3", security.metrics().get("alerts"));
   }
}
