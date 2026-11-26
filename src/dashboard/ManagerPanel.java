/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - Manager workspaces
 */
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
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;

public class ManagerPanel extends JPanel {
   Dashboard dash;
   Manager manager;
   JTextField fileField;
   JComboBox<String> policyBox;
   HashMap<String, JTextField> configFields = new LinkedHashMap<String, JTextField>();
   DefaultTableModel tableModel;
   JPanel visual;
   JTextArea infoArea = new JTextArea(3, 40);

   public ManagerPanel(Dashboard dash, Manager manager, String defaultFile, JPanel visual){
      this.dash = dash;
      this.manager = manager;
      this.visual = visual;
      setLayout(new BorderLayout(0,8));
      setBackground(java.awt.Color.WHITE);
      setBorder(BorderFactory.createEmptyBorder(10,16,8,16));
      JScrollPane inputScroll = new JScrollPane(buildInputs(defaultFile),
         JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
      inputScroll.setBorder(null);
      inputScroll.setPreferredSize(new java.awt.Dimension(100,
         inputScroll.getPreferredSize().height + inputScroll.getHorizontalScrollBar().getPreferredSize().height));
      add(inputScroll, BorderLayout.NORTH);
      tableModel = ResultsPanel.tableModel(manager.getTableHeaders());
      JTable table = new JTable(tableModel);
      table.setRowHeight(26);
      table.setShowVerticalLines(false);
      table.setFillsViewportHeight(true);
      table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
      for(int i = 0; i < table.getColumnCount(); i++) table.getColumnModel().getColumn(i).setPreferredWidth(100);
      JScrollPane state = new JScrollPane(table);
      state.setBorder(BorderFactory.createTitledBorder(manager.getName() + " state (times in ms)"));
      visual.setBorder(BorderFactory.createTitledBorder("Manager results and visuals"));
      JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, state, visual);
      split.setResizeWeight(0.5);
      split.setDividerLocation(150);
      add(split, BorderLayout.CENTER);
      infoArea.setEditable(false);
      JScrollPane info = new JScrollPane(infoArea);
      info.setBorder(BorderFactory.createTitledBorder("Metrics and validation"));
      add(info, BorderLayout.SOUTH);
   }

