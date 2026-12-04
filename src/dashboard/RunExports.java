/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - Reproducible run exports
 */
package dashboard;

import engine.SimTime;
import engine.SimEvent;
import engine.SimulationController;
import managers.ProcessManager;
import managers.MemoryManager;
import managers.FileManager;
import engine.Manager;
import model.GanttSlice;
import model.SimProcess;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.nio.file.Files;
import java.nio.file.Path;

public class RunExports {
   public static String csvCell(String text){
      if(text == null) return "";
      if(text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r"))
         return "\"" + text.replace("\"", "\"\"") + "\"";
      return text;
   }

   public static void writeTable(String path, String[] headers, ArrayList<String[]> rows) throws IOException {
      PrintWriter output = new PrintWriter(path, StandardCharsets.UTF_8);
      writeRow(output, headers);
      for(int i = 0; i < rows.size(); i++) writeRow(output, rows.get(i));
      output.close();
      if(output.checkError()) throw new IOException("Could not finish writing " + path);
   }

   private static void writeRow(PrintWriter output, String[] row){
      for(int i = 0; i < row.length; i++){
         if(i > 0) output.print(",");
         output.print(csvCell(row[i]));
      }
      output.println();
   }

   public static ArrayList<String[]> ganttRows(ProcessManager manager){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      ArrayList<GanttSlice> slices = manager.getGantt();
      for(int i = 0; i < slices.size(); i++){
         GanttSlice slice = slices.get(i);
         rows.add(new String[]{slice.getLabel(), SimTime.format(slice.getStart()), SimTime.format(slice.getEnd()), SimTime.format(slice.getLength())});
      }
      return rows;
   }

   public static void writeRun(ProcessManager manager, SimulationController controller, String directory) throws IOException {
      writeProcess(manager, controller.getSeed(), controller.getStopTime(), controller.getScenarioName(), directory);
      if(!controller.getLog().exportCsv(directory + "/events.csv")) throw new IOException("Could not write event log.");
      if(!manager.hasRequests() && controller.getManager("Memory") instanceof MemoryManager)
         writeMemory((MemoryManager) controller.getManager("Memory"), directory + "/memory");
      if(!manager.hasRequests() && controller.getManager("File") instanceof FileManager)
         writeFile((FileManager) controller.getManager("File"), directory + "/files");
      for(Manager service : controller.getManagers()){
         String name = service.getName();
         if(name.equals("Process") || name.equals("Memory") || name.equals("File")) continue;
         String folder = directory + "/" + name.toLowerCase(java.util.Locale.ROOT);
         writeManagerSettings(service, controller, folder);
         writeTable(folder + "/state.csv", service.getTableHeaders(), service.getTableRows());
         writeEvents(controller.getLog().filter(name, ""), folder + "/events.csv");
         if(service instanceof managers.DeviceManager){
            managers.DeviceManager device = (managers.DeviceManager) service;
            writeTable(folder + "/history.csv", device.getHistoryHeaders(), device.getHistoryRows());
         } else if(service instanceof managers.NetworkManager){
            managers.NetworkManager network = (managers.NetworkManager) service;
            writeTable(folder + "/history.csv", network.getHistoryHeaders(), network.getHistoryRows());
         } else if(service instanceof managers.SecurityManager){
            managers.SecurityManager security = (managers.SecurityManager) service;
            writeTable(folder + "/audit.csv", security.getAuditHeaders(), security.getAuditRows());
         } else if(service instanceof managers.ParallelManager){
            managers.ParallelManager parallel = (managers.ParallelManager) service;
            writeTable(folder + "/history.csv", parallel.getHistoryHeaders(), parallel.getHistoryRows());
            writeTable(folder + "/cores.csv", new String[]{"core","task","activity","start_tick","end_tick"}, parallel.getGanttRows());
         }
      }
      writeSummary(controller, Path.of(directory, "summary.txt"));
      writeCpuChart(manager, new File(directory, "cpu_gantt.png"));
   }

   private static void writeSummary(SimulationController sim, Path path) throws IOException {
      StringBuilder text = new StringBuilder();
      text.append("Group 6 OS Simulator\n").append(sim.getScenarioName()).append('\n');
      text.append("Run state: ").append(sim.getRunState()).append("\nSeed: ").append(sim.getSeed());
      text.append("\nSimulated time (ms): ").append(SimTime.format(sim.getClock().getTime()));
      text.append("\nEvents: ").append(sim.getLog().size()).append('\n');
      for(Manager manager : sim.getManagers()){
         text.append('\n').append(manager.getName()).append('\n');
         HashMap<String,String> values = manager.metrics();
         for(String key : values.keySet()) text.append(key).append(": ").append(values.get(key)).append('\n');
      }
      Files.writeString(path, text);
   }

   private static void writeCpuChart(final ProcessManager manager, File target) throws IOException {
      final BufferedImage image = new BufferedImage(1200, 155, BufferedImage.TYPE_INT_RGB);
      Runnable draw = new Runnable(){
         public void run(){
            GanttPanel chart = new GanttPanel(manager);
            chart.setSize(image.getWidth(), image.getHeight());
            Graphics2D graphics = image.createGraphics();
            try { chart.paint(graphics); }
            finally { graphics.dispose(); }
         }
      };
      try {
         if(SwingUtilities.isEventDispatchThread()) draw.run();
         else SwingUtilities.invokeAndWait(draw);
      } catch(InterruptedException error){
         Thread.currentThread().interrupt();
         throw new IOException("CPU chart export interrupted", error);
      } catch(java.lang.reflect.InvocationTargetException error){
         throw new IOException("Could not draw CPU chart", error.getCause());
      }
      if(!ImageIO.write(image, "png", target)) throw new IOException("Could not write CPU chart");
   }

   public static void writeProcess(ProcessManager manager, long seed, int stop, String scenario, String directory) throws IOException {
      File folder = new File(directory);
      if(!folder.isDirectory() && !folder.mkdirs()) throw new IOException("Cannot create " + directory);
      ArrayList<String[]> configuration = new ArrayList<String[]>();
      configuration.add(new String[]{"scenario", scenario});
      configuration.add(new String[]{"seed", "" + seed});
      configuration.add(new String[]{"stop_ms", SimTime.format(stop)});
      configuration.add(new String[]{"time_unit_ms", "0.1"});
      String[] keys = manager.getConfigKeys();
      for(int i = 0; i < keys.length; i++) configuration.add(new String[]{keys[i], manager.getConfigValue(keys[i])});
      writeTable(directory + "/configuration.csv", new String[]{"setting", "value"}, configuration);
      ArrayList<String[]> events = new ArrayList<String[]>();
      ArrayList<SimEvent> log = manager.getEvents();
      for(int i = 0; i < log.size(); i++) events.add(log.get(i).toRow());
      writeTable(directory + "/events.csv", new String[]{"sequence", "timestamp_ms", "manager", "event", "entity", "action", "previous_state", "new_state", "outcome", "cost_ms", "message", "scenario"}, events);
      writeTable(directory + "/process_results.csv", manager.getResultHeaders(), manager.getResultRows());
      writeTable(directory + "/states.csv", manager.getStateHeaders(), manager.getStateRows());
      writeTable(directory + "/gantt.csv", new String[]{"label", "start_ms", "end_ms", "duration_ms"}, ganttRows(manager));
      ArrayList<String[]> metrics = new ArrayList<String[]>();
      HashMap<String, String> values = manager.metrics();
      for(String key : values.keySet()) metrics.add(new String[]{key, values.get(key)});
      writeTable(directory + "/metrics.csv", new String[]{"metric", "value"}, metrics);
      ArrayList<String[]> input = new ArrayList<String[]>();
      ArrayList<SimProcess> processes = manager.getProcesses();
      for(int i = 0; i < processes.size(); i++){
         SimProcess process = processes.get(i);
         input.add(new String[]{process.getPid(), SimTime.format(process.getArrival()), SimTime.format(process.getBurst()), "" + process.getPriority(), SimTime.format(process.getIoAfter()), SimTime.format(process.getIoDuration()), process.getUser()});
      }
      writeTable(directory + "/processes.csv", new String[]{"pid", "arrival", "burst", "priority", "ioAfter", "ioDuration", "user"}, input);
      if(manager.hasRequests()){
         java.nio.file.Files.writeString(java.nio.file.Path.of(directory, "process_requests.txt"), manager.requestText());
         SimulationController integrated = manager.getController();
         if(integrated.getManager("Memory") instanceof MemoryManager)
            writeMemory((MemoryManager) integrated.getManager("Memory"), directory + "/memory");
         if(integrated.getManager("File") instanceof FileManager)
            writeFile((FileManager) integrated.getManager("File"), directory + "/files");
      }
   }

   private static void writeManagerSettings(Manager manager, SimulationController controller, String directory) throws IOException {
      java.nio.file.Files.createDirectories(java.nio.file.Path.of(directory));
      ArrayList<String[]> rows = new ArrayList<String[]>();
      String[] keys = manager.getConfigKeys();
      for(int i = 0; i < keys.length; i++) rows.add(new String[]{keys[i], manager.getConfigValue(keys[i])});
      if(controller != null){
         rows.add(new String[]{"seed", "" + controller.getSeed()});
         rows.add(new String[]{"stop_ms", SimTime.format(controller.getStopTime())});
         rows.add(new String[]{"scenario", controller.getScenarioName()});
      }
      rows.add(new String[]{"time_unit_ms", "0.1"});
      writeTable(directory + "/configuration.csv", new String[]{"setting", "value"}, rows);
      rows.clear();
      HashMap<String, String> metrics = manager.metrics();
      for(String key : metrics.keySet()) rows.add(new String[]{key, metrics.get(key)});
      writeTable(directory + "/metrics.csv", new String[]{"metric", "value"}, rows);
   }

   private static void writeEvents(ArrayList<SimEvent> events, String path) throws IOException {
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < events.size(); i++) rows.add(events.get(i).toRow());
      writeTable(path, new String[]{"sequence", "timestamp_ms", "manager", "event", "entity", "action", "previous_state", "new_state", "outcome", "cost_ms", "message", "scenario"}, rows);
   }

