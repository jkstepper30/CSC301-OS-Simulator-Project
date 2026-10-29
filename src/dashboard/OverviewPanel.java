/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - System overview
 */
package dashboard;

import engine.Manager;
import engine.SimTime;
import engine.SimulationController;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.ArrayList;

// overview tab: a status card for every manager + a system summary
public class OverviewPanel extends JPanel {

   // instance variables
   Dashboard dash;
   ArrayList<JLabel> cardLabels = new ArrayList<JLabel>();
   JTextArea summary = new JTextArea(10, 40);

   public OverviewPanel(Dashboard dash){
      this.dash = dash;
      setLayout(new BorderLayout());

      JLabel title = new JLabel("<html><h2>Operating System Simulator</h2>"
         + "M2 process scheduling with shared event time; other managers retain parser/demo workspaces. Start here: click <b>Load Baseline Scenario</b>, "
         + "then <b>Step</b> or <b>Run</b>. Each manager has its own tab on the left.</html>");
      title.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
      add(title, BorderLayout.NORTH);

      // one card per manager
      ArrayList<Manager> managers = dash.getController().getManagers();
      JPanel cards = new JPanel(new GridLayout(2, 4, 8, 8));
      cards.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
      for(int i = 0; i < managers.size(); i++){
         JLabel label = new JLabel();
         label.setBorder(BorderFactory.createTitledBorder(managers.get(i).getName() + " Manager"));
         label.setVerticalAlignment(JLabel.TOP);
         cardLabels.add(label);
         cards.add(label);
      }
      add(cards, BorderLayout.CENTER);

      summary.setEditable(false);
      JScrollPane scroll = new JScrollPane(summary);
      scroll.setBorder(BorderFactory.createTitledBorder("System summary"));
      add(scroll, BorderLayout.SOUTH);
   }

   // methods
   public void refresh(){
      SimulationController c = dash.getController();
      ArrayList<Manager> managers = c.getManagers();
      int warnings = 0;
      String warningText = "";

      for(int i = 0; i < managers.size(); i++){
         Manager m = managers.get(i);
         cardLabels.get(i).setText("<html>Status: <b>" + m.getStatus() + "</b><br>"
            + "Rows: " + m.getTableRows().size() + "<br>"
            + "Policy: " + m.getConfigValue("policy") + "<br>"
            + "Events: " + c.getLog().countForManager(m.getName()) + "</html>");

         ArrayList<String> problems = m.validate();
         for(int j = 0; j < problems.size(); j++){
            if(problems.get(j).startsWith("ERROR")){
               warnings++;
               warningText += "  " + m.getName() + ": " + problems.get(j) + "\n";
            }
         }
      }

      String text = "Current time: " + SimTime.format(c.getClock().getTime()) + " ms (1 tick = 0.1 ms)\n";
      text += "Run state: " + c.getRunState() + "\n";
      text += "Active scenario: " + c.getScenarioName() + "\n";
      text += "Seed: " + c.getSeed() + "    Stop at: " + SimTime.format(c.getStopTime()) + " ms\n";
      text += "Events logged: " + c.getLog().size() + "\n";
      text += "Warnings: " + warnings + "\n" + warningText;
      summary.setText(text);
   }
}
