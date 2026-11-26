/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - Simulator entry point
 */
package dashboard;

import javax.swing.SwingUtilities;


// starts the dashboard
// run from the project folder so the data/ paths work:  java -cp out dashboard.SimulatorDriver
public class SimulatorDriver {
   public static void main(String[] args){

      // swing stuff has to be made on the swing thread
      SwingUtilities.invokeLater(new Runnable(){
         public void run(){
            WorkspaceTheme.install();
            Dashboard dash = new Dashboard();
            javax.swing.JFrame frame = new javax.swing.JFrame("OS Simulator");
            frame.setDefaultCloseOperation(javax.swing.JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(dash);
            java.awt.Rectangle screen = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            frame.setSize(Math.min(1360,screen.width), Math.min(880,screen.height));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
         }
      });
   }
}
