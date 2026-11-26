/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 3 Test Runner
*/
package tests;

import java.util.ArrayList;

// runs every test group, used by the dashboard testing center and from the command line
// command line: java -cp out tests.TestRunner   (exits with 1 if anything fails so github actions catches it)
public class TestRunner {

   public static final String[] GROUPS = {"Engine", "Queue", "Process", "Scheduling", "Dashboard", "Memory", "File", "Integration", "Baseline", "Security", "Device", "Network", "Parallel", "Scenario"};

   // group can be "All"
   public static ArrayList<TestResult> run(String group){
      ArrayList<TestResult> results = new ArrayList<TestResult>();

      if(group.equals("All") || group.equals("Engine"))
         results.addAll(EngineTests.runAll());
      if(group.equals("All") || group.equals("Queue"))
         results.addAll(QueueTests.runAll());
      if(group.equals("All") || group.equals("Process"))
         results.addAll(ProcessTests.runAll());
      if(group.equals("All") || group.equals("Scheduling"))
         results.addAll(SchedulingTests.runAll());
      if(group.equals("All") || group.equals("Dashboard"))
         results.addAll(DashboardTests.runAll());
      if(group.equals("All") || group.equals("Memory"))
         results.addAll(MemoryTests.runAll());
      if(group.equals("All") || group.equals("File"))
         results.addAll(FileTests.runAll());
      if(group.equals("All") || group.equals("Integration"))
         results.addAll(IntegrationTests.runAll());
      if(group.equals("All") || group.equals("Baseline"))
         results.addAll(BaselineTests.runAll());

      if(group.equals("All") || group.equals("Security"))
         results.addAll(SecurityTests.runAll());
      if(group.equals("All") || group.equals("Device"))
         results.addAll(DeviceTests.runAll());
      if(group.equals("All") || group.equals("Network"))
         results.addAll(NetworkTests.runAll());
      if(group.equals("All") || group.equals("Parallel"))
         results.addAll(ParallelTests.runAll());
      if(group.equals("All") || group.equals("Scenario"))
         results.addAll(ScenarioTests.runAll());

      return results;
   }

   public static int countPassed(ArrayList<TestResult> results){
      int count = 0;
      for(int i = 0; i < results.size(); i++){
         if(results.get(i).passed())
            count++;
      }
      return count;
   }

   public static void main(String[] args){
      ArrayList<TestResult> results = run("All");

      for(int i = 0; i < results.size(); i++)
         System.out.println(results.get(i));

      int passed = countPassed(results);
      System.out.println();
      System.out.println(passed + " / " + results.size() + " tests passed");

      if(passed != results.size())
         System.exit(1);
   }


   // one test result for the testing center table and the console output
   public static class TestResult {

      // instance variables
      String group;
      String name;
      String expected;
      String actual;
      boolean passed;

      public TestResult(String group, String name, String expected, String actual){
         this.group = group;
         this.name = name;
         this.expected = expected;
         this.actual = actual;
         this.passed = expected.equals(actual);
      }

      // methods
      public String getGroup(){
         return group;
      }

      public String getName(){
         return name;
      }

      public String getExpected(){
         return expected;
      }

      public String getActual(){
         return actual;
      }

      public boolean passed(){
         return passed;
      }

      public String[] toRow(){
         String result = "FAIL";
         if(passed)
            result = "PASS";
         String[] row = {group, name, expected, actual, result};
         return row;
      }

      public String toString(){
         String result = "FAIL";
         if(passed)
            result = "PASS";
         return "[" + result + "] " + group + " - " + name + " (expected: " + expected + ", actual: " + actual + ")";
      }
   }
}
