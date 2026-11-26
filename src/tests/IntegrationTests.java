/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 3 Shared Manager Verification
*/
package tests;

import dashboard.RunExports;
import engine.SimEvent;
import engine.EventLog;
import engine.SimClock;
import engine.SimulationController;
import managers.FileManager;
import managers.MemoryManager;
import managers.ProcessManager;
import model.SimProcess;
import tests.TestRunner.TestResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;

// Expected times come from the worked timeline in expected_results/m3_worked_solutions.md.
public class IntegrationTests {
   private static final String GROUP = "Integration";

   private static void check(ArrayList<TestResult> results, String name, Object expected, Object actual){
      results.add(new TestResult(GROUP, name, "" + expected, "" + actual));
   }

   private static HashMap<String, String> setting(String key, String value){
      HashMap<String, String> settings = new HashMap<String, String>();
      settings.put(key, value);
      return settings;
   }

   public static SimulationController scenario(){
      SimulationController controller = new SimulationController();
      ProcessManager process = new ProcessManager(controller.getLog(), controller.getClock());
      MemoryManager memory = new MemoryManager(controller.getLog(), controller.getClock());
      FileManager file = new FileManager(controller.getLog(), controller.getClock());
      controller.addManager(process);
      controller.addManager(memory);
      controller.addManager(file);
      HashMap<String, String> settings = setting("policy", "FCFS");
      settings.put("contextSwitch", "0");
      if(!process.configure(settings)) throw new IllegalStateException(process.validate().toString());
      settings = setting("policy", "FIFO");
      settings.put("mode", "process");
      settings.put("pageSize", "256");
      settings.put("frames", "3");
      settings.put("accessLatency", "0.1");
      settings.put("faultLatency", "2");
      if(!memory.configure(settings)) throw new IllegalStateException(memory.validate().toString());
      settings = setting("mode", "process");
      settings.put("opLatency", "1");
      if(!file.configure(settings)) throw new IllegalStateException(file.validate().toString());
      if(!process.load("data/m3/processes.csv") || !process.loadRequests("data/m3/process_requests.txt"))
         throw new IllegalStateException(process.validate().toString());
      controller.setStopTime(1000);
      controller.setSeed(42);
      controller.setScenarioName("M3 integration");
      return controller;
   }

   private static String eventText(SimulationController controller){
      return controller.getLog().toCsv();
   }

