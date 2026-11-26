/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - Background tests and evidence
 */
package dashboard;

import tests.TestRunner;
import tests.TestRunner.TestResult;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.util.ArrayList;

public class TestingCenterPanel extends JPanel {
   Dashboard dash;
   JComboBox<String> groupBox;
   JLabel summaryLabel = new JLabel("No tests run yet.");
   String[] columns = {"Group", "Test", "Expected", "Actual", "Result"};
   DefaultTableModel model = ResultsPanel.tableModel(columns);
   JTable table = new JTable(model);

   public TestingCenterPanel(Dashboard dash){
      this.dash = dash;
      setLayout(new BorderLayout());
      String[] groups = new String[TestRunner.GROUPS.length + 1];
      groups[0] = "All";
      for(int i = 0; i < TestRunner.GROUPS.length; i++) groups[i + 1] = TestRunner.GROUPS[i];
      groupBox = new JComboBox<String>(groups);
      JButton run = new JButton("Run tests");
      run.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){ runGroup((String) groupBox.getSelectedItem()); }
      });
      JButton export = new JButton("Export test evidence");
      export.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){ exportTests(); }
      });
      JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
      top.add(new JLabel("Suite:"));
      top.add(groupBox);
      top.add(run);
      top.add(export);
      top.add(summaryLabel);
      add(top, BorderLayout.NORTH);
      table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
      int[] widths = {90, 340, 300, 300, 75};
      for(int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
      add(new JScrollPane(table), BorderLayout.CENTER);
      add(new JLabel("  Same test runner as the command line and CI. Tests run in the background; live simulation is paused."), BorderLayout.SOUTH);
   }

   public void runGroup(final String group){
      if(!dash.beginWork("Running " + group + " tests...")) return;
      groupBox.setSelectedItem(group);
      summaryLabel.setText("Running...");
      SwingWorker<ArrayList<TestResult>, Void> worker = new SwingWorker<ArrayList<TestResult>, Void>(){
         protected ArrayList<TestResult> doInBackground(){ return TestRunner.run(group); }
         protected void done(){
            try {
               ArrayList<TestResult> results = get();
               model.setRowCount(0);
               for(int i = 0; i < results.size(); i++) model.addRow(results.get(i).toRow());
               int passed = TestRunner.countPassed(results);
               summaryLabel.setText(group + ": " + passed + " passed, " + (results.size() - passed) + " failed");
            } catch(Exception exception){
               summaryLabel.setText("Test run failed.");
               dash.error("Tests could not finish: " + exception.getMessage());
            }
            dash.endWork();
         }
      };
      worker.execute();
   }

   private void exportTests(){
      if(!dash.prepareEdit()) return;
      if(model.getRowCount() == 0){ dash.error("Run a test suite first."); return; }
      new File("exports").mkdirs();
      ArrayList<String[]> rows = new ArrayList<String[]>();
      for(int row = 0; row < model.getRowCount(); row++){
         String[] values = new String[columns.length];
         for(int column = 0; column < values.length; column++) values[column] = "" + model.getValueAt(row, column);
         rows.add(values);
      }
      try {
         RunExports.writeTable("exports/test_results.csv", columns, rows);
         dash.info("Saved exports/test_results.csv.");
      } catch(Exception exception){
         dash.error("Export failed: " + exception.getMessage());
      }
   }
}
