package model;

import java.util.ArrayList;

// one task/thread that belongs to a parallel job
public class ParallelTask {

   // instance variables
   String taskId;
   String parentJob;
   int arrival;
   int work;
   int priority;
   ArrayList<String> dependencies = new ArrayList<String>();   // task ids that have to finish first
   String state = "NEW";
   int assignedCore = -1;
   int completionTime = -1;

   public ParallelTask(String taskId, String parentJob, int arrival, int work, int priority){
      this.taskId = taskId;
      this.parentJob = parentJob;
      this.arrival = arrival;
      this.work = work;
      this.priority = priority;
   }

   // methods
   public String getTaskId(){
      return taskId;
   }

   public String getParentJob(){
      return parentJob;
   }

   public int getArrival(){
      return arrival;
   }

   public int getWork(){
      return work;
   }

   public int getPriority(){
      return priority;
   }

   public ArrayList<String> getDependencies(){
      return dependencies;
   }

   public void addDependency(String taskId){
      dependencies.add(taskId);
   }

   public String getState(){
      return state;
   }

   public void setState(String state){
      this.state = state;
   }

   public int getAssignedCore(){
      return assignedCore;
   }

   public void setAssignedCore(int assignedCore){
      this.assignedCore = assignedCore;
   }

   public int getCompletionTime(){
      return completionTime;
   }

   public void setCompletionTime(int completionTime){
      this.completionTime = completionTime;
   }

   public String toString(){
      return taskId + " (job " + parentJob + ")";
   }
}
