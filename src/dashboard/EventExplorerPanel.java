package dashboard;

import engine.Manager;
import engine.SimEvent;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;

// event explorer: the shared event log as a table, filter by manager and search text
public class EventExplorerPanel extends JPanel {

   // instance variables
   Dashboard dash;
   JComboBox<String> managerBox;
   JTextField searchField = new JTextField(20);
   JLabel countLabel = new JLabel();
   DefaultTableModel model;

   public EventExplorerPanel(Dashboard dash){
      this.dash = dash;
      setLayout(new BorderLayout());

      ArrayList<Manager> managers = dash.getController().getManagers();
      String[] names = new String[managers.size() + 1];
      names[0] = "All";
      for(int i = 0; i < managers.size(); i++)
         names[i + 1] = managers.get(i).getName();
      managerBox = new JComboBox<String>(names);

      JButton filterButton = new JButton("Filter");
      JButton clearButton = new JButton("Clear Filter");
      filterButton.addActionListener(e -> refresh());
      clearButton.addActionListener(e -> clearFilter());
      searchField.addActionListener(e -> refresh());   // pressing enter in the box also filters

      JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
      top.add(new JLabel("Manager:"));
      top.add(managerBox);
      top.add(new JLabel("Search (entity, type, message, correlation id):"));
      top.add(searchField);
      top.add(filterButton);
      top.add(clearButton);
      top.add(countLabel);
      add(top, BorderLayout.NORTH);

      // same order as SimEvent.toRow(), just easier to read than the csv names
      String[] columns = {"#", "Time (ms)", "Manager", "Event", "Entity", "Action", "From", "To", "Outcome", "Cost (ms)", "Message", "Scenario"};
      int[] widths = {40, 70, 80, 100, 110, 80, 70, 80, 80, 70, 360, 70};
      model = new DefaultTableModel(columns, 0){
         public boolean isCellEditable(int row, int col){
            return false;
         }
      };
      JTable table = new JTable(model);
      table.setAutoCreateRowSorter(true);
      for(int i = 0; i < widths.length; i++)
         table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
      add(new JScrollPane(table), BorderLayout.CENTER);
   }

   // methods
   private void clearFilter(){
      managerBox.setSelectedIndex(0);
      searchField.setText("");
      refresh();
   }

   public void refresh(){
      ArrayList<SimEvent> events = dash.getController().getLog().filter((String) managerBox.getSelectedItem(), searchField.getText());
      model.setRowCount(0);
      for(int i = 0; i < events.size(); i++)
         model.addRow(events.get(i).toRow());
      countLabel.setText("   Showing " + events.size() + " of " + dash.getController().getLog().size() + " events");
   }
}
