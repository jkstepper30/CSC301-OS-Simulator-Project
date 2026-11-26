/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Discrete Event Manager Contract
*/
package engine;

// M2 managers schedule work on the controller instead of moving the clock
public interface EventParticipant {
   void bindController(SimulationController controller);
   void initializeEvents();
   boolean isEventValid(ScheduledEvent event);
   void handleEvent(ScheduledEvent event);
   void advanceTo(int time);
}
