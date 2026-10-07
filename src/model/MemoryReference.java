package model;

// one line from trace.txt
public class MemoryReference {

   // instance variables
   int index;
   String rawAddress;
   int address;
   int pageNumber;
   String pid;

   public MemoryReference(int index, String rawAddress, int address, int pageNumber, String pid){
      this.index = index;
      this.rawAddress = rawAddress;
      this.address = address;
      this.pageNumber = pageNumber;
      this.pid = pid;
   }

   // methods
   public int getIndex(){
      return index;
   }

   public String getRawAddress(){
      return rawAddress;
   }

   public int getAddress(){
      return address;
   }

   public int getPageNumber(){
      return pageNumber;
   }

   public String getPid(){
      return pid;
   }

   public String toString(){
      return rawAddress + " -> page " + pageNumber;
   }
}
