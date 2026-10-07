package dashboard;

import tests.TestRunner;
import tests.TestRunner.TestResult;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;

// testing center: runs the same automated tests that github actions runs and shows expected vs actual
public class TestingCenterPanel extends JPanel {

   // instance variables
   Dashboard dash;
   JComboBox<String> groupBox;
   JLabel summaryLabel = new JLabel("No tests run yet.");
   String[] columns = {"Group", "Test", "Expected", "Actual", "Result"};
   DefaultTableModel model = new DefaultTableModel(columns, 0){
      public boolean isCellEditable(int row, int col){
         return false;
      }
   };
   JTable table = new JTable(model);

   public TestingCenterPanel(Dashboard dash){
      this.dash = dash;
      setLayout(new BorderLayout());

      // "All" first then every group
      String[] groups = new String[TestRunner.GROUPS.length + 1];
      groups[0] = "All";
      for(int i = 0; i < TestRunner.GROUPS.length; i++)
         groups[i + 1] = TestRunner.GROUPS[i];
      groupBox = new JComboBox<String>(groups);

      JButton runButton = new JButton("Run Tests");
      runButton.addActionListener(e -> runGroup((String) groupBox.getSelectedItem()));

      JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
      top.add(new JLabel("Test suite:"));
      top.add(groupBox);
      top.add(runButton);
      top.add(new JLabel("     "));
      top.add(summaryLabel);
      add(top, BorderLayout.NORTH);

      table.getColumnModel().getColumn(1).setPreferredWidth(300);
      add(new JScrollPane(table), BorderLayout.CENTER);

      JLabel note = new JLabel("  Unit + boundary + invalid input tests for milestone 1. Integration and stress tests get added as the managers are built.");
      add(note, BorderLayout.SOUTH);
   }

   // methods
   public void runGroup(String group){
      groupBox.setSelectedItem(group);
      ArrayList<TestResult> results = TestRunner.run(group);

      model.setRowCount(0);
      for(int i = 0; i < results.size(); i++)
         model.addRow(results.get(i).toRow());

      int passed = TestRunner.countPassed(results);
      int failed = results.size() - passed;
      summaryLabel.setText(group + ": " + passed + " passed, " + failed + " failed (" + results.size() + " total)");
   }
}
