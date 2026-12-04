/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Final Experiment Replay
*/
import dashboard.GanttPanel;
import dashboard.MilestoneDemo;
import dashboard.RunExports;
import engine.Manager;
import engine.ScenarioFile;
import engine.SimTime;
import engine.SimulationController;
import managers.DeviceManager;
import managers.FileManager;
import managers.NetworkManager;
import managers.ParallelManager;
import managers.ProcessManager;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Properties;
import java.util.TreeMap;
import javax.swing.SwingUtilities;

public class FinalExperiments {
   private final Path output;
   private final ArrayList<String[]> rows = new ArrayList<String[]>();

   public FinalExperiments(Path output){
      this.output = output;
   }

   public static void main(String[] args) throws Exception {
      Path path = Path.of("exports", "final-experiments");
      if(args.length == 1) path = Path.of(args[0]);
      Files.createDirectories(path);
      FinalExperiments experiments = new FinalExperiments(path);
      experiments.processCases();
      experiments.serviceCases();
      experiments.parallelCases();
      experiments.integratedCases();
      experiments.stressCases();
      RunExports.writeTable(path.resolve("measurements.csv").toString(),
         new String[]{"Case","Manager","Measurement","Value"}, experiments.rows);
      System.out.println("Wrote experiment results to " + path.toAbsolutePath());
   }

   private Properties scenario(String name){
      Properties p = new Properties();
      p.setProperty("version", "1");
      p.setProperty("name", name);
      p.setProperty("seed", "42");
      p.setProperty("stopMs", "10000");
      return p;
   }

   private Properties fixture(String name, String manager, String file) throws Exception {
      Properties p = scenario(name);
      p.setProperty(manager + ".input", Files.readString(Path.of("data", file)));
      return p;
   }

   private void value(String name, String manager, String metric, Object amount){
      rows.add(new String[]{name,manager,metric,String.valueOf(amount)});
   }

   private SimulationController run(Properties p, String managerName) throws Exception {
      SimulationController sim = ScenarioFile.restore(p);
      sim.runToEnd();
      String name = p.getProperty("name");
      Manager manager = sim.getManager(managerName);
      TreeMap<String,String> metrics = new TreeMap<String,String>(manager.metrics());
      for(String key : metrics.keySet()) value(name, managerName, key, metrics.get(key));
      value(name, managerName, "logged events (all managers)", sim.getLog().getAll().size());
      return sim;
   }

   private void cpu(String name, String file, String policy, String quantum, String cs, String aging) throws Exception {
      Properties p = fixture(name, "Process", file);
      p.setProperty("Process.config.policy", policy);
      p.setProperty("Process.config.quantum", quantum);
      p.setProperty("Process.config.contextSwitch", cs);
      p.setProperty("Process.config.agingInterval", "1");
      p.setProperty("Process.config.agingStep", aging);
      p.setProperty("Process.config.priorityPreemptive", "true");
      ProcessManager cpu = (ProcessManager)run(p, "Process").getManager("Process");
      RunExports.writeTable(output.resolve(name + "-processes.csv").toString(), cpu.getResultHeaders(), cpu.getResultRows());
      RunExports.writeTable(output.resolve(name + "-gantt.csv").toString(),
         new String[]{"PID","Start ms","End ms","Duration ms"}, RunExports.ganttRows(cpu));
   }

   private void processCases() throws Exception {
      String base = "baseline/processes_baseline.csv";
      for(String q : new String[]{"2","4","8","16"})
         cpu("rr-q" + q, base, "RR", q, "0.1", "0");
      for(String cs : new String[]{"0","0.1","0.5","1"})
         cpu("fcfs-cs" + cs, base, "FCFS", "4", cs, "0");
      for(String aging : new String[]{"0","1"})
         cpu("aging-step" + aging, "samples/processes_aging.csv", "Priority (aging)", "4", "0", aging);
      cpu("srtf-stagger", base, "SRTF", "4", "0", "0");
      cpu("six-fcfs", "samples/processes_six_io.csv", "FCFS", "1", "0", "0");
      cpu("six-rr", "samples/processes_six_io.csv", "RR", "1", "0", "0");
      for(String q : new String[]{"0.5","2"})
         cpu("six-rr-q" + q, "samples/processes_six_io.csv", "RR", q, "0", "0");
   }