   public static void writeMemory(MemoryManager manager, String directory) throws IOException {
      writeManagerSettings(manager, manager.getController(), directory);
      writeTable(directory + "/history.csv", manager.getHistoryHeaders(), manager.getHistoryRows());
      writeTable(directory + "/frames.csv", manager.getFrameHeaders(), manager.getFrameRows());
      writeTable(directory + "/page_table.csv", manager.getPageTableHeaders(), manager.getPageTableRows());
      writeEvents(manager.getEvents(), directory + "/events.csv");
      StringBuilder trace = new StringBuilder();
      ArrayList<model.MemoryReference> input = manager.getReferences();
      for(int i = 0; i < input.size(); i++){
         model.MemoryReference reference = input.get(i);
         if(!reference.getPid().equals("-")) trace.append(reference.getPid()).append(' ');
         trace.append(reference.getRawAddress()).append('\n');
      }
      java.nio.file.Files.writeString(java.nio.file.Path.of(directory, "trace.txt"), trace.toString());
   }

   public static void writeFile(FileManager manager, String directory) throws IOException {
      writeManagerSettings(manager, manager.getController(), directory);
      writeTable(directory + "/history.csv", manager.getHistoryHeaders(), manager.getHistoryRows());
      writeTable(directory + "/tree.csv", manager.getTreeHeaders(), manager.getTreeRows());
      writeEvents(manager.getEvents(), directory + "/events.csv");
      StringBuilder script = new StringBuilder();
      ArrayList<model.FileCommand> input = manager.getCommands();
      for(int i = 0; i < input.size(); i++) script.append(input.get(i).toString()).append('\n');
      java.nio.file.Files.writeString(java.nio.file.Path.of(directory, "script.txt"), script.toString());
   }
}
