package engine;

import java.io.PrintWriter;
import java.io.FileNotFoundException;
import java.util.ArrayList;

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

   // manager can be "All", search text is checked against the message and entity id
   public ArrayList<SimEvent> filter(String manager, String searchText){
      ArrayList<SimEvent> result = new ArrayList<SimEvent>();
      String search = searchText.toLowerCase().trim();

      for(int i = 0; i < events.size(); i++){
         SimEvent e = events.get(i);
         boolean managerMatch = manager.equals("All") || e.getManager().equals(manager);
         boolean textMatch = search.equals("")
            || e.getMessage().toLowerCase().contains(search)
            || e.getEntityId().toLowerCase().contains(search)
            || e.getEventType().toLowerCase().contains(search)
            || e.getCorrelationId().toLowerCase().contains(search);

         if(managerMatch && textMatch)
            result.add(e);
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
      String csv = SimEvent.csvHeader() + "\n";
      for(int i = 0; i < events.size(); i++){
         csv += events.get(i).toCsvRow() + "\n";
      }
      return csv;
   }

   public boolean exportCsv(String filePath){
      try {
         PrintWriter out = new PrintWriter(filePath);
         out.print(toCsv());
         out.close();
         return true;
      } catch (FileNotFoundException e){
         System.out.println("Could not write " + filePath);
         return false;
      }
   }
}
