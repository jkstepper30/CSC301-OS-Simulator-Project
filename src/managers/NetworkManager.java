package managers;

import engine.BaseManager;
import engine.EventLog;
import engine.SimClock;
import model.Packet;

import java.util.ArrayList;

// network manager - PLACEHOLDER for milestone 1
// shows a demo 3 node topology (A, B, C)
// routing, queues, buffers, drops, link failure (network.json) come in milestone 4
public class NetworkManager extends BaseManager {

   // instance variables
   // each link is {from, to, cost, bandwidth in Mbps, status}
   String[][] links = {
      {"A", "B", "1", "10", "UP"},
      {"B", "C", "1", "10", "UP"},
      {"A", "C", "3", "5", "UP"}
   };
   ArrayList<Packet> packets = new ArrayList<Packet>();

   public NetworkManager(EventLog log, SimClock clock){
      super("Network", log, clock);
      config.put("policy", "FIFO");
      config.put("bufferSize", "4");
      loadDemo();
   }

   // methods
   public String[] getPolicies(){
      String[] policies = {"FIFO", "Priority queuing"};
      return policies;
   }

   public void loadDemo(){
      packets.clear();
      packets.add(new Packet("PK1", "A", "C", 512, 1, 0, 8));
      packets.add(new Packet("PK2", "B", "A", 256, 2, 1, 8));
      status = "DEMO DATA";
   }

   public boolean load(String filePath){
      errors.clear();
      errors.add("Loading network.json is planned for milestone 4 (showing demo topology for now)");
      return false;
   }

   public void step(int time){
      // nothing yet - packet sending comes in milestone 4
   }

   public String[][] getLinks(){
      return links;
   }

   public String[] getTableHeaders(){
      String[] headers = {"Link", "From", "To", "Cost", "Bandwidth (Mbps)", "Status"};
      return headers;
   }

   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < links.length; i++){
         String[] row = {"L" + (i + 1), links[i][0], links[i][1], links[i][2], links[i][3], links[i][4]};
         rows.add(row);
      }
      return rows;
   }
}