   private static String rows(ArrayList<String[]> values){
      StringBuilder text = new StringBuilder();
      for(int i = 0; i < values.size(); i++) text.append(String.join("|", values.get(i))).append('\n');
      return text.toString();
   }

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> results = new ArrayList<TestResult>();
      try {
         checkTimeline(results);
         checkReplayAndComparison(results);
         checkValidation(results);
         checkExport(results);
      } catch(Exception ex){
         check(results, "integration checks complete without exception", "no exception", ex.toString());
      }
      return results;
   }

   private static void checkTimeline(ArrayList<TestResult> results){
      SimulationController controller = scenario();
      ProcessManager process = (ProcessManager) controller.getManager("Process");
      MemoryManager memory = (MemoryManager) controller.getManager("Memory");
      FileManager file = (FileManager) controller.getManager("File");
      controller.setStopTime(10);
      controller.runToEnd();
      SimProcess p1 = process.getProcesses().get(0);
      check(results, "file call blocks P1 at 0.5 ms", "BLOCKED 35", p1.getState() + " " + p1.getRemaining());
      check(results, "unfinished mkdir has no early mutation", 1, file.getTreeRows().size());
      controller.setStopTime(40);
      controller.runToEnd();
      check(results, "P2 stays blocked during its page fault", "BLOCKED 30", process.getProcesses().get(1).getState() + " " + process.getProcesses().get(1).getRemaining());
      check(results, "unfinished fault is not installed or counted", "0", memory.metrics().get("references (count)"));
      controller.setStopTime(1000);
      controller.runToEnd();
      SimProcess p2 = process.getProcesses().get(1);
      check(results, "P1 completion/wait/block ticks", "113/11/62", p1.getCompletionTime() + "/" + p1.getWaiting() + "/" + p1.getBlockedTime());
      check(results, "P2 completion/wait/block ticks", "103/6/42", p2.getCompletionTime() + "/" + p2.getWaiting() + "/" + p2.getBlockedTime());
      check(results, "CPU conservation: 7.5 useful + 3.8 idle = 11.3 ms", "7.5/3.8/11.3", process.metrics().get("useful CPU time (ms)") + "/" + process.metrics().get("idle time (ms)") + "/" + process.metrics().get("elapsed time (ms)"));
      check(results, "both callers terminate after service", "TERMINATED/TERMINATED", p1.getState() + "/" + p2.getState());
      check(results, "shared pages: two faults followed by two hits", "2/2/0/4.4", memory.metrics().get("faults (count)") + "/" + memory.metrics().get("hits (count)") + "/" + memory.metrics().get("evictions (count)") + "/" + memory.metrics().get("completed service cost (ms)"));
      check(results, "authorized and denied file calls complete", "5/1/5/10", file.metrics().get("successful operations (count)") + "/" + file.metrics().get("failed operations (count)") + "/" + file.metrics().get("bytes written") + "/" + file.metrics().get("bytes read"));
      check(results, "denied guest write preserves owner data", "Hello", file.getRoot().getChildren().get("docs").getChildren().get("notes.txt").getContent());
      String[] denied = file.getHistoryRows().get(3);
      check(results, "file request uses process identity, not console user", "P2/guest/ERROR", denied[3] + "/" + denied[4] + "/" + denied[7]);
      int blocked = 0;
      int resumed = 0;
      int lastTime = -1;
      boolean ordered = true;
      boolean correlated = true;
      ArrayList<SimEvent> events = controller.getLog().filter("All", "");
      for(int i = 0; i < events.size(); i++){
         SimEvent event = events.get(i);
         if(event.getPreviousState().equals("RUNNING") && event.getNewState().equals("BLOCKED")) blocked++;
         if(event.getPreviousState().equals("BLOCKED") && event.getNewState().equals("READY")) resumed++;
         if(event.getTimestamp() < lastTime) ordered = false;
         lastTime = event.getTimestamp();
         if(!event.getCorrelationId().equals("SCN-M3 integration-seed-42")) correlated = false;
      }
      check(results, "all ten requests block and resume once, including denial", "10/10", blocked + "/" + resumed);
      check(results, "all manager events share ordered time and scenario", "true/true", ordered + "/" + correlated);
   }

   private static void checkReplayAndComparison(ArrayList<TestResult> results){
      SimulationController controller = scenario();
      ProcessManager process = (ProcessManager) controller.getManager("Process");
      controller.runToEnd();
      String before = eventText(controller);
      String expectedRows = rows(process.getResultRows());
      controller.reset();
      check(results, "reset clears files and memory", "1/0", ((FileManager) controller.getManager("File")).getTreeRows().size() + "/" + ((MemoryManager) controller.getManager("Memory")).getHistoryRows().size());
      controller.runToEnd();
      check(results, "reset deterministically replays every manager event", true, before.equals(eventText(controller)));
      String[] policies = {"FCFS", "SJF", "SRTF", "RR", "Priority (aging)"};
      for(int i = 0; i < policies.length; i++){
         ProcessManager copy = process.compare(policies[i], 1000, 42);
         MemoryManager memoryCopy = (MemoryManager) copy.getController().getManager("Memory");
         FileManager fileCopy = (FileManager) copy.getController().getManager("File");
         check(results, policies[i] + " comparison executes every process/request", "2/4/6", copy.metrics().get("completed (count)") + "/" + memoryCopy.getHistoryRows().size() + "/" + fileCopy.getHistoryRows().size());
         if(i == 0) check(results, "same-policy comparison reproduces live metrics", expectedRows, rows(copy.getResultRows()));
      }
      check(results, "comparisons preserve all live manager events", true, before.equals(eventText(controller)));
   }

   private static void checkValidation(ArrayList<TestResult> results) throws Exception {
      SimulationController controller = scenario();
      ProcessManager process = (ProcessManager) controller.getManager("Process");
      MemoryManager memory = (MemoryManager) controller.getManager("Memory");
      FileManager file = (FileManager) controller.getManager("File");
      String original = process.requestText();
      String[] invalid = {"UNKNOWN 1 memory 0", "P1 0 memory 0", "P1 4 memory 0", "P1 1 memory -1", "P1 1 memory 0\nP1 1 file ls /", "P1 1 file sudo root", "P1 2 memory 0\nP1 1 memory 1"};
      Files.createDirectories(Path.of("data/scenarios"));
      Path temp = Files.createTempFile(Path.of("data/scenarios"), "invalid-requests-", ".txt");
      try {
         for(int i = 0; i < invalid.length; i++){
            Files.writeString(temp, invalid[i] + "\n");
            check(results, "request import rejects invalid case " + (i + 1) + " atomically", "false/true", process.loadRequests(temp.toString()) + "/" + original.equals(process.requestText()));
         }
         Files.writeString(temp, "\uFEFF" + original);
         check(results, "UTF-8 BOM request script preserves exact requests", "true/true",
            process.loadRequests(temp.toString()) + "/" + original.equals(process.requestText()));
         ProcessManager unbound = new ProcessManager(new EventLog(), new SimClock());
         unbound.load("data/m3/processes.csv");
         Files.writeString(temp, "P1 1 memory 0\n");
         check(results, "unbound process can validate memory request syntax", true, unbound.loadRequests(temp.toString()));
         String retained = unbound.requestText();
         boolean missingManager = false;
         try {
            unbound.compare("FCFS", 1000, 42);
         } catch(IllegalStateException ex){
            missingManager = ex.getMessage().contains("Attach the Memory Manager");
         }
         check(results, "unbound comparison reports missing manager without null dereference", true, missingManager);
         check(results, "rejected comparison preserves source input and state", "true/NEW",
            retained.equals(unbound.requestText()) + "/" + unbound.getProcesses().get(0).getState());
         SimulationController spacing = scenario();
         ProcessManager spacedProcess = (ProcessManager) spacing.getManager("Process");
         String spacedRequests = "P1 0.5 file mkfile /spacing\nP1 1 file write /spacing Hello  \nP1 1.5 file append /spacing ! \nP1 2 file cat /spacing\n";
         Files.writeString(temp, spacedRequests);
         boolean loaded = spacedProcess.loadRequests(temp.toString());
         check(results, "request text/export preserves trailing payload spaces", true,
            loaded && spacedProcess.requestText().endsWith(spacedRequests));
         spacing.runToEnd();
         FileManager spacedFile = (FileManager) spacing.getManager("File");
         check(results, "process write and append keep literal trailing spaces", "Hello  ! /9",
            spacedFile.getRoot().getChildren().get("spacing").getContent() + "/" + spacedFile.metrics().get("bytes written"));
      } finally {
         Files.deleteIfExists(temp);
      }
      check(results, "request import cannot read outside data", false, process.loadRequests("README.md"));
      check(results, "offline Optimal rejected for online process mode", false, memory.configure(setting("policy", "Optimal")));
      file.configure(setting("mode", "script"));
      check(results, "mismatched manager mode is reported before Run", true, !process.integrationProblem().isEmpty());
      boolean wrongMode = false;
      try {
         process.compare("FCFS", 1000, 42);
      } catch(IllegalStateException ex){
         wrongMode = ex.getMessage().contains("mode to process");
      }
      check(results, "comparison rejects mismatched manager mode before cloning", true, wrongMode);
      file.configure(setting("mode", "process"));
      check(results, "corrected modes allow integrated Run", "", process.integrationProblem());
      controller.runToEnd();
      check(results, "invalid edits did not replace valid requests", "2", process.metrics().get("completed (count)"));
      // Even when another manager initializes first, a bad setup must roll back.
      SimulationController invalidController = new SimulationController();
      MemoryManager earlyMemory = new MemoryManager(invalidController.getLog(), invalidController.getClock());
      ProcessManager lateProcess = new ProcessManager(invalidController.getLog(), invalidController.getClock());
      invalidController.addManager(earlyMemory);
      invalidController.addManager(lateProcess);
      earlyMemory.load("data/m3/trace.txt");
      lateProcess.load("data/m3/processes.csv");
      Path request = Files.createTempFile(Path.of("data/scenarios"), "mode-requests-", ".txt");
      try {
         Files.writeString(request, "P1 1 memory 0\n");
         lateProcess.loadRequests(request.toString());
         for(int i = 0; i < 2; i++){
            boolean rejected = false;
            try { invalidController.runToEnd(); }
            catch(IllegalStateException ex){ rejected = true; }
            check(results, "initialization failure rolls back on attempt " + (i + 1), "true/false/STOPPED/0", rejected + "/" + invalidController.isInitialized() + "/" + invalidController.getRunState() + "/" + invalidController.getLog().size());
         }
      } finally { Files.deleteIfExists(request); }
   }

   private static void checkExport(ArrayList<TestResult> results) throws Exception {
      SimulationController controller = scenario();
      ProcessManager process = (ProcessManager) controller.getManager("Process");
      controller.runToEnd();
      String before = eventText(controller);
      Path directory = Files.createTempDirectory("os-simulator-m3-export-");
      try {
         RunExports.writeRun(process, controller, directory.toString());
         String[] required = {"events.csv", "process_requests.txt", "memory/history.csv", "memory/frames.csv", "memory/page_table.csv", "files/history.csv", "files/tree.csv", "files/events.csv"};
         int included = 0;
         for(int i = 0; i < required.length; i++) if(Files.size(directory.resolve(required[i])) > 0) included++;
         check(results, "export includes all M3 evidence tables", required.length, included);
         String exportedEvents = Files.readString(directory.resolve("events.csv"));
         check(results, "combined event CSV includes Process Memory and File", true, exportedEvents.contains(",Memory,") && exportedEvents.contains(",File,") && exportedEvents.contains(",Process,"));
         check(results, "export preserves process users and exact request inputs", true, Files.readString(directory.resolve("processes.csv")).contains(",guest") && Files.readString(directory.resolve("process_requests.txt")).equals(process.requestText()));
         check(results, "export leaves live simulation unchanged", true, before.equals(eventText(controller)));
      } finally {
         deleteTemporary(directory.toFile());
      }
   }

   private static void deleteTemporary(java.io.File directory){
      java.io.File[] files = directory.listFiles();
      if(files != null){
         for(int i = 0; i < files.length; i++){
            if(files[i].isDirectory()) deleteTemporary(files[i]);
            else files[i].delete();
         }
      }
      directory.delete();
   }
}
