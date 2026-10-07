package model;

// one process from processes.csv
// called SimProcess so it doesnt clash with java.lang.Process
public class SimProcess {

   // instance variables (from the input file, these dont change)
   String pid;
   int arrival;
   int burst;
   int priority;
   int inputOrder;

   // these change while the simulation runs
   int remaining;
   String state = "NEW";
   int startTime = -1;
   int completionTime = -1;

   public SimProcess(String pid, int arrival, int burst, int priority, int inputOrder){
      this.pid = pid;
      this.arrival = arrival;
      this.burst = burst;
      this.priority = priority;
      this.inputOrder = inputOrder;
      this.remaining = burst;
   }

   // methods
   public String getPid(){
      return pid;
   }

   public int getArrival(){
      return arrival;
   }

   public int getBurst(){
      return burst;
   }

   public int getPriority(){
      return priority;
   }

   public int getInputOrder(){
      return inputOrder;
   }

   public int getRemaining(){
      return remaining;
   }

   public void setRemaining(int remaining){
      this.remaining = remaining;
   }

   public String getState(){
      return state;
   }

   public void setState(String state){
      this.state = state;
   }

   public int getStartTime(){
      return startTime;
   }

   public void setStartTime(int startTime){
      this.startTime = startTime;
   }

   public int getCompletionTime(){
      return completionTime;
   }

   public void setCompletionTime(int completionTime){
      this.completionTime = completionTime;
   }

   // puts the process back to how it was when it was loaded
   public void reset(){
      remaining = burst;
      state = "NEW";
      startTime = -1;
      completionTime = -1;
   }

   public String toString(){
      return pid + "(" + arrival + "," + burst + "," + priority + ")";
   }
}
