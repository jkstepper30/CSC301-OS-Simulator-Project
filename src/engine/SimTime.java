/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Exact Simulation Time
*/
package engine;

import java.math.BigDecimal;

// all model times are integer ticks; one tick is exactly 0.1 ms
public class SimTime {
   public static final int TICKS_PER_MS = 10;

   public static int parseMillis(String text){
      try {
         if(text == null || !text.trim().matches("[0-9]+(?:\\.[0-9]+)?"))
            throw new IllegalArgumentException("Time must be a nonnegative decimal number");
         int ticks = new BigDecimal(text.trim()).multiply(BigDecimal.TEN).intValueExact();
         if(ticks < 0)
            throw new IllegalArgumentException("Time cannot be negative");
         return ticks;
      } catch (ArithmeticException e){
         throw new IllegalArgumentException("Time must fit integer ticks and use at most 0.1 ms precision");
      }
   }

   public static String format(int ticks){
      if(ticks % TICKS_PER_MS == 0)
         return "" + ticks / TICKS_PER_MS;
      return BigDecimal.valueOf(ticks, 1).toPlainString();
   }

   public static double millis(int ticks){
      return ticks / 10.0;
   }
}
