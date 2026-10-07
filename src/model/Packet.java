package model;

// a simulated network packet
public class Packet {

   // instance variables
   String packetId;
   String source;
   String destination;
   int size;
   int priority;
   int creationTime;
   int ttl;
   String status = "CREATED";

   public Packet(String packetId, String source, String destination, int size, int priority, int creationTime, int ttl){
      this.packetId = packetId;
      this.source = source;
      this.destination = destination;
      this.size = size;
      this.priority = priority;
      this.creationTime = creationTime;
      this.ttl = ttl;
   }

   // methods
   public String getPacketId(){
      return packetId;
   }

   public String getSource(){
      return source;
   }

   public String getDestination(){
      return destination;
   }

   public int getSize(){
      return size;
   }

   public int getPriority(){
      return priority;
   }

   public int getCreationTime(){
      return creationTime;
   }

   public int getTtl(){
      return ttl;
   }

   public String getStatus(){
      return status;
   }

   public void setStatus(String status){
      this.status = status;
   }

   public String toString(){
      return packetId + " " + source + "->" + destination;
   }
}
