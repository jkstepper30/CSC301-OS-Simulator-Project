/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Simulated Process State
*/
package model;

import engine.SimTime;

// input times and runtime counters use integer 0.1 ms ticks
public class SimProcess {
   // input fields
   private String pid;
   private int arrival;
   private int burst;
   private int priority;
   private int inputOrder;
   private int ioAfter;
   private int ioDuration;
   private String user = "student";

   // runtime state
   private int remaining;
   private String state;
   private int startTime;
   private int completionTime;
   private int waiting;
   private int readySince;
   private int blockedTime;
   private int blockedSince;
   private int dispatchCount;
   private int preemptionCount;
   private boolean ioDone;

   public SimProcess(String pid, int arrival, int burst, int priority, int inputOrder){
      this(pid, arrival, burst, priority, inputOrder, 0, 0);
   }

   public SimProcess(String pid, int arrival, int burst, int priority, int inputOrder,
                     int ioAfter, int ioDuration){
      this.pid = pid;
      this.arrival = arrival;
      this.burst = burst;
      this.priority = priority;
      this.inputOrder = inputOrder;
      this.ioAfter = ioAfter;
      this.ioDuration = ioDuration;
      reset();
   }

   // methods
   public String getPid(){ return pid; }
   public int getArrival(){ return arrival; }
   public int getBurst(){ return burst; }
   public int getPriority(){ return priority; }
   public int getInputOrder(){ return inputOrder; }
   public int getIoAfter(){ return ioAfter; }
   public int getIoDuration(){ return ioDuration; }
   public String getUser(){ return user; }
   public void setUser(String value){ user = value; }
   public int getRemaining(){ return remaining; }
   public void setRemaining(int value){ remaining = value; }
   public String getState(){ return state; }
   public void setState(String value){ state = value; }
   public int getStartTime(){ return startTime; }
   public void setStartTime(int value){ startTime = value; }
   public int getCompletionTime(){ return completionTime; }
   public void setCompletionTime(int value){ completionTime = value; }
   public int getWaiting(){ return waiting; }
   public int getReadySince(){ return readySince; }
   public void setReadySince(int value){ readySince = value; }
   public void addWaiting(int value){ waiting += value; }
   public int getBlockedTime(){ return blockedTime; }
   public int getBlockedSince(){ return blockedSince; }
   public void setBlockedSince(int value){ blockedSince = value; }
   public void addBlockedTime(int value){ blockedTime += value; }
   public int getDispatchCount(){ return dispatchCount; }
   public void addDispatch(){ dispatchCount++; }
   public int getPreemptionCount(){ return preemptionCount; }
   public void addPreemption(){ preemptionCount++; }
   public boolean isIoDone(){ return ioDone; }
   public void setIoDone(boolean value){ ioDone = value; }

   public SimProcess copyInput(){
      SimProcess copy = new SimProcess(pid, arrival, burst, priority, inputOrder, ioAfter, ioDuration);
      copy.setUser(user);
      return copy;
   }

   public void reset(){
      remaining = burst;
      state = "NEW";
      startTime = -1;
      completionTime = -1;
      waiting = 0;
      readySince = -1;
      blockedTime = 0;
      blockedSince = -1;
      dispatchCount = 0;
      preemptionCount = 0;
      ioDone = false;
   }

   public String toString(){
      return pid + "(" + SimTime.format(arrival) + "," + SimTime.format(burst) + "," + priority + ")";
   }
}
