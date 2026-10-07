package engine;

// the one shared simulation clock
// 1 tick = 1 simulated ms, it never waits on real time
public class SimClock {

   // instance variables
   int time = 0;

   // methods
   public int getTime(){
      return time;
   }

   public void tick(){
      time++;
   }

   // for jumping ahead (context switch cost, page fault delay etc. later on)
   public void advance(int amount){
      if(amount > 0)
         time += amount;
   }

   public void reset(){
      time = 0;
   }
}
