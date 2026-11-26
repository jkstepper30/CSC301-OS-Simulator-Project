/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Shared Simulation Clock
*/
package engine;

// the controller advances this clock; one tick is 0.1 ms
public class SimClock {
   private int time = 0;

   public int getTime(){
      return time;
   }

   public void tick(){
      advance(1);
   }

   public void advance(int amount){
      if(amount < 0)
         throw new IllegalArgumentException("Cannot move time backward");
      time = Math.addExact(time, amount);
   }

   public void setTime(int newTime){
      if(newTime < time)
         throw new IllegalArgumentException("Cannot move time backward");
      time = newTime;
   }

   public void reset(){
      time = 0;
   }
}
