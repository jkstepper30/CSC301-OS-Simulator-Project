/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 3 Memory Verification
*/
package tests;

import tests.TestRunner.TestResult;
import engine.EventLog;
import engine.SimClock;
import engine.SimulationController;
import managers.MemoryManager;
import managers.ProcessManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;

// replacement expectations are hand-worked, not produced by another scheduler
public class MemoryTests {
   static final String G = "Memory";

   static MemoryManager fresh(){
      return new MemoryManager(new EventLog(), new SimClock());
   }

   static void check(ArrayList<TestResult> results, String name, Object expected, Object actual){
      results.add(new TestResult(G, name, "" + expected, "" + actual));
   }

   static HashMap<String, String> setting(String key, String value){
      HashMap<String, String> result = new HashMap<String, String>();
      result.put(key, value);
      return result;
   }

   static MemoryManager run(String file, String policy, int frames){
      MemoryManager memory = fresh();
      HashMap<String, String> config = setting("policy", policy);
      config.put("frames", "" + frames);
      if(!memory.configure(config) || !memory.load(file))
         throw new IllegalStateException(memory.validate().toString());
      memory.run(100000);
      return memory;
   }

   static String column(MemoryManager memory, int index, String separator){
      ArrayList<String[]> rows = memory.getHistoryRows();
      StringBuilder result = new StringBuilder();
      for(int i = 0; i < rows.size(); i++){
         if(i > 0)
            result.append(separator);
         result.append(rows.get(i)[index]);
      }
      return result.toString();
   }

   static String outcomes(MemoryManager memory){
      ArrayList<String[]> rows = memory.getHistoryRows();
      StringBuilder result = new StringBuilder();
      for(int i = 0; i < rows.size(); i++)
         result.append(rows.get(i)[7].charAt(0));
      return result.toString();
   }

