/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Shared Simulation Event
*/
package engine;

// the shared event record every manager uses (project doc section 3.1)
// timestamp, manager, event type, entity id, action, previous state, new state,
// outcome, duration/cost, message, and a correlation id to trace one scenario across managers
public class SimEvent {

   // instance variables
   int sequence;          // set by the EventLog so events at the same time keep their order
   int timestamp;
   String manager;
   String eventType;
   String entityId;
   String action;
   String previousState;
   String newState;
   String outcome;
   int cost;
   String message;
   String correlationId;

   public SimEvent(int timestamp, String manager, String eventType, String entityId, String action,
                   String previousState, String newState, String outcome, int cost, String message, String correlationId){
      this.timestamp = timestamp;
      this.manager = manager;
      this.eventType = eventType;
      this.entityId = entityId;
      this.action = action;
      this.previousState = previousState;
      this.newState = newState;
      this.outcome = outcome;
      this.cost = cost;
      this.message = message;
      this.correlationId = correlationId;
   }

   // methods
   public int getSequence(){
      return sequence;
   }

   public void setSequence(int sequence){
      this.sequence = sequence;
   }

   public int getTimestamp(){
      return timestamp;
   }

   public String getManager(){
      return manager;
   }

   public String getEventType(){
      return eventType;
   }

   public String getEntityId(){
      return entityId;
   }

   public String getAction(){
      return action;
   }

   public String getPreviousState(){
      return previousState;
   }

   public String getNewState(){
      return newState;
   }

   public String getOutcome(){
      return outcome;
   }

   public int getCost(){
      return cost;
   }

   public String getMessage(){
      return message;
   }

   public String getCorrelationId(){
      return correlationId;
   }

   // header line for the csv export, has to stay in the same order as toCsvRow
   public static String csvHeader(){
      return "sequence,timestamp_ms,manager,eventType,entityId,action,previousState,newState,outcome,cost_ms,message,correlationId";
   }

   public String toCsvRow(){
      return sequence + "," + SimTime.format(timestamp) + "," + clean(manager) + "," + clean(eventType) + ","
         + clean(entityId) + "," + clean(action) + "," + clean(previousState) + "," + clean(newState) + ","
         + clean(outcome) + "," + SimTime.format(cost) + "," + clean(message) + "," + clean(correlationId);
   }

   // used for the event explorer table
   public String[] toRow(){
      String[] row = {"" + sequence, SimTime.format(timestamp), manager, eventType, entityId, action,
                      previousState, newState, outcome, SimTime.format(cost), message, correlationId};
      return row;
   }

   // quoted CSV preserves messages and any embedded punctuation
   private String clean(String str){
      if(str == null)
         return "";
      if(str.contains(",") || str.contains("\"") || str.contains("\n") || str.contains("\r"))
         return "\"" + str.replace("\"", "\"\"") + "\"";
      return str;
   }

   public String toString(){
      return "[t=" + SimTime.format(timestamp) + " ms] " + manager + " " + eventType + " " + entityId + ": " + message;
   }
}
