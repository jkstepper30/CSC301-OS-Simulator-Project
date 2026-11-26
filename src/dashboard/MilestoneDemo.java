/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 4 - Shared-clock demonstration
*/
package dashboard;

import engine.Manager;
import engine.ScenarioFile;
import engine.SimTime;
import engine.SimulationController;
import managers.ProcessManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public class MilestoneDemo {
   public static SimulationController scenario() throws IOException {
      Properties p = new Properties();
      p.setProperty("version", "1");
      p.setProperty("name", "M4 shared requests");
      p.setProperty("seed", "42");
      p.setProperty("stopMs", "1000");
      p.setProperty("Process.input", read("m4/processes.csv"));
      p.setProperty("Process.config.contextSwitch", "0");
      p.setProperty("Memory.config.mode", "process");
      p.setProperty("Memory.config.addressSpace", "private");
      p.setProperty("File.config.mode", "process");
      p.setProperty("Security.config.demoLogin", "student");
      p.setProperty("Security.input", read("m4/security.json"));
      p.setProperty("Device.input", read("m4/devices.json"));
      p.setProperty("Network.input", read("m4/network.json"));
      p.setProperty("Parallel.input", read("m4/parallel_integrated.csv"));
      p.setProperty("Device.config.mode", "process");
      p.setProperty("Network.config.mode", "process");
      p.setProperty("Parallel.config.mode", "process");
      p.setProperty("requests", read("m4/process_requests.txt"));
      return ScenarioFile.restore(p);
   }

   private static String read(String path) throws IOException {
      return Files.readString(Path.of("data", path));
   }

   public static void main(String[] args) throws IOException {
      SimulationController sim = scenario();
      sim.runToEnd();
      ProcessManager cpu = (ProcessManager) sim.getManager("Process");
      RunExports.writeRun(cpu, sim, "exports/current");
      System.out.println("Group 6 | M4 shared requests | seed " + sim.getSeed());
      System.out.println("Last event at " + SimTime.format(sim.getClock().getTime()) + " ms");
      for(Manager manager : sim.getManagers())
         System.out.println(manager.getName() + ": " + manager.metrics());
      System.out.println("Ordered events and manager tables saved in exports/current");
   }
}
