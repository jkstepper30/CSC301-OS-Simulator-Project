/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 4 - Portable scenarios and cross-manager checks
*/
package tests;

import dashboard.MilestoneDemo;
import engine.Manager;
import engine.ScenarioFile;
import engine.SimEvent;
import engine.SimulationController;
import managers.ProcessManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Properties;
import tests.TestRunner.TestResult;

public class ScenarioTests {
   private static void check(ArrayList<TestResult> rows, String name, Object expected, Object actual){
      rows.add(new TestResult("Scenario", name, String.valueOf(expected), String.valueOf(actual)));
   }

   private static boolean hasTransition(SimulationController sim, String pid, String state, String message){
      for(SimEvent event : sim.getLog().getAll()){
         if(event.getManager().equals("Process") && event.getEntityId().equals(pid)
               && event.getNewState().equals(state) && event.getMessage().contains(message)) return true;
      }
      return false;
   }

   private static boolean rejected(Properties settings){
      try { ScenarioFile.restore(settings); }
      catch(Exception error){ return true; }
      return false;
   }

   private static void checkEditedInputs(ArrayList<TestResult> rows, Properties inputs, Path saved) throws Exception {
      String previous = Files.readString(saved);
      for(String name : new String[]{"Device","Network","Parallel"}){
         SimulationController changed = ScenarioFile.restore(inputs);
         engine.BaseManager manager = (engine.BaseManager)changed.getManager(name);
         String replacement = manager.getInputSource();
         String extension = ".json";
         if(name.equals("Device")) replacement = replacement.replace("disk0","disk2");
         if(name.equals("Network")) replacement = replacement.replace("\"D\"","\"Z\"");
         if(name.equals("Parallel")){ replacement = replacement.replace("J1","Other"); extension = ".csv"; }
         check(rows,name+" replacement fixture accepted",true,manager.loadScenarioInput(replacement,extension));
         ProcessManager cpu = (ProcessManager)changed.getManager("Process");
         check(rows,"Run checks stale "+name+" payload",true,cpu.integrationProblem().contains(name.toLowerCase()));
         boolean blocked = false;
         try { ScenarioFile.save(saved,changed); } catch(java.io.IOException error){ blocked = true; }
         check(rows,"Save rejects stale "+name+" references",true,blocked);
         check(rows,"Failed "+name+" save retains working file",true,previous.equals(Files.readString(saved)));
      }

      SimulationController live = ScenarioFile.restore(inputs);
      Path device = Files.createTempFile("group6-builder-", ".json");
      Path requests = null;
      try {
         requests = Files.createTempFile("group6-builder-", ".txt");
         engine.BaseManager target = (engine.BaseManager)live.getManager("Device");
         String deviceText = target.getInputSource();
         check(rows,"Builder saves validated device JSON",true,
               dashboard.ScenarioBuilderPanel.applyAndSaveInput(target,deviceText,device,false));
         check(rows,"Builder rejects malformed replacement JSON",false,
               dashboard.ScenarioBuilderPanel.applyAndSaveInput(target,"{",device,false));
         check(rows,"Rejected JSON preserves prior saved input",true,deviceText.equals(Files.readString(device)));
         ProcessManager cpu = (ProcessManager)live.getManager("Process");
         String requestText = cpu.requestText();
         check(rows,"Builder saves validated requests",true,
               dashboard.ScenarioBuilderPanel.applyAndSaveInput(cpu,requestText,requests,true));
         check(rows,"Builder rejects unknown request PID",false,
               dashboard.ScenarioBuilderPanel.applyAndSaveInput(cpu,"Missing 0.2 device disk0 1 5",requests,true));
         check(rows,"Rejected request retains applied and saved scripts",true,
               requestText.equals(cpu.requestText()) && requestText.equals(Files.readString(requests)));
      } finally {
         Files.deleteIfExists(device);
         if(requests != null) Files.deleteIfExists(requests);
      }
   }

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> rows = new ArrayList<TestResult>();
      Path path = null;
      try {
         SimulationController first = MilestoneDemo.scenario();
         Properties inputs = ScenarioFile.capture(first);
         path = Files.createTempFile("group6-replay-", ".scenario");
         ScenarioFile.save(path, first);
         first.runToEnd();
         SimulationController second = ScenarioFile.open(path);
         check(rows, "reopen starts at time zero", 0, second.getClock().getTime());
         check(rows, "all embedded inputs and settings round-trip", true, inputs.equals(ScenarioFile.capture(second)));
         second.runToEnd();
         check(rows, "replay reproduces ordered events", true, first.getLog().toCsv().equals(second.getLog().toCsv()));
         SimulationController portable = ScenarioFile.open(Path.of("data/final/integrated_scenario.json"));
         portable.runToEnd();
         check(rows, "JSON scenario replays every event in order", true,
            first.getLog().toCsv().equals(portable.getLog().toCsv()));
         ProcessManager process = (ProcessManager) first.getManager("Process");
         check(rows, "student completes mixed workload", "TERMINATED", process.getProcesses().get(0).getState());
         check(rows, "guest completes after denials", "TERMINATED", process.getProcesses().get(1).getState());
         check(rows, "initial CPU tie delays second process one tick", 1, process.getProcesses().get(1).getWaiting());
         check(rows, "final CPU tick after all services", 278, first.getClock().getTime());
         check(rows, "one scripted login", "1", first.getManager("Security").metrics().get("successful logins"));
         check(rows, "guest write and guest device access denied", "2", first.getManager("Security").metrics().get("denied operations"));
         check(rows, "two later packets reach C", "2", first.getManager("Network").metrics().get("delivered (packets)"));
         check(rows, "link failure drops one in-flight packet", "1", first.getManager("Network").metrics().get("dropped (packets)"));
         check(rows, "device requests from P1 and MapB complete", "2", first.getManager("Device").metrics().get("completed (count)"));
         check(rows, "all children join", "3/3", first.getManager("Parallel").metrics().get("tasks complete"));
         boolean protectedText = false;
         for(String[] row : ((managers.FileManager) first.getManager("File")).getHistoryRows())
            if(row[5].equals("cat") && row[6].equals("/docs/notes.txt") && row[8].equals("Hello")) protectedText = true;
         check(rows, "student reads original text after guest denial", true, protectedText);
         for(String kind : new String[]{"memory", "file", "device", "network", "parallel"}){
            check(rows, "P1 blocks on " + kind, true, hasTransition(first,"P1","BLOCKED",kind));
            check(rows, "P1 wakes on " + kind, true, hasTransition(first,"P1","READY",kind + " service complete"));
         }
         for(Manager manager : first.getManagers())
            check(rows, manager.getName() + " contributes to the shared log", true, first.getLog().countForManager(manager.getName()) > 0);
         check(rows, "private frame reclamation runs at exit", true,
               Integer.parseInt(first.getManager("Memory").metrics().get("frames reclaimed (count)")) >= 2);
         check(rows, "comparing FCFS reruns the same integrated inputs", true,
               process.compare("FCFS", first.getStopTime(), first.getSeed()).getController().getLog().toCsv().equals(first.getLog().toCsv()));
         String original = first.getLog().toCsv();
         Properties invalid = (Properties) inputs.clone();
         invalid.setProperty("Network.input", "{");
         check(rows, "reject malformed topology", true, rejected(invalid));
         invalid = (Properties) inputs.clone();
         invalid.setProperty("requests", "P1 0.2 parallel Missing");
         check(rows, "reject unavailable job", true, rejected(invalid));
         invalid = (Properties) inputs.clone();
         invalid.setProperty("version", "99");
         check(rows, "reject unsupported file format", true, rejected(invalid));
         invalid = (Properties) inputs.clone();
         invalid.setProperty("Device.config.unknown", "1");
         check(rows, "reject unrecognized setting", true, rejected(invalid));
         check(rows, "rejected scenarios preserve active run", true, original.equals(first.getLog().toCsv()));
         checkEditedInputs(rows,inputs,path);
      } catch(Exception exception){
         check(rows, "complete scenario and replay", "success", exception.toString());
      } finally {
         if(path != null){
            try { Files.deleteIfExists(path); }
            catch(java.io.IOException exception){ check(rows, "temporary scenario cleanup", "success", exception.toString()); }
         }
      }
      return rows;
   }
}
