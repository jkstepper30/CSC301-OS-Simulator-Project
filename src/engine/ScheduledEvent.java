/*
Jonah Goodwine
Dr. Williams
CSC301 Operating Systems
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

   // R1: Equal times still need phase and insertion order for replay.
   // Compare directly so large sequence values cannot overflow by subtraction.
   public int compareTo(ScheduledEvent other){
      if(time < other.time)
         return -1;
      if(time > other.time)
         return 1;
      if(phase < other.phase)
         return -1;
      if(phase > other.phase)
         return 1;
      if(sequence < other.sequence)
         return -1;
      if(sequence > other.sequence)
         return 1;
      return 0;
   }
}
