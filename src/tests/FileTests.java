package tests;

import tests.TestRunner.TestResult;
import engine.EventLog;
import engine.SimClock;
import managers.FileManager;

import java.util.ArrayList;

// tests for reading fs_script.txt and path normalizing
public class FileTests {

   static final String G = "File";

   static FileManager fresh(){
      return new FileManager(new EventLog(), new SimClock());
   }

   public static ArrayList<TestResult> runAll(){
      ArrayList<TestResult> r = new ArrayList<TestResult>();

      // path normalizing
      r.add(new TestResult(G, "normalize double slash and dot", "/docs/notes.txt", FileManager.normalizePath("/docs//./notes.txt")));
      r.add(new TestResult(G, "normalize ..", "/a", FileManager.normalizePath("/docs/../a")));
      r.add(new TestResult(G, "cant go above root", "/", FileManager.normalizePath("/../..")));
      r.add(new TestResult(G, "trailing slash removed", "/docs", FileManager.normalizePath("/docs/")));

      // loading
      FileManager fm = fresh();
      r.add(new TestResult(G, "baseline script loads", "true", "" + fm.load("data/baseline/fs_script_baseline.txt")));
      r.add(new TestResult(G, "baseline has 16 commands", "16", "" + fm.getCommands().size()));
      r.add(new TestResult(G, "write keeps the text with spaces", "Hello OS", fm.getCommands().get(2).getText()));

      // every required command is used in the baseline
      boolean allUsed = true;
      for(int i = 0; i < FileManager.COMMANDS.length; i++){
         boolean found = false;
         for(int j = 0; j < fm.getCommands().size(); j++){
            if(fm.getCommands().get(j).getCommand().equals(FileManager.COMMANDS[i]))
               found = true;
         }
         if(!found)
            allUsed = false;
      }
      r.add(new TestResult(G, "baseline covers all 8 commands", "true", "" + allUsed));

      // bad script is rejected (unknown command, missing text, relative path)
      FileManager bad = fresh();
      r.add(new TestResult(G, "bad script rejected", "false", "" + bad.load("data/invalid/fs_bad_command.txt")));
      int errorCount = 0;
      ArrayList<String> problems = bad.validate();
      for(int i = 0; i < problems.size(); i++){
         if(problems.get(i).startsWith("ERROR"))
            errorCount++;
      }
      r.add(new TestResult(G, "bad script finds 3 errors", "3", "" + errorCount));

      // root starts as an empty directory
      r.add(new TestResult(G, "root is an empty directory", "true / 0", fm.getRoot().isDir() + " / " + fm.getRoot().getChildren().size()));

      return r;
   }
}
