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
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;

public class ScenarioBuilderPanel extends JPanel {
   Dashboard dash;
   String[] processColumns = {"pid", "arrival", "burst", "priority", "ioAfter", "ioDuration", "user"};
   DefaultTableModel processModel = new DefaultTableModel(processColumns, 0);
   JTable processTable = new JTable(processModel);
   JTextArea traceArea = new JTextArea(15, 30);
   JTextArea scriptArea = new JTextArea(15, 30);
   JTextArea requestArea = new JTextArea(15, 30);

   String[] newNames = {"Security", "Device", "Network", "Parallel"};
   JTextArea[] newInputs = new JTextArea[newNames.length];

   public ScenarioBuilderPanel(Dashboard dash){
      this.dash = dash;
      setLayout(new BorderLayout());
      JTabbedPane inner = new JTabbedPane();
      inner.addTab("Processes", buildProcessTab());
      inner.addTab("Memory trace", buildTextTab(traceArea, "trace"));
      inner.addTab("File script", buildTextTab(scriptArea, "script"));
      inner.addTab("Process requests", buildRequestTab());
      for(int i = 0; i < newNames.length; i++){
         newInputs[i] = new JTextArea(15, 30);
         inner.addTab(newNames[i], buildTextTab(newInputs[i], newNames[i]));
      }
      JPanel storage = new JPanel(new FlowLayout(FlowLayout.LEFT));
      storage.add(actionButton("Save applied scenario", "saveScenario"));
      storage.add(actionButton("Open scenario", "openScenario"));
      storage.add(new JLabel("Apply edited inputs first. Opening a scenario starts at time zero."));
      add(storage, BorderLayout.NORTH);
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
            if(action.equals("add")){
               if(processTable.isEditing() && !processTable.getCellEditor().stopCellEditing()) return;
               processModel.addRow(new String[]{suggestProcessId(processModel), "0", "1", "1", "0", "0", "student"});
            }
            if(action.equals("remove")) removeRow();
            if(action.equals("example")) sixProcesses();
            if(action.equals("copy")) copyInput(dash.getProcessManager());
            if(action.equals("load")) loadProcesses();
            if(action.equals("send")) sendProcesses();
            if(action.equals("saveScenario") || action.equals("openScenario")) scenarioDialog(action.equals("saveScenario"));
         }
      });
      return button;
   }

   public static String suggestProcessId(DefaultTableModel rows){
      HashSet<String> used = new HashSet<String>();
      for(int i = 0; i < rows.getRowCount(); i++){
         Object pid = rows.getValueAt(i, 0);
         if(pid != null) used.add(pid.toString().trim());
      }
      // A deleted row or a hand-edited PID can leave the next number in use.
      int number = rows.getRowCount() + 1;
      while(used.contains("P" + number)) number++;
      return "P" + number;
   }

   private void scenarioDialog(boolean saving){
      if(!dash.prepareEdit()) return;
      JFileChooser chooser = new JFileChooser(new File("data/scenarios"));
      if(saving) chooser.setFileFilter(new FileNameExtensionFilter("OS Simulator scenario (.scenario)", "scenario"));
      else chooser.setFileFilter(new FileNameExtensionFilter("OS Simulator scenario (.scenario, .json)", "scenario", "json"));
      try {
         if(saving){
            if(!dash.applyRunSettings() || chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
            File target = chooser.getSelectedFile();
            if(!target.getName().endsWith(".scenario")) target = new File(target.getPath() + ".scenario");
            if(target.exists() && javax.swing.JOptionPane.showConfirmDialog(this, "Replace " + target.getName() + "?",
                  "Save scenario", javax.swing.JOptionPane.YES_NO_OPTION) != javax.swing.JOptionPane.YES_OPTION) return;
            engine.ScenarioFile.save(target.toPath(), dash.getController());
            dash.info("Saved " + target.getName());
         } else if(chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION){
            dash.installScenario(engine.ScenarioFile.open(chooser.getSelectedFile().toPath()));
            dash.showTab("Scenario Builder");
         }
      } catch(Exception exception){ dash.error(exception.getMessage()); }
   }

   private JPanel buildTextTab(final JTextArea area, final String kind){
      JPanel panel = new JPanel(new BorderLayout());
      panel.add(new JScrollPane(area), BorderLayout.CENTER);
      JButton button = new JButton("Validate, save and apply input");
      button.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){
            if(kind.equals("trace")) saveAndLoad(area.getText(), "data/scenarios/builder_trace.txt", "Memory");
            else if(kind.equals("script")) saveAndLoad(area.getText(), "data/scenarios/builder_fs_script.txt", "File");
            else {
               String extension = ".json";
               if(kind.equals("Parallel")) extension = ".csv";
               saveAndLoad(area.getText(), "data/scenarios/builder_" + kind + extension, kind);
            }
         }
      });
      panel.add(button, BorderLayout.SOUTH);
      panel.setBorder(BorderFactory.createTitledBorder("Edit input, then apply before running or saving the scenario"));
      return panel;
   }

   private JPanel buildRequestTab(){
      JPanel panel = new JPanel(new BorderLayout());
      panel.add(new JLabel("Format: PID consumed_CPU_ms manager payload. Managers: memory, file, device, network, parallel."), BorderLayout.NORTH);
      panel.add(new JScrollPane(requestArea), BorderLayout.CENTER);
      JButton button = new JButton("Validate, save and attach requests");
      button.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){
            saveAndLoad(requestArea.getText(), "data/scenarios/builder_requests.txt", "Process requests");
         }
      });
      panel.add(button, BorderLayout.SOUTH);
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
      for(Manager manager : dash.getController().getManagers()) copyInput(manager);
   }

   public void copyInput(Manager manager){
      String name = manager.getName();
      if(!name.equals("Process")){
         String text = ((engine.BaseManager) manager).getInputSource();
         if(name.equals("Memory")) traceArea.setText(text);
         if(name.equals("File")) scriptArea.setText(text);
         for(int i = 0; i < newNames.length; i++)
            if(name.equals(newNames[i])) newInputs[i].setText(text);
         return;
      }
      if(processTable.isEditing()) processTable.getCellEditor().stopCellEditing();
      processModel.setRowCount(0);
      ArrayList<SimProcess> processes = dash.getProcessManager().getProcesses();
      for(int i = 0; i < processes.size(); i++){
         SimProcess process = processes.get(i);
         processModel.addRow(new String[]{process.getPid(), SimTime.format(process.getArrival()), SimTime.format(process.getBurst()),
            "" + process.getPriority(), SimTime.format(process.getIoAfter()), SimTime.format(process.getIoDuration()), process.getUser()});
      }
      requestArea.setText(dash.getProcessManager().requestText());

   }

   private void loadProcesses(){
      if(!dash.prepareEdit()) return;
      JFileChooser chooser = new JFileChooser(new File("data"));
      chooser.setFileFilter(new FileNameExtensionFilter("Process inputs inside data/ (CSV or JSON)", "csv", "json"));
      if(chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
      String path = chooser.getSelectedFile().getPath();
      if(dash.getProcessManager().load(path)){
         dash.scenarioChanged(chooser.getSelectedFile().getName());
         copyInput(dash.getProcessManager());
         dash.info("Validated and loaded " + path + ". The shared run was reset.");
      } else {
         dash.error("Input rejected; the current run is preserved.\n" + problems(dash.getProcessManager()));
         dash.refreshAll();
      }
   }

   private void sendProcesses(){
      if(processTable.isEditing() && !processTable.getCellEditor().stopCellEditing()) return;
      StringBuilder text = new StringBuilder(String.join(",", processColumns) + "\n");
      for(int row = 0; row < processModel.getRowCount(); row++){
         for(int column = 0; column < processColumns.length; column++){
            Object value = processModel.getValueAt(row, column);
            String cell = "";
            if(value != null) cell = value.toString().trim();
            if(cell.contains(",") || cell.contains("\n") || cell.contains("\r") || cell.contains("\"")){
               dash.error("Cells cannot contain commas, quotes or line breaks.");
               return;
            }
            if((column == 4 || column == 5) && cell.length() == 0) cell = "0";
            if(column == 6 && cell.length() == 0) cell = "student";
            if(column > 0) text.append(',');
            text.append(cell);
         }
         text.append('\n');
      }
      saveAndLoad(text.toString(), "data/scenarios/builder_processes.csv", "Process");
   }

   private void saveAndLoad(String text, String path, String name){
      if(!dash.prepareEdit()) return;
      boolean requests = name.equals("Process requests");
      engine.BaseManager manager = requests ? dash.getProcessManager() : (engine.BaseManager)dash.getController().getManager(name);
      try {
         if(!applyAndSaveInput(manager,text,Path.of(path),requests)){
            dash.error("Input rejected.\n" + problems(manager));
            dash.refreshAll();
            return;
         }
         dash.scenarioChanged("builder");
         if(requests) dash.info("Requests attached and saved. Set their managers to process mode before Run.");
         else {
            copyInput(manager);
            dash.info("Validated and saved " + path + ". The shared run was reset.");
         }
      } catch(IOException error){
         dash.error(error.getMessage());
         dash.refreshAll();
      }
   }

   // Preserve the last accepted fixture when an edited input fails validation.
   public static boolean applyAndSaveInput(engine.BaseManager manager, String text, Path target, boolean requests) throws IOException {
      String filename = target.getFileName().toString();
      String extension = filename.substring(filename.lastIndexOf('.'));
      Path directory = target.toAbsolutePath().getParent();
      Files.createDirectories(directory);
      Path candidate = Files.createTempFile(directory,"builder-",extension);
      try {
         Files.writeString(candidate,text);
         boolean accepted;
         if(requests) accepted = ((managers.ProcessManager)manager).loadRequestText(text);
         else accepted = manager.loadScenarioInput(text,extension);
         if(!accepted) return false;
         try {
            try {
               Files.move(candidate,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            } catch(java.nio.file.AtomicMoveNotSupportedException error){
               Files.move(candidate,target,StandardCopyOption.REPLACE_EXISTING);
            }
         } catch(IOException error){
            throw new IOException("Input applied to the simulator. Saving " + filename + " failed: " + error.getMessage(),error);
         }
         return true;
      } finally {
         Files.deleteIfExists(candidate);
      }
   }

   private String problems(Manager manager){
      StringBuilder text = new StringBuilder();
      ArrayList<String> messages = manager.validate();
      for(int i = 0; i < messages.size(); i++) text.append(messages.get(i)).append('\n');
      return text.toString();
   }
}
