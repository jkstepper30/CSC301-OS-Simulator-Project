package dashboard;

import engine.Manager;
import tests.TestRunner;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;

// one workspace tab for a manager: inputs, policy + settings, controls, state table, visual, metrics
// the same class is used for all 7 tabs since every manager follows the Manager interface
public class ManagerPanel extends JPanel {

   // instance variables
   Dashboard dash;
   Manager manager;
   JTextField fileField;
   JComboBox<String> policyBox;
   HashMap<String, JTextField> configFields = new LinkedHashMap<String, JTextField>();
   DefaultTableModel tableModel;
   JTable table;
   JPanel visual;
   JTextArea infoArea = new JTextArea(6, 40);

   public ManagerPanel(Dashboard dash, Manager manager, String defaultFile, JPanel visual){
      this.dash = dash;
      this.manager = manager;
      this.visual = visual;
      setLayout(new BorderLayout());

      add(buildInputs(defaultFile), BorderLayout.NORTH);

      // middle: state table on top, visual underneath
      tableModel = new DefaultTableModel(manager.getTableHeaders(), 0){
         public boolean isCellEditable(int row, int col){
            return false;
         }
      };
      table = new JTable(tableModel);
      JScrollPane tableScroll = new JScrollPane(table);
      tableScroll.setBorder(BorderFactory.createTitledBorder(manager.getName() + " state"));
      visual.setBorder(BorderFactory.createTitledBorder(manager.getName() + " visualization"));

      JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, visual);
      split.setResizeWeight(0.5);
      add(split, BorderLayout.CENTER);

      infoArea.setEditable(false);
      JScrollPane infoScroll = new JScrollPane(infoArea);
      infoScroll.setBorder(BorderFactory.createTitledBorder("Metrics and validation"));
      add(infoScroll, BorderLayout.SOUTH);
   }

   // methods
   private JPanel buildInputs(String defaultFile){
      JPanel top = new JPanel();
      top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
      top.setBorder(BorderFactory.createTitledBorder(manager.getName() + " Manager - inputs and controls"));

      // row 1: input file
      JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
      fileField = new JTextField(defaultFile, 32);
      JButton browseButton = new JButton("Browse...");
      JButton loadButton = new JButton("Load");
      browseButton.addActionListener(e -> browse());
      loadButton.addActionListener(e -> loadFile());
      row1.add(new JLabel("Input file:"));
      row1.add(fileField);
      row1.add(browseButton);
      row1.add(loadButton);

      // row 2: policy and the manager's own settings
      JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
      policyBox = new JComboBox<String>(manager.getPolicies());
      row2.add(new JLabel("Policy:"));
      row2.add(policyBox);

      String[] keys = manager.getConfigKeys();
      for(int i = 0; i < keys.length; i++){
         if(keys[i].equals("policy"))
            continue;
         JTextField field = new JTextField(manager.getConfigValue(keys[i]), 4);
         configFields.put(keys[i], field);
         row2.add(new JLabel(keys[i] + ":"));
         row2.add(field);
      }
      JButton applyButton = new JButton("Apply Settings");
      applyButton.addActionListener(e -> applySettings());
      row2.add(applyButton);

      // row 3: run / reset / test / export for just this manager
      JPanel row3 = new JPanel(new FlowLayout(FlowLayout.LEFT));
      JButton runButton = new JButton("Run This Manager");
      JButton resetButton = new JButton("Reset");
      JButton testButton = new JButton("Run Tests");
      JButton exportButton = new JButton("Export CSV");
      runButton.addActionListener(e -> runManager());
      resetButton.addActionListener(e -> resetManager());
      testButton.addActionListener(e -> runTests());
      exportButton.addActionListener(e -> exportCsv());
      row3.add(runButton);
      row3.add(resetButton);
      row3.add(testButton);
      row3.add(exportButton);

      top.add(row1);
      top.add(row2);
      top.add(row3);
      return top;
   }

   private void browse(){
      JFileChooser chooser = new JFileChooser(new File("data"));
      if(chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
         fileField.setText(chooser.getSelectedFile().getPath());
   }

   private void loadFile(){
      String path = fileField.getText().trim();
      if(path.equals("")){
         dash.error("Pick an input file first.");
         return;
      }

      if(manager.load(path)){
         dash.getController().setScenarioName(new File(path).getName());
         dash.info(manager.getName() + ": loaded " + manager.getTableRows().size() + " rows from " + path);
      } else {
         dash.error(manager.getName() + " could not load the file:\n\n" + problemsText());
      }
      dash.refreshAll();
   }

   private void applySettings(){
      HashMap<String, String> newConfig = new HashMap<String, String>();
      newConfig.put("policy", (String) policyBox.getSelectedItem());
      for(String key : configFields.keySet())
         newConfig.put(key, configFields.get(key).getText());

      if(!manager.configure(newConfig))
         dash.error("Settings not applied:\n\n" + problemsText());
      dash.refreshAll();
   }

   // runs only this manager from 0 to the stop time (manager level testing)
   private void runManager(){
      manager.reset();
      manager.run(dash.getStopTime());
      dash.refreshAll();
   }

   private void resetManager(){
      manager.reset();
      dash.refreshAll();
   }

   private void runTests(){
      String[] groups = TestRunner.GROUPS;
      for(int i = 0; i < groups.length; i++){
         if(groups[i].equals(manager.getName())){
            dash.runTestsFor(manager.getName());
            return;
         }
      }
      dash.info("The " + manager.getName() + " test suite gets added when this manager is built (see the sprint backlog).");
   }

   private void exportCsv(){
      new File("exports").mkdirs();
      String path = "exports/" + manager.getName().toLowerCase() + "_state.csv";
      try {
         PrintWriter out = new PrintWriter(path);
         out.print(manager.export("csv"));
         out.close();
         dash.info("Saved " + path);
      } catch (FileNotFoundException e){
         dash.error("Could not save " + path);
      }
   }

   private String problemsText(){
      ArrayList<String> problems = manager.validate();
      String str = "";
      for(int i = 0; i < problems.size(); i++)
         str += problems.get(i) + "\n";
      return str;
   }

   // reload the table and the metrics box from the manager
   public void refresh(){
      tableModel.setRowCount(0);
      ArrayList<String[]> rows = manager.getTableRows();
      for(int i = 0; i < rows.size(); i++)
         tableModel.addRow(rows.get(i));

      policyBox.setSelectedItem(manager.getConfigValue("policy"));

      String text = "Status: " + manager.getStatus() + "\n";
      HashMap<String, String> m = manager.metrics();
      for(String key : m.keySet())
         text += key + ": " + m.get(key) + "\n";

      ArrayList<String> problems = manager.validate();
      for(int i = 0; i < problems.size(); i++)
         text += problems.get(i) + "\n";
      infoArea.setText(text);

      visual.repaint();
   }
}
