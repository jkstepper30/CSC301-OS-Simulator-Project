package engine;

import java.util.ArrayList;
import java.util.HashMap;

// the interface every manager has to follow (project doc appendix A)
// keeps the dashboard and controller from needing to know how each manager works inside
public interface Manager {

   // appendix A operations
   boolean configure(HashMap<String, String> config);   // validate and apply settings
   boolean load(String filePath);                       // import an input file
   void reset();                                        // back to the known starting state
   void step(int time);                                 // advance one tick, can emit events
   void run(int stopTime);                              // keep stepping until stopTime
   String snapshot();                                   // current state as text
   HashMap<String, String> metrics();                   // measurements, units in the key name
   ArrayList<String> validate();                        // config/state errors and warnings
   String export(String format);                        // results as csv text

   // extra stuff the dashboard needs
   String getName();
   String getStatus();
   String[] getPolicies();
   String[] getConfigKeys();
   String getConfigValue(String key);
   String[] getTableHeaders();
   ArrayList<String[]> getTableRows();
}
