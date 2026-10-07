package managers;

import engine.BaseManager;
import engine.EventLog;
import engine.SimClock;
import model.DeviceRequest;

import java.util.ArrayList;

// device manager - PLACEHOLDER for milestone 1
// shows 3 demo devices and a few queued requests
// FCFS/SSTF/SCAN, failures and blocking (devices.json) come in milestone 4
public class DeviceManager extends BaseManager {

   // instance variables
   String[] deviceNames = {"disk0", "printer0", "keyboard0"};
   String[] deviceTypes = {"Disk", "Printer", "Keyboard"};
   String[] deviceStates = {"AVAILABLE", "AVAILABLE", "AVAILABLE"};
   ArrayList<DeviceRequest> requests = new ArrayList<DeviceRequest>();

   public DeviceManager(EventLog log, SimClock clock){
      super("Device", log, clock);
      config.put("policy", "FCFS");
      config.put("diskStartCylinder", "50");
      loadDemo();
   }

   // methods
   public String[] getPolicies(){
      String[] policies = {"FCFS", "SSTF", "SCAN", "C-SCAN"};
      return policies;
   }

   public void loadDemo(){
      requests.clear();
      requests.add(new DeviceRequest("R1", "P1", "disk0", 2, 3, 98));
      requests.add(new DeviceRequest("R2", "P2", "disk0", 3, 3, 37));
      requests.add(new DeviceRequest("R3", "P3", "printer0", 4, 5, -1));
      requests.add(new DeviceRequest("R4", "P1", "keyboard0", 6, 1, -1));
      status = "DEMO DATA";
   }

   public boolean load(String filePath){
      errors.clear();
      errors.add("Loading devices.json is planned for milestone 4 (showing demo devices for now)");
      return false;
   }

   public void step(int time){
      // nothing yet - device scheduling comes in milestone 4
   }

   // how many demo requests are waiting on a device
   private int queueLength(String device){
      int count = 0;
      for(int i = 0; i < requests.size(); i++){
         if(requests.get(i).getDeviceName().equals(device) && requests.get(i).getStatus().equals("QUEUED"))
            count++;
      }
      return count;
   }

   public String[] getTableHeaders(){
      String[] headers = {"Device", "Type", "State", "Queued Requests"};
      return headers;
   }

   public ArrayList<String[]> getTableRows(){
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int i = 0; i < deviceNames.length; i++){
         String[] row = {deviceNames[i], deviceTypes[i], deviceStates[i], "" + queueLength(deviceNames[i])};
         rows.add(row);
      }
      return rows;
   }
}
