package engine;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Locale;

// one shared log that every manager writes to
public class EventLog {

   // instance variables
   ArrayList<SimEvent> events = new ArrayList<SimEvent>();
   int nextSequence = 1;

   // methods
   public void add(SimEvent event){
      event.setSequence(nextSequence);
      nextSequence++;
      events.add(event);
   }

   public ArrayList<SimEvent> getAll(){
      return events;
   }

   public int size(){
      return events.size();
   }

   public void clear(){
      events.clear();
      nextSequence = 1;
   }

   // Search the displayed cells, including times, outcomes and security severity.
   public ArrayList<SimEvent> filter(String manager, String searchText){
      ArrayList<SimEvent> result = new ArrayList<SimEvent>();
      String search = searchText.toLowerCase(Locale.ROOT).trim();

      for(int i = 0; i < events.size(); i++){
         SimEvent e = events.get(i);
         boolean managerMatch = manager.equals("All") || e.getManager().equals(manager);
         if(!managerMatch) continue;
         if(search.isEmpty()){
            result.add(e);
         } else {
            for(String cell : e.toRow()){
               if(cell != null && cell.toLowerCase(Locale.ROOT).contains(search)){
                  result.add(e);
                  break;
               }
            }
         }
      }
      return result;
   }

   public int countForManager(String manager){
      int count = 0;
      for(int i = 0; i < events.size(); i++){
         if(events.get(i).getManager().equals(manager))
            count++;
      }
      return count;
   }

   public String toCsv(){
      StringBuilder csv = new StringBuilder(SimEvent.csvHeader()).append('\n');
      for(int i = 0; i < events.size(); i++){
         csv.append(events.get(i).toCsvRow()).append('\n');
      }
      return csv.toString();
   }

   public boolean exportCsv(String filePath){
      try(BufferedWriter out = Files.newBufferedWriter(Path.of(filePath))){
         out.write(SimEvent.csvHeader());
         out.write('\n');
         for(SimEvent event : events){
            out.write(event.toCsvRow());
            out.write('\n');
         }
         return true;
      } catch(IOException e){
         System.out.println("Could not write " + filePath);
         return false;
      }
   }
}