   private JButton actionButton(String title, final String command){
      JButton button = new JButton(title);
      // The shared run is the main action on every manager page, so it gets the accent style.
      if(command.equals("run")) CommandButtonUI.accent(button);
      button.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){
            if(command.equals("browse")) browse();
            if(command.equals("load")) loadFile();
            if(command.equals("apply")) applySettings();
            if(command.equals("run")) dash.runSim();
            if(command.equals("reset")) dash.resetSim();
            if(command.equals("test")) runTests();
            if(command.equals("export")) exportCsv();
         }
      });
      return button;
   }

   private JPanel buildInputs(String path){
      JPanel top = new JPanel();
      top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
      JLabel title = new JLabel(manager.getName() + " Manager");
      title.setFont(WorkspaceTheme.title(24f));
      title.setForeground(WorkspaceTheme.text);
      JPanel titleRow = new JPanel(new FlowLayout(FlowLayout.LEFT,8,5));
      titleRow.add(title);
      top.add(titleRow);
      JPanel files = new JPanel(new FlowLayout(FlowLayout.LEFT));
      fileField = new JTextField(path, 40);
      files.add(new JLabel("File to import:"));
      files.add(fileField);
      files.add(actionButton("Browse", "browse"));
      files.add(actionButton("Validate and load", "load"));
      top.add(files);
      JPanel policy = new JPanel(new FlowLayout(FlowLayout.LEFT));
      policyBox = new JComboBox<String>(manager.getPolicies());
      policyBox.setSelectedItem(manager.getConfigValue("policy"));
      policy.add(new JLabel("Policy:"));
      policy.add(policyBox);
      String[] keys = manager.getConfigKeys();
      for(int i = 0; i < keys.length; i++){
         if(keys[i].equals("policy")) continue;
         JTextField field = new JTextField(manager.getConfigValue(keys[i]), 5);
         configFields.put(keys[i], field);
         policy.add(new JLabel(keys[i] + ":"));
         policy.add(field);
      }
      top.add(policy);
      JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT));
      actions.add(actionButton("Apply settings and reset", "apply"));
      actions.add(actionButton("Run shared simulation", "run"));
      actions.add(actionButton("Reset shared simulation", "reset"));
      String testLabel = "Run tests";
      if(manager.getName().equals("Process")) testLabel = "Run scheduler tests";
      actions.add(actionButton(testLabel, "test"));
      actions.add(actionButton("Export state CSV", "export"));
      top.add(actions);
      if(manager.getName().equals("Process")){
         top.add(new JLabel("  Time settings use ms. priorityPreemptive is true/false. Apply settings before Run or Compare."));
      }
      return top;
   }

   private void browse(){
      JFileChooser chooser = new JFileChooser(new File("data"));
      if(chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) fileField.setText(chooser.getSelectedFile().getPath());
   }

   private void loadFile(){
      if(!dash.prepareEdit()) return;
      String path = fileField.getText().trim();
      if(path.length() == 0){ dash.error("Choose an input file first."); return; }
      if(manager.load(path)){
         dash.scenarioChanged(new File(path).getName());
         dash.builder.copyInput(manager);
         dash.info("Loaded " + path + ". The shared run was reset.");
      } else {
         dash.error("Input rejected; loaded state is unchanged.\n" + problemsText());
         dash.refreshAll();
      }
   }

   private void applySettings(){
      if(!dash.prepareEdit()) return;
      HashMap<String, String> values = new HashMap<String, String>();
      values.put("policy", (String) policyBox.getSelectedItem());
      for(String key : configFields.keySet()) values.put(key, configFields.get(key).getText().trim());
      if(manager.configure(values)){
         dash.scenarioChanged(dash.getController().getScenarioName());
      } else {
         dash.error("Settings rejected; active settings are unchanged.\n" + problemsText());
         dash.refreshAll();
      }
   }

   private void runTests(){
      if(manager.getName().equals("Process")){
         dash.runTestsFor("Scheduling");
         return;
      }
      for(int i = 0; i < TestRunner.GROUPS.length; i++){
         if(TestRunner.GROUPS[i].equals(manager.getName())){
            dash.runTestsFor(manager.getName());
            return;
         }
      }
      dash.info("This manager's execution tests are planned for its implementation milestone.");
   }

   private void exportCsv(){
      if(!dash.prepareEdit()) return;
      new File("exports").mkdirs();
      String path = "exports/" + manager.getName().toLowerCase() + "_state.csv";
      try {
         RunExports.writeTable(path, manager.getTableHeaders(), manager.getTableRows());
         dash.info("Saved " + path);
      } catch(Exception exception){
         dash.error("Export failed: " + exception.getMessage());
      }
   }

   private String problemsText(){
      StringBuilder text = new StringBuilder();
      ArrayList<String> problems = manager.validate();
      for(int i = 0; i < problems.size(); i++) text.append(problems.get(i)).append('\n');
      return text.toString();
   }

   public void refresh(){
      ResultsPanel.fill(tableModel, manager.getTableRows());
      StringBuilder text = new StringBuilder("Status: " + manager.getStatus() + "\n");
      HashMap<String, String> metrics = manager.metrics();
      for(String key : metrics.keySet()) text.append(key).append(": ").append(metrics.get(key)).append('\n');
      text.append(problemsText());
      if(!infoArea.getText().equals(text.toString())){
         infoArea.setText(text.toString());
         infoArea.setCaretPosition(0);
      }
      if(visual instanceof GanttPanel) ((GanttPanel) visual).refresh();
      else if(visual instanceof MemoryPanel) ((MemoryPanel) visual).refresh();
      else if(visual instanceof FilePanel) ((FilePanel) visual).refresh();
      else if(visual instanceof ParallelPanel) ((ParallelPanel) visual).refresh();
      else if(visual instanceof SecurityPanel) ((SecurityPanel) visual).refresh();
      else if(visual instanceof DeviceTimelinePanel) ((DeviceTimelinePanel) visual).refresh();
      else if(visual instanceof TopologyPanel) ((TopologyPanel) visual).refresh();
      else visual.repaint();
   }

   public void syncSettings(){
      policyBox.setSelectedItem(manager.getConfigValue("policy"));
      for(String key : configFields.keySet()) configFields.get(key).setText(manager.getConfigValue(key));
   }
}
