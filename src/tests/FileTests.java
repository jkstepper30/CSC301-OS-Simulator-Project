/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 3 File Service Tests
*/
package tests;

import tests.TestRunner.TestResult;
import engine.EventLog;
import engine.SimClock;
import engine.SimTime;
import managers.FileManager;
import model.FileNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

// expectations are worked out separately from the command implementation
public class FileTests {
   static final String G = "File";

   static FileManager fresh(){ return new FileManager(new EventLog(), new SimClock()); }

   private static void check(ArrayList<TestResult> results, String name, String expected, Object actual){
      results.add(new TestResult(G, name, expected, "" + actual));
   }

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> results = new ArrayList<TestResult>();
      parsing(results);
      baseline(results);
      timingAndReset(results);
      atomicErrors(results);
      permissions(results);
      permissionFixture(results);
      traversalExport(results);
      return results;
   }

   private static void parsing(ArrayList<TestResult> results){
      check(results, "normalize repeated slash and dot", "/docs/notes.txt", FileManager.normalizePath("/docs//./notes.txt"));
      check(results, "normalize parent segment", "/a", FileManager.normalizePath("/docs/../a"));
      check(results, "normalizer clamps at root", "/", FileManager.normalizePath("/../.."));
      check(results, "normalizer removes trailing slash", "/docs", FileManager.normalizePath("/docs/"));
      FileManager manager = fresh();
      check(results, "baseline script loads", "true", manager.load("data/baseline/fs_script_baseline.txt"));
      check(results, "baseline has 16 commands", "16", manager.getCommands().size());
      check(results, "write preserves text with spaces", "Hello OS", manager.getCommands().get(2).getText());
      boolean allUsed = true;
      for(int i = 0; i < FileManager.COMMANDS.length; i++){
         boolean found = false;
         for(int j = 0; j < manager.getCommands().size(); j++){
            if(manager.getCommands().get(j).getCommand().equals(FileManager.COMMANDS[i])) found = true;
         }
         if(!found) allUsed = false;
      }
      check(results, "baseline covers eight required commands", "true", allUsed);
      check(results, "root starts empty and owned by student", "student rwxr-xr-x 0", manager.getRoot().getOwner() + " " + manager.getRoot().getPermissions() + " " + manager.getRoot().getChildren().size());
      check(results, "invalid script rejected", "false", manager.load("data/invalid/fs_bad_command.txt"));
      int errors = 0;
      ArrayList<String> diagnostics = manager.validate();
      for(int i = 0; i < diagnostics.size(); i++){
         if(diagnostics.get(i).startsWith("ERROR")) errors++;
      }
      check(results, "invalid script reports three errors", "3", errors);
      check(results, "rejected load preserves commands", "16", manager.getCommands().size());
   }

   private static void baseline(ArrayList<TestResult> results){
      FileManager manager = fresh();
      manager.load("data/baseline/fs_script_baseline.txt");
      manager.run(SimTime.parseMillis("100"));
      String[] outputs = {"created", "created", "wrote 8 bytes", "wrote 2 bytes", "Hello OS!!", "notes.txt", "already exists",
         "directory not empty", "path not found", "created", "archive/ notes.txt", "removed", "removed", "(empty)", "created", "docs/"};
      ArrayList<String[]> rows = manager.getHistoryRows();
      check(results, "all baseline operations complete", "16", rows.size());
      for(int i = 0; i < outputs.length; i++){
         String outcome = "OK";
         if(i >= 6 && i <= 8) outcome = "ERROR";
         String actual = i < rows.size() ? rows.get(i)[7] + " " + rows.get(i)[8] + " @" + rows.get(i)[2] : "missing";
         check(results, "baseline command " + (i + 1), outcome + " " + outputs[i] + " @" + (i + 1), actual);
      }
      HashMap<String, String> metrics = manager.metrics();
      check(results, "baseline successes and errors", "13 3", metrics.get("successful operations (count)") + " " + metrics.get("failed operations (count)"));
      check(results, "baseline byte totals", "10 10", metrics.get("bytes read") + " " + metrics.get("bytes written"));
      check(results, "baseline create/delete totals", "2 2 1 1", metrics.get("files created (count)") + " " + metrics.get("directories created (count)") + " " + metrics.get("files deleted (count)") + " " + metrics.get("directories deleted (count)"));
      check(results, "baseline storage and current node counts", "0 1 2", metrics.get("storage used (bytes)") + " " + metrics.get("files (count)") + " " + metrics.get("directories including root (count)"));
      check(results, "baseline serial service and response latency", "16 8.5000", metrics.get("total service time (ms)") + " " + metrics.get("average request latency (ms)"));
      FileNode docs = manager.getRoot().getChildren().get("docs");
      FileNode todo = docs.getChildren().get("todo.txt");
      check(results, "baseline final empty file", "true", !todo.isDir() && todo.getContent().isEmpty() && docs.getChildren().size() == 1);
      check(results, "created and modified metadata use completion times", "150 150 student rw-r--r--", todo.getCreatedTime() + " " + todo.getModifiedTime() + " " + todo.getOwner() + " " + todo.getPermissions());
      check(results, "directory modification records last child change", "150", docs.getModifiedTime());
      check(results, "history CSV includes outcomes and text", "true", manager.export("csv").contains("Hello OS!!") && manager.export("csv").contains("ERROR,directory not empty"));
   }

   private static void timingAndReset(ArrayList<TestResult> results){
      FileManager manager = fresh();
      HashMap<String, String> config = new HashMap<String, String>();
      config.put("opLatency", "0.5");
      manager.configure(config);
      manager.load("data/baseline/fs_script_baseline.txt");
      manager.run(4);
      check(results, "no mutation before fractional completion", "0 0", manager.getHistoryRows().size() + " " + manager.getRoot().getChildren().size());
      manager.run(5);
      check(results, "completion at exact inclusive horizon", "1 5", manager.getHistoryRows().size() + " " + manager.getRoot().getChildren().get("docs").getCreatedTime());
      manager.run(10);
      check(results, "second operation starts after first completion", "2 1", manager.getHistoryRows().size() + " " + manager.getHistoryRows().get(1)[2]);
      manager.reset();
      check(results, "reset clears tree, history and pending results", "0 0 16", manager.getHistoryRows().size() + " " + manager.getRoot().getChildren().size() + " " + manager.getCommands().size());
      manager.run(1000);
      String first = manager.export("csv");
      check(results, "reset invalidates old queued completions", "16 8", manager.getHistoryRows().size() + " " + manager.getHistoryRows().get(15)[2]);
      manager.reset();
      manager.run(1000);
      check(results, "same reset replay gives identical file history", "true", first.equals(manager.export("csv")));
      config.put("mode", "process");
      manager.configure(config);
      manager.run(1000);
      check(results, "process mode retains script without autoplay", "16 0 0", manager.getCommands().size() + " " + manager.getHistoryRows().size() + " " + manager.getRoot().getChildren().size());
      check(results, "interactive request can start after an idle controller finished", "true", manager.queueCommand("mkdir /interactive"));
      manager.run(1000);
      check(results, "interactive command completes through same queue", "1", manager.getHistoryRows().size());
      FileManager empty = interactive();
      empty.queueCommand("mkdir /new");
      check(results, "unloaded interactive input advertises pending work", "false true", empty.isLoaded() + " " + empty.hasPendingRequests());
      empty.run(1000);
      check(results, "unloaded interactive command executes", "1 false", empty.getHistoryRows().size() + " " + empty.hasPendingRequests());
      FileManager script = fresh();
      script.load("data/baseline/fs_script_baseline.txt");
      check(results, "script mode rejects process requests", "false", script.requestCommand("P1", "student", "cat /docs/todo.txt"));
      script.queueCommand("cat /docs/todo.txt");
      script.run(1000);
      check(results, "initial script runs before manual command", "17 OK ", script.getHistoryRows().size() + " " + script.getHistoryRows().get(16)[7] + " " + script.getHistoryRows().get(16)[8]);
   }

   private static FileManager interactive(){
      FileManager manager = fresh();
      HashMap<String, String> config = new HashMap<String, String>();
      config.put("mode", "process");
      manager.configure(config);
      return manager;
   }

   private static String treeContents(FileNode node){
      StringBuilder text = new StringBuilder(node.getName() + ":" + node.getOwner() + ":" + node.getPermissions() + ":" + node.getCreatedTime() + ":" + node.getModifiedTime());
      if(node.isDir()){
         for(String name : node.getChildren().keySet()) text.append('[').append(treeContents(node.getChildren().get(name))).append(']');
      } else {
         text.append(':').append(node.getContent());
      }
      return text.toString();
   }

   private static void atomicErrors(ArrayList<TestResult> results){
      FileManager manager = interactive();
      manager.queueCommand("mkdir /docs");
      manager.queueCommand("mkfile /docs/file");
      manager.queueCommand("write /docs/file safe");
      manager.run(10000);
      String[] failures = {"mkdir /docs", "cat /missing", "mkfile /docs/file/child", "write /docs text", "rm /docs", "rmdir /docs", "rmdir /docs/file", "ls /docs/file", "rm /", "rmdir /"};
      for(int i = 0; i < failures.length; i++){
         String before = treeContents(manager.getRoot());
         manager.queueCommand(failures[i]);
         manager.run(10000);
         ArrayList<String[]> rows = manager.getHistoryRows();
         check(results, "atomic error for " + failures[i], "ERROR true", rows.get(rows.size() - 1)[7] + " " + before.equals(treeContents(manager.getRoot())));
      }
      String[] invalid = {"rm /../../host", "mkdir relative", "cat /docs/file root", "chmod /docs bad", "write /docs/file", "sudo root rm /docs/file"};
      for(int i = 0; i < invalid.length; i++){
         String before = treeContents(manager.getRoot());
         int events = manager.getEvents().size();
         boolean accepted = manager.queueCommand(invalid[i]);
         check(results, "syntax rejection preserves state: " + invalid[i], "false true true", accepted + " " + before.equals(treeContents(manager.getRoot())) + " " + (events == manager.getEvents().size()));
      }
      String before = treeContents(manager.getRoot());
      String history = manager.export("csv");
      int count = manager.getEvents().size();
      check(results, "host input outside data is rejected", "false", manager.load("README.md"));
      check(results, "invalid script is rejected atomically", "false", manager.load("data/invalid/fs_bad_command.txt"));
      HashMap<String, String> config = new HashMap<String, String>();
      config.put("opLatency", "0.01");
      config.put("user", "guest");
      check(results, "invalid fractional setting rejected", "false", manager.configure(config));
      check(results, "failed load/config preserves tree, history and log", "true true true student", before.equals(treeContents(manager.getRoot())) + " " + history.equals(manager.export("csv")) + " " + (count == manager.getEvents().size()) + " " + manager.getConfigValue("user"));
      check(results, "unknown mapped user rejected", "false", manager.requestCommand("P1", "attacker", "cat /docs/file"));
      check(results, "missing process identity rejected", "false", manager.requestCommand("", "root", "cat /docs/file"));
   }

   private static void permissions(ArrayList<TestResult> results){
      FileManager manager = interactive();
      String[][] requests = {
         {"student", "mkdir /secure", "OK"},
         {"student", "mkfile /secure/note", "OK"},
         {"student", "write /secure/note caf\u00e9", "OK"},
         {"guest", "cat /secure/note", "OK"},
         {"guest", "append /secure/note !", "ERROR"},
         {"guest", "mkfile /intruder", "ERROR"},
         {"student", "chmod /secure/note rw-------", "OK"},
         {"guest", "cat /secure/note", "ERROR"},
         {"guest", "chmod /secure/note rwxrwxrwx", "ERROR"},
         {"root", "append /secure/note !", "OK"},
         {"student", "chmod /secure rw-------", "OK"},
         {"student", "cat /secure/note", "ERROR"},
         {"guest", "cat /secure/../secure/note", "ERROR"},
         {"root", "cat /secure/note", "OK"},
         {"root", "rm /secure/note", "OK"},
         {"root", "rmdir /secure", "OK"},
         {"root", "mkdir /open", "OK"},
         {"root", "chmod /open rwxrwxrwx", "OK"},
         {"guest", "mkfile /open/guest.txt", "OK"},
         {"student", "write /open/guest.txt denied", "ERROR"},
         {"guest", "write /open/guest.txt h\u00e9", "OK"},
         {"guest", "chmod /open/guest.txt rw-rw----", "OK"},
         {"student", "cat /open/guest.txt", "ERROR"}
      };
      for(int i = 0; i < requests.length; i++) manager.requestCommand("P" + i, requests[i][0], requests[i][1]);
      manager.run(10000);
      ArrayList<String[]> rows = manager.getHistoryRows();
      for(int i = 0; i < requests.length; i++){
         String actual = i < rows.size() ? rows.get(i)[7] : "missing";
         check(results, "permissions " + requests[i][0] + " " + requests[i][1], requests[i][2], actual);
      }
      check(results, "guest read returns UTF-8 text", "caf\u00e9 5", rows.get(3)[8] + " " + rows.get(3)[10]);
      check(results, "root bypass reads restricted directory and file", "caf\u00e9! 6", rows.get(13)[8] + " " + rows.get(13)[10]);
      FileNode file = manager.getRoot().getChildren().get("open").getChildren().get("guest.txt");
      check(results, "new file owner is trusted requester", "guest", file.getOwner());
      check(results, "UTF-8 size and remaining storage", "3 3", file.getSize() + " " + manager.metrics().get("storage used (bytes)"));
      check(results, "write counter excludes denied writes", "9", manager.metrics().get("bytes written"));
   }

   private static void permissionFixture(ArrayList<TestResult> results){
      FileManager manager = fresh();
      check(results, "M3 permission script loads", "true", manager.load("data/m3/fs_script.txt"));
      try {
         List<String> lines = Files.readAllLines(Path.of("expected_results/m3_file_expected.csv"));
         for(int i = 1; i < lines.size(); i++){
            String[] expected = lines.get(i).split(",", -1);
            manager.run(i * 10);
            ArrayList<String[]> history = manager.getHistoryRows();
            String actual = "missing";
            if(history.size() >= i){
               String[] row = history.get(i - 1);
               actual = row[5] + "|" + row[6] + "|" + row[7] + "|" + row[8] + "|" + manager.metrics().get("storage used (bytes)");
            }
            check(results, "M3 expected row " + i, expected[1] + "|" + expected[2] + "|" + expected[3] + "|" + expected[4] + "|" + expected[5], actual);
         }
         check(results, "M3 expected totals", "15 2 16 8", manager.metrics().get("successful operations (count)") + " " + manager.metrics().get("failed operations (count)") + " " + manager.metrics().get("bytes read") + " " + manager.metrics().get("bytes written"));
         check(results, "M3 per-command append totals and latency", "2 1 1 5.5000", manager.metrics().get("append operations (count)") + " " + manager.metrics().get("append successful (count)") + " " + manager.metrics().get("append failed (count)") + " " + manager.metrics().get("append average latency (ms)"));
      } catch(Exception exception){
         check(results, "M3 expected file available", "no exception", exception.toString());
      }
   }
   private static void traversalExport(ArrayList<TestResult> results){
      Path source = null;
      Path exported = null;
      try {
         Files.createDirectories(Path.of("data/scenarios"));
         source = Files.createTempFile(Path.of("data/scenarios"), "file-traversal-", ".txt");
         exported = Files.createTempFile(Path.of("data/scenarios"), "file-export-", ".txt");
         Files.writeString(source, "mkdir /blocked\nchmod /blocked rw-------\nmkfile /public\ncat /blocked/../public\n");
         FileManager manager = fresh();
         manager.load(source.toString());
         manager.run(1000);
         StringBuilder script = new StringBuilder();
         for(int i = 0; i < manager.getCommands().size(); i++) script.append(manager.getCommands().get(i).toString()).append('\n');
         check(results, "script export retains original traversal", "true", script.toString().contains("cat /blocked/../public"));
         Files.writeString(exported, script.toString());
         FileManager replay = fresh();
         replay.load(exported.toString());
         replay.run(1000);
         String[] original = manager.getHistoryRows().get(3);
         String[] repeated = replay.getHistoryRows().get(3);
         check(results, "exported denied traversal remains denied on replay", "ERROR permission denied: directory traversal|ERROR permission denied: directory traversal", original[7] + " " + original[8] + "|" + repeated[7] + " " + repeated[8]);
      } catch(Exception exception){
         check(results, "traversal export round trip", "no exception", exception.toString());
      } finally {
         try {
            if(source != null) Files.deleteIfExists(source);
            if(exported != null) Files.deleteIfExists(exported);
         } catch(Exception exception){
            check(results, "temporary traversal inputs removed", "no exception", exception.toString());
         }
      }
   }

   public static void main(String[] args){
      ArrayList<TestResult> results = runAll();
      int passed = TestRunner.countPassed(results);
      for(int i = 0; i < results.size(); i++){
         if(!results.get(i).passed()) System.out.println(results.get(i));
      }
      System.out.println(passed + " / " + results.size() + " file tests passed");
      if(passed != results.size()) System.exit(1);
   }

}
