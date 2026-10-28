/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - Scenario editing and validation
 */
package dashboard;

import engine.Manager;
import engine.SimTime;
import model.SimProcess;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

public class ScenarioBuilderPanel extends JPanel {
   Dashboard dash;
   String[] processColumns = {"pid", "arrival", "burst", "priority", "ioAfter", "ioDuration"};
   DefaultTableModel processModel = new DefaultTableModel(processColumns, 0);
   JTable processTable = new JTable(processModel);
   JTextArea traceArea = new JTextArea(15, 30);
   JTextArea scriptArea = new JTextArea(15, 30);

   public ScenarioBuilderPanel(Dashboard dash){
      this.dash = dash;
      setLayout(new BorderLayout());
      JTabbedPane inner = new JTabbedPane();
      inner.addTab("Processes", buildProcessTab());
      inner.addTab("Memory trace (parser)", buildTextTab(traceArea, "trace"));
      inner.addTab("File script (parser)", buildTextTab(scriptArea, "script"));
      inner.addTab("Other managers", dash.placeholder("Users, devices, network and parallel editors are planned for later milestones."));
      add(inner, BorderLayout.CENTER);
      sixProcesses();
      traceArea.setText("# address or pid address; hexadecimal or decimal\n0x0040\n0x10A0\n0x0044\n0x20B0\n");
      scriptArea.setText("mkdir /docs\nmkfile /docs/notes.txt\nwrite /docs/notes.txt Hello OS\ncat /docs/notes.txt\n");
   }

   private JPanel buildProcessTab(){
      JPanel panel = new JPanel(new BorderLayout());
      panel.add(new JScrollPane(processTable), BorderLayout.CENTER);
      JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
      buttons.add(actionButton("Add row", "add"));
      buttons.add(actionButton("Remove row", "remove"));
      buttons.add(actionButton("Six-process example", "example"));
      buttons.add(actionButton("Copy loaded input", "copy"));
      buttons.add(actionButton("Load CSV / JSON", "load"));
      buttons.add(actionButton("Validate, save and apply", "send"));
      panel.add(buttons, BorderLayout.SOUTH);
      panel.add(new JLabel("<html>Times are milliseconds in 0.1 ms units; lower priority numbers rank higher.<br>"
         + "ioAfter = CPU time before one I/O block; ioDuration = blocked duration. Use 0,0 for no I/O. Applying valid input resets the run.</html>"), BorderLayout.NORTH);
      return panel;
   }

