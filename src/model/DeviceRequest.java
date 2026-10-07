package model;

// a request sent to a simulated device (disk, printer, keyboard...)
public class DeviceRequest {

   // instance variables
   String requestId;
   String pid;
   String deviceName;
   int arrival;
   int serviceTime;
   int cylinder;          // only used by the disk, -1 for other devices
   String status = "QUEUED";

   public DeviceRequest(String requestId, String pid, String deviceName, int arrival, int serviceTime, int cylinder){
      this.requestId = requestId;
      this.pid = pid;
      this.deviceName = deviceName;
      this.arrival = arrival;
      this.serviceTime = serviceTime;
      this.cylinder = cylinder;
   }

   // methods
   public String getRequestId(){
      return requestId;
   }

   public String getPid(){
      return pid;
   }

   public String getDeviceName(){
      return deviceName;
   }

   public int getArrival(){
      return arrival;
   }

   public int getServiceTime(){
      return serviceTime;
   }

   public int getCylinder(){
      return cylinder;
   }

   public String getStatus(){
      return status;
   }

   public void setStatus(String status){
      this.status = status;
   }

   public String toString(){
      return requestId + " " + deviceName + " (" + status + ")";
   }
}
