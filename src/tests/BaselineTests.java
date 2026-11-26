/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 2 Baseline Oracle Tests
*/
package tests;

import tests.TestRunner.TestResult;
import engine.EventLog;
import engine.SimClock;
import managers.FileManager;
import managers.MemoryManager;
import managers.ProcessManager;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.Scanner;
import java.util.HashMap;
import java.util.Locale;
import engine.SimulationController;

// checks the code against the hand worked files in expected_results/
// M2 checks all CPU variants; memory and file execution remain later milestones
public class BaselineTests {

   static final String G = "Baseline";

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> r = new ArrayList<TestResult>();

      // all six policy variants are checked against the original hand-worked CSV
      String[] names = {"FCFS", "SJF", "SRTF", "RR_q4", "PRIORITY_NP", "PRIORITY_P"};
      String[] policies = {"FCFS", "SJF", "SRTF", "RR", "Priority (aging)", "Priority (aging)"};
      ArrayList<String[]> expected = readCsv("expected_results/process_baseline_expected.csv");
      for(int policy = 0; policy < names.length; policy++){
         HashMap<String, String> config = SchedulingTests.settings(policies[policy], "4", "0");
         config.put("priorityPreemptive", "" + (policy != 4));
         SimulationController controller = SchedulingTests.controller("data/baseline/processes_baseline.csv", config, "100");
         controller.runToEnd();
         ProcessManager manager = SchedulingTests.process(controller);
         ArrayList<String[]> actual = manager.getResultRows();
         int row = 0;
         for(int i = 0; i < expected.size(); i++){
            String[] e = expected.get(i);
            if(!e[0].equals(names[policy]))
               continue;
            String[] a = actual.get(row);
            String wanted = e[1];
            String got = a[0];
            for(int column = 2; column < e.length; column++){
               wanted += " " + String.format(Locale.ROOT, "%.2f", Double.parseDouble(e[column]));
               got += " " + String.format(Locale.ROOT, "%.2f", Double.parseDouble(a[column + 1]));
            }
            r.add(new TestResult(G, names[policy] + " " + e[1] + " start completion TAT WT RT", wanted, got));
            row++;
         }
      }

      // page numbers in memory_baseline_expected.csv vs the trace
      MemoryManager mm = new MemoryManager(new EventLog(), new SimClock());
      mm.load("data/baseline/trace_baseline.txt");
      ArrayList<String[]> mem = readCsv("expected_results/memory_baseline_expected.csv");
      String expPages = "";
      String actPages = "";
      for(int i = 0; i < mem.size(); i++){
         expPages += mem.get(i)[2] + " ";
         actPages += mm.getReferences().get(i).getPageNumber() + " ";
      }
      r.add(new TestResult(G, "trace page numbers match expected", expPages.trim(), actPages.trim()));

      // command count in file_baseline_expected.txt vs the script
      FileManager fm = new FileManager(new EventLog(), new SimClock());
      fm.load("data/baseline/fs_script_baseline.txt");
      r.add(new TestResult(G, "script command count matches expected", "" + countExpectedCommands(), "" + fm.getCommands().size()));

      return r;
   }

   // reads a csv into rows, skips the header
   static ArrayList<String[]> readCsv(String path){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      try {
         Scanner keyboard = new Scanner(new File(path));
         if(keyboard.hasNextLine())
            keyboard.nextLine();
         while(keyboard.hasNextLine()){
            String line = keyboard.nextLine().trim();
            if(!line.equals(""))
               rows.add(line.split(","));
         }
         keyboard.close();
      } catch (FileNotFoundException e){
         throw new IllegalStateException("Missing expected results file: " + path, e);
      }
      if(rows.size() == 0)
         throw new IllegalStateException("Expected results file has no data rows: " + path);
      return rows;
   }

   // lines that start with a number then " | " are commands
   static int countExpectedCommands(){
      int count = 0;
      try {
         Scanner keyboard = new Scanner(new File("expected_results/file_baseline_expected.txt"));
         while(keyboard.hasNextLine()){
            String line = keyboard.nextLine().trim();
            if(line.matches("^[0-9]+\\s+\\|.*"))
               count++;
         }
         keyboard.close();
      } catch (FileNotFoundException e){
         System.out.println("Missing expected results file");
      }
      return count;
   }
}
