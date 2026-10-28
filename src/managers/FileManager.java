/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
File Script Prototype Timing Adapter
*/
package managers;

import engine.BaseManager;
import engine.EventLog;
import engine.SimClock;
import model.FileCommand;
import model.FileNode;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Scanner;

// file manager
// milestone 1: loads + validates fs_script.txt, sets up the root "/" and path normalizing
// actually running the commands on the tree comes in milestone 3
// NOTE: everything stays in memory, this never touches real files on the computer
public class FileManager extends BaseManager {

   public static final String[] COMMANDS = {"mkdir", "ls", "mkfile", "write", "append", "cat", "rm", "rmdir"};

   // instance variables
   ArrayList<FileCommand> commands = new ArrayList<FileCommand>();
   FileNode root = new FileNode("/", true, "root", 0);

   public FileManager(EventLog log, SimClock clock){
      super("File", log, clock);
      config.put("policy", "n/a");
      config.put("opLatency", "1");
   }

   // methods
   public String[] getPolicies(){
      String[] policies = {"n/a"};
      return policies;
   }

   public ArrayList<FileCommand> getCommands(){
      return commands;
   }

   public FileNode getRoot(){
      return root;
   }

   public static boolean isCommand(String str){
      for(int i = 0; i < COMMANDS.length; i++){
         if(COMMANDS[i].equals(str))
            return true;
      }
      return false;
   }

   // write and append need text after the path, the others cant have any
   public static boolean needsText(String cmd){
      return cmd.equals("write") || cmd.equals("append");
   }

   // cleans up a path: removes extra slashes, "." and handles ".."
   // "/docs//./notes.txt" -> "/docs/notes.txt", "/docs/../a" -> "/a"
   public static String normalizePath(String path){
      String[] parts = path.split("/");
      ArrayList<String> stack = new ArrayList<String>();

      for(int i = 0; i < parts.length; i++){
         String part = parts[i];
         if(part.equals("") || part.equals("."))
            continue;
         if(part.equals("..")){
            if(stack.size() > 0)
               stack.remove(stack.size() - 1);
         } else {
            stack.add(part);
         }
      }

      if(stack.size() == 0)
         return "/";

      String result = "";
      for(int i = 0; i < stack.size(); i++)
         result += "/" + stack.get(i);
      return result;
   }

   // format: command path [text]   (text is everything after the path)
   public boolean load(String filePath){
      errors.clear();
      ArrayList<FileCommand> temp = new ArrayList<FileCommand>();
      Scanner keyboard;

      try {
         keyboard = new Scanner(new File(filePath));
      } catch (FileNotFoundException e){
         errors.add("File not found: " + filePath);
         return false;
      }

      int lineNum = 0;
      while(keyboard.hasNextLine()){
         String line = keyboard.nextLine().trim();
         lineNum++;

         if(line.equals("") || line.startsWith("#"))
            continue;

         FileCommand c = parseLine(line, lineNum);
         if(c != null)
            temp.add(c);
      }
      keyboard.close();

      if(errors.size() == 0 && temp.size() == 0)
         errors.add("Script has no commands");

      if(errors.size() > 0){
         logEvent("LOAD", "script", "load", status, status, "REJECTED", 0, errors.size() + " error(s) in " + filePath);
         return false;
      }

      commands = temp;
      loaded = true;
      loadedFile = filePath;
      status = "READY";
      logEvent("LOAD", "script", "load", "-", "LOADED", "OK", 0, commands.size() + " commands loaded from " + filePath);
      return true;
   }

   private FileCommand parseLine(String line, int lineNum){
      String cmd;
      String rest = "";

      int space = line.indexOf(' ');
      if(space == -1){
         cmd = line;
      } else {
         cmd = line.substring(0, space);
         rest = line.substring(space + 1).trim();
      }

      if(!isCommand(cmd)){
         errors.add("Line " + lineNum + ": unknown command \"" + cmd + "\"");
         return null;
      }

      if(rest.equals("")){
         errors.add("Line " + lineNum + ": " + cmd + " needs a path");
         return null;
      }

      String path;
      String text = "";
      space = rest.indexOf(' ');
      if(space == -1){
         path = rest;
      } else {
         path = rest.substring(0, space);
         text = rest.substring(space + 1);
      }

      if(!path.startsWith("/")){
         errors.add("Line " + lineNum + ": path must start with / (got \"" + path + "\")");
         return null;
      }
      if(needsText(cmd) && text.equals("")){
         errors.add("Line " + lineNum + ": " + cmd + " needs text after the path");
         return null;
      }
      if(!needsText(cmd) && !text.equals("")){
         errors.add("Line " + lineNum + ": " + cmd + " doesnt take any text after the path");
         return null;
      }

      return new FileCommand(lineNum, cmd, normalizePath(path), text);
   }

   public void reset(){
      super.reset();
      root = new FileNode("/", true, "root", 0);
   }

   // milestone 1: one command per tick, just logged as queued
   public void step(int time){
      // the M1 observation stays one per millisecond; the shared clock uses 0.1 ms ticks
      if(time < 0 || time % 10 != 0)
         return;
      int index = time / 10;
      if(index < commands.size()){
         FileCommand c = commands.get(index);
         logEventAt(time, "COMMAND", c.getPath(), c.getCommand(), "-", "QUEUED", "PENDING", 0,
            c.toString() + " (runs in milestone 3)");
      }
   }

   public HashMap<String, String> metrics(){
      HashMap<String, String> m = super.metrics();
      int writes = 0;
      for(int i = 0; i < commands.size(); i++){
         if(needsText(commands.get(i).getCommand()))
            writes++;
      }
      m.put("commands (count)", "" + commands.size());
      m.put("write/append commands (count)", "" + writes);
      m.put("storage used (bytes)", "" + root.getSize());
      return m;
   }

   public String[] getTableHeaders(){
      String[] headers = {"Line", "Command", "Path", "Text"};
      return headers;
   }

   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < commands.size(); i++){
         FileCommand c = commands.get(i);
         String[] row = {"" + c.getLineNumber(), c.getCommand(), c.getPath(), c.getText()};
         rows.add(row);
      }
      return rows;
   }
}
