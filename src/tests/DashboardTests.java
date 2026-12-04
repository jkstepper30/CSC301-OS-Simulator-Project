/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - Dashboard display and export tests
 */
package tests;

import dashboard.GanttPanel;
import dashboard.MetricComparisonPanel;
import dashboard.RunExports;
import dashboard.ScenarioBuilderPanel;
import dashboard.StateTimelinePanel;
import engine.SimTime;
import engine.SimulationController;
import managers.ProcessManager;
import model.SimProcess;
import tests.TestRunner.TestResult;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;

public class DashboardTests {
   private static final String GROUP = "Dashboard";

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> results = new ArrayList<TestResult>();
      try {
         DefaultTableModel editorRows = new DefaultTableModel(new String[]{"pid"}, 0);
         editorRows.addRow(new String[]{ScenarioBuilderPanel.suggestProcessId(editorRows)});
         editorRows.addRow(new String[]{ScenarioBuilderPanel.suggestProcessId(editorRows)});
         editorRows.removeRow(0);
         results.add(new TestResult(GROUP, "Add after removing a row skips the surviving PID", "P3",
            ScenarioBuilderPanel.suggestProcessId(editorRows)));
         editorRows.setValueAt(" P2 ", 0, 0);
         results.add(new TestResult(GROUP, "Suggested PID honors a user-edited ID with surrounding spaces", "P3",
            ScenarioBuilderPanel.suggestProcessId(editorRows)));

         final SimulationController controller = new SimulationController();
         final ProcessManager manager = new ProcessManager(controller.getLog(), controller.getClock());
         controller.addManager(manager);
         HashMap<String, String> config = new HashMap<String, String>();
         config.put("policy", "SRTF");
         config.put("contextSwitch", "0.1");
         if(!manager.configure(config) || !manager.load("data/samples/processes_six_io.csv"))
            throw new IllegalStateException(manager.validate().toString());
         controller.setStopTime(SimTime.parseMillis("100"));
         controller.setScenarioName("six processes with I/O");
         controller.runToEnd();
         final ProcessManager comparison = manager.compare("RR", controller.getStopTime(), controller.getSeed());
         String before = fingerprint(manager, controller);

         // A repaint must not run an algorithm or change live results.
         Runnable drawCharts = new Runnable(){
            public void run(){
               GanttPanel gantt = new GanttPanel(manager);
               StateTimelinePanel states = new StateTimelinePanel(manager);
               MetricComparisonPanel metrics = new MetricComparisonPanel();
               metrics.setMetrics(manager.metrics(), comparison.metrics());
               paint(gantt);
               paint(states);
               paint(metrics);
               gantt.refresh();
               states.refresh();
               paint(gantt);
               paint(states);
            }
         };
         if(SwingUtilities.isEventDispatchThread()) drawCharts.run();
         else SwingUtilities.invokeAndWait(drawCharts);
         results.add(new TestResult(GROUP, "Charts and refresh preserve live state, time and events", "true", "" + before.equals(fingerprint(manager, controller))));

         Path folder = Files.createTempDirectory("os-simulator-dashboard-");
         RunExports.writeRun(manager, controller, folder.toString());
         results.add(new TestResult(GROUP, "Export preserves live state, time and events", "true", "" + before.equals(fingerprint(manager, controller))));
         String[] names = {"configuration.csv", "processes.csv", "process_results.csv", "states.csv", "gantt.csv", "metrics.csv", "events.csv", "summary.txt", "cpu_gantt.png"};
         int complete = 0;
         for(int i = 0; i < names.length; i++){
            if(Files.size(folder.resolve(names[i])) > 0) complete++;
         }
         results.add(new TestResult(GROUP, "Run bundle has all reproducibility files", "" + names.length, "" + complete));
         String summary = Files.readString(folder.resolve("summary.txt"));
         results.add(new TestResult(GROUP, "Text summary identifies run, seed and actual elapsed time", "true",
            "" + (summary.contains(controller.getScenarioName()) && summary.contains("Seed: 42")
            && summary.contains("Simulated time (ms): " + SimTime.format(controller.getClock().getTime())))));
         BufferedImage chart = javax.imageio.ImageIO.read(folder.resolve("cpu_gantt.png").toFile());
         results.add(new TestResult(GROUP, "Exported Gantt is a readable 1200 by 155 image", "1200x155",
            chart.getWidth() + "x" + chart.getHeight()));

         SimulationController replayController = new SimulationController();
         ProcessManager replay = new ProcessManager(replayController.getLog(), replayController.getClock());
         replayController.addManager(replay);
         Files.createDirectories(Path.of("data/scenarios"));
         Path imported = Files.createTempFile(Path.of("data/scenarios"), "export-roundtrip-", ".csv");
         Files.copy(folder.resolve("processes.csv"), imported, StandardCopyOption.REPLACE_EXISTING);
         boolean loaded = replay.load(imported.toString());
         results.add(new TestResult(GROUP, "Exported input reloads with fractional times and optional I/O", inputRows(manager), loaded ? inputRows(replay) : replay.validate().toString()));
         replay.configure(config);
         replayController.setStopTime(controller.getStopTime());
         replayController.setSeed(controller.getSeed());
         replayController.runToEnd();
         results.add(new TestResult(GROUP, "Exported input reproduces scheduler results", rows(manager.getResultRows()), rows(replay.getResultRows())));

         String settings = Files.readString(folder.resolve("configuration.csv"), StandardCharsets.UTF_8);
         boolean exact = settings.contains("seed,42") && settings.contains("stop_ms,100") && settings.contains("contextSwitch,0.1") && settings.contains("policy,SRTF");
         results.add(new TestResult(GROUP, "Configuration preserves seed, horizon, policy and fractional cost", "true", "" + exact));
         String events = Files.readString(folder.resolve("events.csv"), StandardCharsets.UTF_8);
         results.add(new TestResult(GROUP, "Event export keeps fractional millisecond timestamps", "true", "" + events.contains(",0.5,")));
         String stateText = Files.readString(folder.resolve("states.csv"), StandardCharsets.UTF_8);
         results.add(new TestResult(GROUP, "State export includes the I/O block and resumption", "true", "" + (stateText.contains("RUNNING,BLOCKED") && stateText.contains("BLOCKED,READY"))));
         for(int i = 0; i < names.length; i++) Files.delete(folder.resolve(names[i]));
         Files.delete(folder);
         Files.delete(imported);
      } catch(Exception exception){
         results.add(new TestResult(GROUP, "Dashboard test setup and execution", "no exception", exception.toString()));
      }
      return results;
   }

   private static void paint(JPanel panel){
      panel.setSize(1000, 360);
      BufferedImage buffer = new BufferedImage(1000, 360, BufferedImage.TYPE_INT_RGB);
      Graphics2D graphics = buffer.createGraphics();
      panel.paint(graphics);
      graphics.dispose();
   }

   private static String fingerprint(ProcessManager manager, SimulationController controller){
      return controller.getClock().getTime() + "|" + controller.getLog().size() + "|" + rows(manager.getResultRows())
         + "|" + rows(manager.getStateRows()) + "|" + manager.metrics().toString();
   }

   private static String inputRows(ProcessManager manager){
      StringBuilder text = new StringBuilder();
      ArrayList<SimProcess> processes = manager.getProcesses();
      for(int i = 0; i < processes.size(); i++){
         SimProcess process = processes.get(i);
         text.append(process.getPid()).append(':').append(process.getArrival()).append(':').append(process.getBurst()).append(':')
            .append(process.getPriority()).append(':').append(process.getIoAfter()).append(':').append(process.getIoDuration()).append(';');
      }
      return text.toString();
   }

   private static String rows(ArrayList<String[]> rows){
      StringBuilder text = new StringBuilder();
      for(int i = 0; i < rows.size(); i++){
         String[] row = rows.get(i);
         for(int j = 0; j < row.length; j++) text.append(row[j]).append('|');
         text.append(';');
      }
      return text.toString();
   }

   public static void main(String[] args){
      ArrayList<TestResult> results = runAll();
      int passed = TestRunner.countPassed(results);
      for(int i = 0; i < results.size(); i++){
         TestResult result = results.get(i);
         System.out.println((result.passed() ? "PASS " : "FAIL ") + result.getName());
         if(!result.passed()) System.out.println("Expected: " + result.getExpected() + "\nActual: " + result.getActual());
      }
      System.out.println(passed + " / " + results.size() + " dashboard checks passed");
      if(passed != results.size()) System.exit(1);
   }
}
