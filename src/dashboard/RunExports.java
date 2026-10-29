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
import model.GanttSlice;
import model.SimProcess;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;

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
         input.add(new String[]{process.getPid(), SimTime.format(process.getArrival()), SimTime.format(process.getBurst()), "" + process.getPriority(), SimTime.format(process.getIoAfter()), SimTime.format(process.getIoDuration())});
      }
      writeTable(directory + "/processes.csv", new String[]{"pid", "arrival", "burst", "priority", "ioAfter", "ioDuration"}, input);
   }
}