   private JButton actionButton(String title, final String action){
      JButton button = new JButton(title);
      button.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){
            if(action.equals("add")) processModel.addRow(new String[]{"P" + (processModel.getRowCount() + 1), "0", "1", "1", "0", "0"});
            if(action.equals("remove")) removeRow();
            if(action.equals("example")) sixProcesses();
            if(action.equals("copy")) copyFromManager();
            if(action.equals("load")) loadProcesses();
            if(action.equals("send")) sendProcesses();
         }
      });
      return button;
   }

   private JPanel buildTextTab(final JTextArea area, final String kind){
      JPanel panel = new JPanel(new BorderLayout());
      panel.add(new JScrollPane(area), BorderLayout.CENTER);
      JButton button = new JButton("Validate, save and apply parser input");
      button.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){
            if(kind.equals("trace")) saveAndLoad(area.getText(), "data/scenarios/builder_trace.txt", "Memory");
            else saveAndLoad(area.getText(), "data/scenarios/builder_fs_script.txt", "File");
         }
      });
      panel.add(button, BorderLayout.SOUTH);
      panel.setBorder(BorderFactory.createTitledBorder("M1 parser retained; full execution is planned for M3"));
      return panel;
   }

   private void sixProcesses(){
      processModel.setRowCount(0);
      String[][] rows = {
         {"A", "0", "3", "3", "1", "2"}, {"B", "0.5", "2", "1", "0", "0"},
         {"C", "1", "1", "2", "0", "0"}, {"D", "4", "1", "0", "0", "0"},
         {"E", "4.5", "0.5", "4", "0", "0"}, {"F", "5", "1.5", "5", "0", "0"}
      };
      for(int i = 0; i < rows.length; i++) processModel.addRow(rows[i]);
   }

   private void removeRow(){
      int row = processTable.getSelectedRow();
      if(row < 0){
         dash.error("Select a row first.");
         return;
      }
      if(processTable.isEditing()) processTable.getCellEditor().stopCellEditing();
      processModel.removeRow(row);
   }

   public void copyFromManager(){
      if(dash.busy) return;
      if(processTable.isEditing()) processTable.getCellEditor().stopCellEditing();
      processModel.setRowCount(0);
      ArrayList<SimProcess> processes = dash.getProcessManager().getProcesses();
      for(int i = 0; i < processes.size(); i++){
         SimProcess process = processes.get(i);
         processModel.addRow(new String[]{process.getPid(), SimTime.format(process.getArrival()), SimTime.format(process.getBurst()),
            "" + process.getPriority(), SimTime.format(process.getIoAfter()), SimTime.format(process.getIoDuration())});
      }
   }

   private void loadProcesses(){
      if(!dash.prepareEdit()) return;
      JFileChooser chooser = new JFileChooser(new File("data"));
      chooser.setFileFilter(new FileNameExtensionFilter("Process inputs inside data/ (CSV or JSON)", "csv", "json"));
      if(chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
      String path = chooser.getSelectedFile().getPath();
      if(dash.getProcessManager().load(path)){
         dash.scenarioChanged(chooser.getSelectedFile().getName());
         copyFromManager();
         dash.info("Validated and loaded " + path + ". The shared run was reset.");
      } else {
         dash.error("Input rejected; the current run is preserved.\n" + problems(dash.getProcessManager()));
         dash.refreshAll();
      }
   }

   private void sendProcesses(){
      if(processTable.isEditing() && !processTable.getCellEditor().stopCellEditing()) return;
      StringBuilder text = new StringBuilder("pid,arrival,burst,priority,ioAfter,ioDuration\n");
      for(int row = 0; row < processModel.getRowCount(); row++){
         for(int column = 0; column < processColumns.length; column++){
            Object value = processModel.getValueAt(row, column);
            String cell = "";
            if(value != null) cell = value.toString().trim();
            if(cell.contains(",") || cell.contains("\n") || cell.contains("\r") || cell.contains("\"")){
               dash.error("Cells cannot contain commas, quotes or line breaks.");
               return;
            }
            if(column >= 4 && cell.length() == 0) cell = "0";
            if(column > 0) text.append(',');
            text.append(cell);
         }
         text.append('\n');
      }
      saveAndLoad(text.toString(), "data/scenarios/builder_processes.csv", "Process");
   }

   private void saveAndLoad(String text, String path, String name){
      if(!dash.prepareEdit()) return;
      new File("data/scenarios").mkdirs();
      try {
         PrintWriter output = new PrintWriter(path, StandardCharsets.UTF_8);
         output.print(text);
         output.close();
         if(output.checkError()) throw new java.io.IOException("Write failed");
      } catch(Exception exception){
         dash.error("Cannot save the input: " + exception.getMessage());
         return;
      }
      Manager manager = dash.getController().getManager(name);
      if(manager.load(path)){
         dash.scenarioChanged("builder");
         dash.info("Validated and saved " + path + ". The shared run was reset.");
      } else {
         dash.error("Input saved for correction but rejected; the current run is preserved.\n" + problems(manager));
         dash.refreshAll();
      }
   }

   private String problems(Manager manager){
      StringBuilder text = new StringBuilder();
      ArrayList<String> messages = manager.validate();
      for(int i = 0; i < messages.size(); i++) text.append(messages.get(i)).append('\n');
      return text.toString();
   }
}
