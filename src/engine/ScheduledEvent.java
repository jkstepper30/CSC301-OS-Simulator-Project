/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Pending Simulation Event
*/
package engine;

// pending work is separate from the audit log of events already observed
public class ScheduledEvent implements Comparable<ScheduledEvent> {
   public final int time;
   public final int phase;
   public final long sequence;
   public final EventParticipant target;
   public final Manager legacy;
   public final String type;
   public final int entity;
   public final long token;

   public ScheduledEvent(int time, int phase, long sequence, EventParticipant target,
                         Manager legacy, String type, int entity, long token){
      this.time = time;
      this.phase = phase;
      this.sequence = sequence;
      this.target = target;
      this.legacy = legacy;
      this.type = type;
      this.entity = entity;
      this.token = token;
   }

   public int compareTo(ScheduledEvent other){
      int result = Integer.compare(time, other.time);
      if(result == 0)
         result = Integer.compare(phase, other.phase);
      if(result == 0)
         result = Long.compare(sequence, other.sequence);
      return result;
   }
}