   private void serviceCases() throws Exception {
      for(String trace : new String[]{"trace","trace_locality_stress"}){
         for(String policy : new String[]{"FIFO","LRU","Optimal"}){
            for(String frames : new String[]{"2","3","4"}){
               String name = trace + "-" + policy + "-" + frames;
               Properties p = fixture(name,"Memory","m3/" + trace + ".txt");
               p.setProperty("Memory.config.policy",policy);
               p.setProperty("Memory.config.frames",frames);
               run(p,"Memory");
            }
         }
      }
      for(String user : new String[]{"student","guest"}){
         Properties p = fixture("file-" + user,"File","m3/fs_script.txt");
         p.setProperty("File.config.user",user);
         FileManager file = (FileManager)run(p,"File").getManager("File");
         RunExports.writeTable(output.resolve("file-" + user + ".csv").toString(),file.getHistoryHeaders(),file.getHistoryRows());
      }
      for(String policy : new String[]{"FCFS","SSTF","SCAN"}){
         Properties p = fixture("disk-" + policy,"Device","m4/devices.json");
         p.setProperty("Device.config.policy",policy);
         DeviceManager disk = (DeviceManager)run(p,"Device").getManager("Device");
         RunExports.writeTable(output.resolve("disk-" + policy + ".csv").toString(),disk.getHistoryHeaders(),disk.getHistoryRows());
         for(String start : new String[]{"20","80"}){
            p.setProperty("name","disk-" + policy + "-head" + start);
            p.setProperty("Device.config.diskStartCylinder",start);
            run(p,"Device");
         }
      }
      for(String policy : new String[]{"FIFO","Priority queuing"}){
         String name = policy.equals("FIFO") ? "network-fifo" : "network-priority";
         Properties p = fixture(name,"Network","m4/network.json");
         p.setProperty("Network.config.policy",policy);
         NetworkManager net = (NetworkManager)run(p,"Network").getManager("Network");
         RunExports.writeTable(output.resolve(name + ".csv").toString(),net.getHistoryHeaders(),net.getHistoryRows());
         String original = p.getProperty("Network.input");
         for(String capacity : new String[]{"1","4"}){
            p.setProperty("name",name + "-buffer" + capacity);
            p.setProperty("Network.input",original.replace("\"buffer\":2","\"buffer\":" + capacity));
            run(p,"Network");
         }
      }
   }

   private void parallelCases() throws Exception {
      for(String policy : new String[]{"Global ready queue","Static round robin"}){
         for(String cores : new String[]{"1","2","4"}){
            for(String overhead : new String[]{"0","0.2"}){
               String name = policy.split(" ")[0] + "-" + cores + "-dispatch" + overhead;
               Properties p = fixture(name,"Parallel","m4/parallel_tasks.csv");
               p.setProperty("Parallel.config.policy",policy);
               p.setProperty("Parallel.config.cores",cores);
               p.setProperty("Parallel.config.scheduleMs",overhead);
               run(p,"Parallel");
            }
         }
      }
      for(String kind : new String[]{"race","mutex","deadlock"}){
         Properties p = fixture("sync-" + kind,"Parallel","m4/parallel_" + kind + ".csv");
         ParallelManager manager = (ParallelManager)run(p,"Parallel").getManager("Parallel");
         RunExports.writeTable(output.resolve("sync-" + kind + ".csv").toString(),manager.getHistoryHeaders(),manager.getHistoryRows());
      }
   }

