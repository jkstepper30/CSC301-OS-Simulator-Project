/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Memory Trace Prototype Timing Adapter
*/
package managers;

import engine.BaseManager;
import engine.EventLog;
import engine.SimClock;
import model.MemoryReference;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Scanner;

// memory manager
// milestone 1: loads + validates trace.txt and works out the page number for each address
// FIFO / LRU replacement, the frame table and fault latency come in milestone 3
public class MemoryManager extends BaseManager {

   // instance variables
   ArrayList<MemoryReference> references = new ArrayList<MemoryReference>();

   public MemoryManager(EventLog log, SimClock clock){
      super("Memory", log, clock);
      config.put("policy", "FIFO");
      config.put("pageSize", "256");
      config.put("frames", "3");
      config.put("faultLatency", "5");
   }

   // methods
   public String[] getPolicies(){
      String[] policies = {"FIFO", "LRU"};
      return policies;
   }

   public ArrayList<MemoryReference> getReferences(){
      return references;
   }

   // page size and frames cant be 0
   public boolean configure(HashMap<String, String> newConfig){
      if(newConfig.containsKey("pageSize") && newConfig.get("pageSize").trim().equals("0")){
         errors.clear();
         errors.add("pageSize must be more than 0");
         return false;
      }
      if(newConfig.containsKey("frames") && newConfig.get("frames").trim().equals("0")){
         errors.clear();
         errors.add("frames must be more than 0");
         return false;
      }

      boolean ok = super.configure(newConfig);

      // page size might have changed so redo the page numbers
      if(ok && loaded)
         load(loadedFile);
      return ok;
   }

   // page number = address // page size
   public int pageNumber(int address){
      return address / configInt("pageSize");
   }

   // accepts hex like 0x10A0 or plain decimal like 4256, returns -1 if its not valid
   public static int parseAddress(String str){
      str = str.trim();
      try {
         int value;
         if(str.startsWith("0x") || str.startsWith("0X"))
            value = Integer.parseInt(str.substring(2), 16);
         else
            value = Integer.parseInt(str);

         if(value < 0)
            return -1;
         return value;
      } catch (NumberFormatException e){
         return -1;
      }
   }

   // each line is either "address" or "pid address", # starts a comment
   public boolean load(String filePath){
      errors.clear();
      ArrayList<MemoryReference> temp = new ArrayList<MemoryReference>();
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

         String[] parts = line.split("\\s+");
         String pid = "-";
         String raw;

         if(parts.length == 1){
            raw = parts[0];
         } else if(parts.length == 2){
            pid = parts[0];
            raw = parts[1];
         } else {
            errors.add("Line " + lineNum + ": expected \"address\" or \"pid address\"");
            continue;
         }

         int address = parseAddress(raw);
         if(address == -1){
            errors.add("Line " + lineNum + ": \"" + raw + "\" is not a valid hex or decimal address");
            continue;
         }

         temp.add(new MemoryReference(temp.size() + 1, raw, address, pageNumber(address), pid));
      }
      keyboard.close();

      if(errors.size() == 0 && temp.size() == 0)
         errors.add("Trace has no addresses");

      if(errors.size() > 0){
         logEvent("LOAD", "trace", "load", status, status, "REJECTED", 0, errors.size() + " error(s) in " + filePath);
         return false;
      }

      references = temp;
      loaded = true;
      loadedFile = filePath;
      status = "READY";
      logEvent("LOAD", "trace", "load", "-", "LOADED", "OK", 0, references.size() + " references loaded from " + filePath);
      return true;
   }

   // milestone 1: one reference per tick, just logged (hit/fault comes in milestone 3)
   public void step(int time){
      // the M1 observation stays one per millisecond; the shared clock uses 0.1 ms ticks
      if(time < 0 || time % 10 != 0)
         return;
      int index = time / 10;
      if(index < references.size()){
         MemoryReference r = references.get(index);
         logEventAt(time, "REFERENCE", "ref" + r.getIndex(), "translate", "-", "page " + r.getPageNumber(), "PENDING", 0,
            r.getRawAddress() + " -> page " + r.getPageNumber() + " (replacement in milestone 3)");
      }
   }

   public HashMap<String, String> metrics(){
      HashMap<String, String> m = super.metrics();

      // count how many different pages show up
      ArrayList<Integer> pages = new ArrayList<Integer>();
      for(int i = 0; i < references.size(); i++){
         int page = references.get(i).getPageNumber();
         if(!pages.contains(page))
            pages.add(page);
      }
      m.put("references (count)", "" + references.size());
      m.put("distinct pages (count)", "" + pages.size());
      m.put("page size (bytes)", config.get("pageSize"));
      m.put("frames (count)", config.get("frames"));
      return m;
   }

   public String[] getTableHeaders(){
      String[] headers = {"#", "PID", "Address", "Decimal", "Page"};
      return headers;
   }

   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < references.size(); i++){
         MemoryReference r = references.get(i);
         String[] row = {"" + r.getIndex(), r.getPid(), r.getRawAddress(), "" + r.getAddress(), "" + r.getPageNumber()};
         rows.add(row);
      }
      return rows;
   }
}
