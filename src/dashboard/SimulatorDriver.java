/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - Simulator entry point
 */
package dashboard;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

// starts the dashboard
// run from the project folder so the data/ paths work:  java -cp out dashboard.SimulatorDriver
public class SimulatorDriver {
   public static void main(String[] args){

      // use the normal windows/mac look instead of the default java one
      try {
         UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
      } catch (Exception e){
         System.out.println("Using default look and feel.");
      }

      // swing stuff has to be made on the swing thread
      SwingUtilities.invokeLater(new Runnable(){
         public void run(){
            Dashboard dash = new Dashboard();
            dash.setVisible(true);
         }
      });
   }
}