   private void integratedCases() throws Exception {
      for(int extra : new int[]{0,4}){
         Properties p = ScenarioFile.capture(MilestoneDemo.scenario());
         String processes = p.getProperty("Process.input").stripTrailing();
         String requests = p.getProperty("requests").stripTrailing();
         for(int i = 0; i < extra; i++){
            String pid = "E" + i;
            processes += "\n" + pid + ",0,2,2,student";
            requests += "\n" + pid + " 0.2 memory 0\n" + pid + " 0.5 memory 256";
            requests += "\n" + pid + " 1 device disk0 1.0 55\n" + pid + " 1.5 network A C 100 2 4";
         }
         p.setProperty("Process.input",processes + "\n");
         p.setProperty("requests",requests + "\n");
         SimulationController sim = ScenarioFile.restore(p);
         ScenarioFile.save(output.resolve("load-" + extra + ".scenario"),sim);
         sim.runToEnd();
         for(Manager manager : sim.getManagers()){
            TreeMap<String,String> metrics = new TreeMap<String,String>(manager.metrics());
            for(String key : metrics.keySet()) value("load-" + extra,manager.getName(),key,metrics.get(key));
         }
         RunExports.writeRun((ProcessManager)sim.getManager("Process"),sim,output.resolve("load-" + extra).toString());
         if(extra == 0){
            String firstLog = sim.getLog().toCsv();
            for(int trial = 1; trial <= 3; trial++){
               if(trial > 1){
                  sim.reset();
                  sim.runToEnd();
               }
               value("replay-" + trial,"System","elapsed ms",SimTime.format(sim.getClock().getTime()));
               value("replay-" + trial,"System","ordered log matches first run",firstLog.equals(sim.getLog().toCsv()));
            }
         }
      }
   }

   private void stressCases() throws Exception {
      int count = 250;
      StringBuilder processes = new StringBuilder("pid,arrival,burst,priority\n");
      StringBuilder commands = new StringBuilder();
      StringBuilder devices = new StringBuilder();
      StringBuilder packets = new StringBuilder();
      for(int i = 0; i < count; i++){
         if(i < 100) processes.append("S").append(i).append(",0,1,1\n");
         commands.append("mkfile /f").append(i).append("\n");
         if(i > 0){
            devices.append(",");
            packets.append(",");
         }
         devices.append("{\"id\":\"D").append(i).append("\",\"pid\":\"P1\",\"user\":\"student\",\"device\":\"disk0\",\"arrival\":0,\"service\":1,\"cylinder\":50}");
         packets.append("{\"id\":\"N").append(i).append("\",\"pid\":\"P1\",\"user\":\"student\",\"from\":\"A\",\"to\":\"B\",\"arrival\":").append(i).append(",\"bytes\":10,\"priority\":1,\"ttl\":2}");
      }
      Properties p = scenario("stress-process");
      p.setProperty("Process.input",processes.toString());
      SimulationController sim = run(p,"Process");
      final ProcessManager cpu = (ProcessManager)sim.getManager("Process");
      SwingUtilities.invokeAndWait(new Runnable(){
         public void run(){
            GanttPanel chart = new GanttPanel(cpu);
            chart.setSize(1000,190);
            BufferedImage image = new BufferedImage(1000,190,BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = image.createGraphics();
            chart.paint(graphics);
            graphics.dispose();
         }
      });
      value("stress-process","Dashboard","offscreen CPU Gantt intervals painted",cpu.getGantt().size());
      p = scenario("stress-files");
      p.setProperty("File.input",commands.toString());
      run(p,"File");
      p = scenario("stress-device");
      p.setProperty("Device.input","{\"devices\":[{\"id\":\"disk0\",\"type\":\"disk\"}],\"requests\":[" + devices + "],\"events\":[]}");
      run(p,"Device");
      p = scenario("stress-network");
      p.setProperty("Network.input","{\"nodes\":[\"A\",\"B\",\"C\"],\"links\":[{\"id\":\"AB\",\"from\":\"A\",\"to\":\"B\",\"bytesPerMs\":100,\"delay\":0.1,\"buffer\":2}],\"packets\":[" + packets + "],\"events\":[]}");
      run(p,"Network");
   }
}
