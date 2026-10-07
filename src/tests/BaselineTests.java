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

// checks the code against the hand worked files in expected_results/
// only the parts that exist in milestone 1 are checked (FCFS + page numbers + command count)
// the SJF/SRTF/RR/priority rows and FIFO/LRU columns get checked once those are built
public class BaselineTests {

   static final String G = "Baseline";

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> r = new ArrayList<TestResult>();

      // FCFS rows in process_baseline_expected.csv vs the FCFS preview
      ProcessManager pm = new ProcessManager(new EventLog(), new SimClock());
      pm.load("data/baseline/processes_baseline.csv");
      pm.fcfsPreview();
      ArrayList<String[]> actual = pm.getResultRows();
      ArrayList<String[]> expected = readCsv("expected_results/process_baseline_expected.csv");

      int row = 0;
      for(int i = 0; i < expected.size(); i++){
         String[] e = expected.get(i);
         if(!e[0].equals("FCFS"))
            continue;
         String[] a = actual.get(row);
         // e = algorithm,pid,start,completion,turnaround,waiting,response
         // a = pid,arrival,burst,start,completion,turnaround,waiting,response
         String exp = e[1] + " " + e[2] + " " + e[3] + " " + e[4] + " " + e[5] + " " + e[6];
         String act = a[0] + " " + a[3] + " " + a[4] + " " + a[5] + " " + a[6] + " " + a[7];
         r.add(new TestResult(G, "FCFS " + e[1] + " (pid start completion TAT WT RT)", exp, act));
         row++;
      }
      r.add(new TestResult(G, "FCFS average waiting", "8.75", String.format("%.2f", pm.average("waiting"))));
      r.add(new TestResult(G, "FCFS average turnaround", "15.25", String.format("%.2f", pm.average("turnaround"))));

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
         Scanner in = new Scanner(new File(path));
         if(in.hasNextLine())
            in.nextLine();
         while(in.hasNextLine()){
            String line = in.nextLine().trim();
            if(!line.equals(""))
               rows.add(line.split(","));
         }
         in.close();
      } catch (FileNotFoundException e){
         System.out.println("Missing expected results file: " + path);
      }
      return rows;
   }

   // lines that start with a number then " | " are commands
   static int countExpectedCommands(){
      int count = 0;
      try {
         Scanner in = new Scanner(new File("expected_results/file_baseline_expected.txt"));
         while(in.hasNextLine()){
            String line = in.nextLine().trim();
            if(line.matches("^[0-9]+\\s+\\|.*"))
               count++;
         }
         in.close();
      } catch (FileNotFoundException e){
         System.out.println("Missing expected results file");
      }
      return count;
   }
}
