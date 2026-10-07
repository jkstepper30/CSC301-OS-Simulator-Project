package model;

// one block on a gantt chart, label can be a pid, IDLE or CS (context switch)
public class GanttSlice {

   // instance variables
   String label;
   int start;
   int end;

   public GanttSlice(String label, int start, int end){
      this.label = label;
      this.start = start;
      this.end = end;
   }

   // methods
   public String getLabel(){
      return label;
   }

   public int getStart(){
      return start;
   }

   public int getEnd(){
      return end;
   }

   public void setEnd(int end){
      this.end = end;
   }

   public int getLength(){
      return end - start;
   }

   public String toString(){
      return label + " " + start + "-" + end;
   }
}