   static String counts(MemoryManager memory){
      HashMap<String, String> metrics = memory.metrics();
      return metrics.get("hits (count)") + "/" + metrics.get("faults (count)") + "/"
         + metrics.get("evictions (count)") + "/" + metrics.get("completed service cost (ms)");
   }

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> results = new ArrayList<TestResult>();
      checkImports(results);
      checkBaseline(results);
      checkBelady(results);
      checkLifecycle(results);
      checkProcessQueue(results);
      checkBoundaries(results);
      return results;
   }

   static void checkImports(ArrayList<TestResult> results){
      check(results, "hex 0x10A0 = 4256", 4256, MemoryManager.parseAddress("0x10A0"));
      check(results, "decimal 4096", 4096, MemoryManager.parseAddress("4096"));
      check(results, "bad hex gives -1", -1, MemoryManager.parseAddress("0xZZ"));
      check(results, "negative gives -1", -1, MemoryManager.parseAddress("-12"));
      check(results, "null address rejected", -1, MemoryManager.parseAddress(null));
      check(results, "largest supported address", Integer.MAX_VALUE, MemoryManager.parseAddress("0x7fffffff"));
      check(results, "overflowing address rejected", -1, MemoryManager.parseAddress("0x80000000"));
      MemoryManager memory = fresh();
      check(results, "0x10A0 is page 16", 16, memory.pageNumber(0x10A0));
      check(results, "last byte of first page", 0, memory.pageNumber(0x00FF));
      check(results, "first byte of second page", 1, memory.pageNumber(0x0100));
      check(results, "baseline trace loads", true, memory.load("data/baseline/trace_baseline.txt"));
      check(results, "baseline has ten references", 10, memory.getReferences().size());
      check(results, "bad trace rejected", false, memory.load("data/invalid/trace_bad_address.txt"));
      check(results, "bad load preserves prior trace", 10, memory.getReferences().size());
      check(results, "host file outside data rejected", false, memory.load("README.md"));
      memory.configure(setting("pageSize", "4096"));
      check(results, "configuration recalculates page numbers", 1, memory.getReferences().get(1).getPageNumber());
      check(results, "zero frames rejected", false, memory.configure(setting("frames", "0")));
      MemoryManager mixed = fresh();
      mixed.load("data/samples/trace_decimal_mixed.txt");
      check(results, "PID metadata retained", "P2", mixed.getReferences().get(2).getPid());
   }

   static void checkBaseline(ArrayList<TestResult> results){
      String[] policies = {"FIFO", "LRU", "Optimal"};
      String[] expectedCounts = {"5/5/2/26", "3/7/4/36", "5/5/2/26"};
      String[] expectedOutcomes = {"FFHFHFHFHH", "FFHFHFFHFF", "FFHFHFHHFH"};
      String[] expectedFrames = {
         "0|-|-;0|16|-;0|16|-;0|16|32;0|16|32;48|16|32;48|16|32;48|0|32;48|0|32;48|0|32",
         "0|-|-;0|16|-;0|16|-;0|16|32;0|16|32;0|48|32;0|48|16;0|48|16;0|32|16;0|32|48",
         "0|-|-;0|16|-;0|16|-;0|16|32;0|16|32;0|16|48;0|16|48;0|16|48;32|16|48;32|16|48"
      };
      String[] expectedVictims = {
         "-,-,-,-,-,0,-,16,-,-", "-,-,-,-,-,16,32,-,48,16", "-,-,-,-,-,32,-,-,0,-"
      };
      String[] expectedTimes = {
         "5.1,10.2,10.3,15.4,15.5,20.6,20.7,25.8,25.9,26",
         "5.1,10.2,10.3,15.4,15.5,20.6,25.7,25.8,30.9,36",
         "5.1,10.2,10.3,15.4,15.5,20.6,20.7,20.8,25.9,26"
      };
      for(int i = 0; i < policies.length; i++){
         MemoryManager memory = run("data/baseline/trace_baseline.txt", policies[i], 3);
         check(results, policies[i] + " baseline hits/faults/evictions/cost", expectedCounts[i], counts(memory));
         check(results, policies[i] + " baseline hit/fault sequence", expectedOutcomes[i], outcomes(memory));
         check(results, policies[i] + " every baseline frame state", expectedFrames[i], column(memory, 13, ";"));
         check(results, policies[i] + " baseline victim sequence", expectedVictims[i], column(memory, 9, ","));
         check(results, policies[i] + " exact completion times", expectedTimes[i], column(memory, 6, ","));
         check(results, policies[i] + " CSV includes all completed references", 11, memory.export("csv").split("\\R").length);
         check(results, policies[i] + " page table has three resident pages", 3, memory.getPageTableRows().size());
      }
      MemoryManager fifo = run("data/baseline/trace_baseline.txt", "FIFO", 3);
      check(results, "FIFO baseline fault rate", "50.0000", fifo.metrics().get("fault rate (%)"));
      check(results, "FIFO baseline average access time", "2.6000", fifo.metrics().get("average access time (ms)"));
   }

   static void checkBelady(ArrayList<TestResult> results){
      String[] policies = {"FIFO", "LRU", "Optimal"};
      String[] expectedCounts = {"3/9/6/46.2", "2/10/7/51.2", "5/7/4/36.2"};
      String[] fourCounts = {"2/10/6/51.2", "4/8/4/41.2", "6/6/2/31.2"};
      String[] expectedOutcomes = {"FFFFFFFHHFFH", "FFFFFFFHHFFF", "FFFFHHFHHFFH"};
      String[] expectedFrames = {
         "1|-|-;1|2|-;1|2|3;4|2|3;4|1|3;4|1|2;5|1|2;5|1|2;5|1|2;5|3|2;5|3|4;5|3|4",
         "1|-|-;1|2|-;1|2|3;4|2|3;4|1|3;4|1|2;5|1|2;5|1|2;5|1|2;3|1|2;3|4|2;3|4|5",
         "1|-|-;1|2|-;1|2|3;1|2|4;1|2|4;1|2|4;1|2|5;1|2|5;1|2|5;3|2|5;4|2|5;4|2|5"
      };
      for(int i = 0; i < policies.length; i++){
         MemoryManager memory = run("data/m3/trace.txt", policies[i], 3);
         check(results, policies[i] + " Belady three-frame counts", expectedCounts[i], counts(memory));
         check(results, policies[i] + " Belady hit/fault sequence", expectedOutcomes[i], outcomes(memory));
         check(results, policies[i] + " Belady frame sequence", expectedFrames[i], column(memory, 13, ";"));
         MemoryManager four = run("data/m3/trace.txt", policies[i], 4);
         check(results, policies[i] + " Belady four-frame counts", fourCounts[i], counts(four));
      }
   }

   static void checkLifecycle(ArrayList<TestResult> results){
      MemoryManager memory = fresh();
      memory.load("data/baseline/trace_baseline.txt");
      memory.run(1);
      check(results, "fault does not install page before completion", "-", memory.getFrameRows().get(0)[1]);
      check(results, "in-flight fault identifies pending page", "0", memory.getFrameRows().get(0)[4]);
      check(results, "incomplete reference is not counted", "0", memory.metrics().get("references (count)"));
      check(results, "page table excludes pending installation", 0, memory.getPageTableRows().size());
      memory.run(51);
      check(results, "completion at inclusive 5.1 ms installs page", "0", memory.getFrameRows().get(0)[1]);
      check(results, "exact-boundary reference completes", 1, memory.getHistoryRows().size());
      String before = memory.export("csv") + memory.metrics().toString() + memory.getEvents().size();
      MemoryManager comparison = memory.compare("LRU", 100000, 42);
      check(results, "comparison computes the same input independently", "3/7/4/36", counts(comparison));
      check(results, "comparison leaves live results untouched", before,
         memory.export("csv") + memory.metrics().toString() + memory.getEvents().size());
      HashMap<String, String> invalid = setting("policy", "LRU");
      invalid.put("frames", "0");
      check(results, "invalid combined config rejected atomically", false, memory.configure(invalid));
      check(results, "rejected config preserves policy", "FIFO", memory.getConfigValue("policy"));
      check(results, "rejected config preserves history", 1, memory.getHistoryRows().size());
      memory.run(100000);
      String first = memory.export("csv");
      memory.reset();
      memory.run(100000);
      check(results, "reset replays identical history", first, memory.export("csv"));
      check(results, "invalid load preserves completed result", false, memory.load("data/invalid/trace_bad_address.txt"));
      check(results, "completed result survives rejected load", first, memory.export("csv"));
      invalid = setting("mode", "process");
      invalid.put("policy", "Optimal");
      check(results, "Optimal process mode is rejected", false, memory.configure(invalid));
      check(results, "invalid mode-policy pair keeps trace mode", "trace", memory.getConfigValue("mode"));
      memory.configure(setting("mode", "process"));
      memory.run(100000);
      check(results, "process mode does not execute loaded trace", 0, memory.getHistoryRows().size());
      boolean rejected = false;
      try {
         memory.compare("FIFO", 100000, 42);
      } catch (IllegalStateException e){
         rejected = true;
      }
      check(results, "comparison requires a fixed trace mode", true, rejected);
   }

   static void checkProcessQueue(ArrayList<TestResult> results){
      Path processes = null;
      Path requests = null;
      try {
         Files.createDirectories(Path.of("data/scenarios"));
         processes = Files.createTempFile(Path.of("data/scenarios"), "memory-processes-", ".csv");
         requests = Files.createTempFile(Path.of("data/scenarios"), "memory-requests-", ".txt");
         Files.writeString(processes, "pid,arrival,burst,priority\nA,0,1,0\nB,0,1,0\n");
         Files.writeString(requests, "A 0.1 memory 0x0040\nB 0.1 memory 64\n");
         SimulationController controller = new SimulationController();
         ProcessManager process = new ProcessManager(controller.getLog(), controller.getClock());
         MemoryManager memory = new MemoryManager(controller.getLog(), controller.getClock());
         controller.addManager(process);
         controller.addManager(memory);
         HashMap<String, String> config = setting("mode", "process");
         config.put("faultLatency", "1");
         if(!memory.configure(config) || !process.load(processes.toString()) || !process.loadRequests(requests.toString()))
            throw new IllegalStateException("Could not set up process-memory case");
         controller.setStopTime(1000);
         controller.reset();
         controller.runToEnd();
         check(results, "queued same-page request becomes a hit after installation", "FH", outcomes(memory));
         check(results, "process requests retain their issue times", "0.1,0.2", column(memory, 4, ","));
         check(results, "memory services serialize", "0.1,1.2", column(memory, 5, ","));
         check(results, "serialized completions include hit access cost", "1.2,1.3", column(memory, 6, ","));
         check(results, "second process pays queue wait", "0,1", column(memory, 10, ","));
         check(results, "queue wait contributes to average access time", "1.1000",
            memory.metrics().get("average access time (ms)"));
         check(results, "service average excludes queue waiting", "0.6000",
            memory.metrics().get("average service time (ms)"));
         check(results, "fault completion unblocks first process", 21, process.getProcesses().get(0).getCompletionTime());
         check(results, "hit completion unblocks second process", 30, process.getProcesses().get(1).getCompletionTime());
         check(results, "both hit and fault callers account blocked service", "11/11",
            process.getProcesses().get(0).getBlockedTime() + "/" + process.getProcesses().get(1).getBlockedTime());
         String history = memory.export("csv");
         controller.reset();
         controller.runToEnd();
         check(results, "process-driven memory queue replays after reset", history, memory.export("csv"));
         memory.configure(setting("addressSpace", "private"));
         controller.runToEnd();
         check(results, "same address in separate address spaces faults twice", "FF", outcomes(memory));
         check(results, "both exits reclaim their own resident frame", "2", memory.metrics().get("frames reclaimed (count)"));
         check(results, "private page table empty after both exits", 0, memory.getPageTableRows().size());
         check(results, "process exit reclamation is independent of eviction", "0", memory.metrics().get("evictions (count)"));
      } catch (Exception e){
         check(results, "process-memory queue verification", "no error", e.toString());
      } finally {
         try {
            if(processes != null)
               Files.deleteIfExists(processes);
            if(requests != null)
               Files.deleteIfExists(requests);
         } catch (Exception e){
            check(results, "process-memory fixture cleanup", "deleted", e.toString());
         }
      }
   }

   static void checkBoundaries(ArrayList<TestResult> results){
      String[] policies = {"FIFO", "LRU", "Optimal"};
      for(int i = 0; i < policies.length; i++){
         check(results, policies[i] + " one-frame boundary", "0/10/9/51",
            counts(run("data/baseline/trace_baseline.txt", policies[i], 1)));
         check(results, policies[i] + " enough frames avoids eviction", "6/4/0/21",
            counts(run("data/baseline/trace_baseline.txt", policies[i], 4)));
         MemoryManager stress = run("data/m3/trace_locality_stress.txt", policies[i], 3);
         check(results, policies[i] + " 200-reference locality/stress run completes", 200, stress.getHistoryRows().size());
      }
      MemoryManager memory = fresh();
      check(results, "zero access latency rejected", false, memory.configure(setting("accessLatency", "0")));
      check(results, "finer-than-tick latency rejected", false, memory.configure(setting("faultLatency", "0.01")));
      check(results, "negative latency rejected", false, memory.configure(setting("faultLatency", "-1")));
      check(results, "oversized frame count rejected", false, memory.configure(setting("frames", "257")));
      check(results, "oversized latency rejected", false, memory.configure(setting("faultLatency", "1000.1")));
      memory.configure(setting("faultLatency", "0"));
      memory.load("data/baseline/trace_baseline.txt");
      memory.run(100000);
      check(results, "zero fault latency still charges each access", "1", memory.metrics().get("completed service cost (ms)"));

      Path input = null;
      try {
         Files.createDirectories(Path.of("data/scenarios"));
         input = Files.createTempFile(Path.of("data/scenarios"), "memory-test-", ".txt");
         Files.writeString(input, "P1 0x0100 # comment\nP2 256\n");
         memory = fresh();
         check(results, "inline comments and mixed address bases load", true, memory.load(input.toString()));
         memory.run(100000);
         check(results, "global page identity is shared across PIDs", "1/1/0/5.2", counts(memory));
         Files.writeString(input, "P1 256\nP2 256\nP3 256\nP1 256\n");
         MemoryManager separate = fresh();
         HashMap<String, String> settings = setting("addressSpace", "private");
         settings.put("frames", "2");
         settings.put("policy", "Optimal");
         separate.configure(settings);
         separate.load(input.toString());
         separate.run(100000);
         check(results, "private Optimal looks ahead by owner and page", "FFFH", outcomes(separate));
         check(results, "Optimal evicts the owner without a future reference", "P2:1", separate.getHistoryRows().get(2)[9]);
         check(results, "resident frame labels distinguish same-number pages", "P1:1|P3:1", separate.getHistoryRows().get(3)[13]);
         separate.releaseProcess("P1");
         check(results, "reclamation preserves the other owner's page", "P3:1", separate.getPageTableRows().get(0)[0]);
         separate.releaseProcess("P1");
         check(results, "repeated reclamation counts each frame once", "1", separate.metrics().get("frames reclaimed (count)"));
         check(results, "unknown address-space setting rejected", false, separate.configure(setting("addressSpace", "bad")));
         Files.delete(input);
         check(results, "config uses retained input after source file removal", true,
            memory.configure(setting("pageSize", "128")));
         check(results, "retained input is retranslated", 2, memory.getReferences().get(0).getPageNumber());
      } catch (Exception e){
         check(results, "temporary memory fixture", "no error", e.toString());
      } finally {
         if(input != null){
            try {
               Files.deleteIfExists(input);
            } catch (Exception e){
               check(results, "temporary memory cleanup", "deleted", e.toString());
            }
         }
      }
   }
}
