package dashboard;

import model.SimProcess;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.util.ArrayList;

// scenario builder: make or edit inputs in the dashboard instead of a text editor
// it saves what you made into data/scenarios/ and then loads it through the normal manager load(),
// so the same validation is used no matter where the input came from
public class ScenarioBuilderPanel extends JPanel {

   // instance variables
   Dashboard dash;
   String[] processColumns = {"pid", "arrival", "burst", "priority"};
   DefaultTableModel processModel = new DefaultTableModel(processColumns, 0);
   JTable processTable = new JTable(processModel);
   JTextArea traceArea = new JTextArea(15, 30);
   JTextArea scriptArea = new JTextArea(15, 30);

   public ScenarioBuilderPanel(Dashboard dash){
      this.dash = dash;
      setLayout(new BorderLayout());

      JTabbedPane inner = new JTabbedPane();
      inner.addTab("Processes", buildProcessTab());
      inner.addTab("Memory Trace", buildTextTab(traceArea, "Send to Memory Manager", "trace"));
      inner.addTab("File Script", buildTextTab(scriptArea, "Send to File Manager", "script"));
      inner.addTab("Users / Devices / Network / Failures", buildLaterTab());
      add(inner, BorderLayout.CENTER);

      // start with the baseline so it isnt empty
      String[][] baseline = {{"P1", "0", "8", "3"}, {"P2", "1", "4", "1"}, {"P3", "2", "9", "4"}, {"P4", "3", "5", "2"}};
      for(int i = 0; i < baseline.length; i++)
         processModel.addRow(baseline[i]);
      traceArea.setText("# address or pid address, hex (0x..) or decimal\n0x0040\n0x10A0\n0x0044\n0x20B0\n");
      scriptArea.setText("# command path [text]\nmkdir /docs\nmkfile /docs/notes.txt\nwrite /docs/notes.txt Hello OS\ncat /docs/notes.txt\n");
   }

   // methods
   private JPanel buildProcessTab(){
      JPanel p = new JPanel(new BorderLayout());
      p.add(new JScrollPane(processTable), BorderLayout.CENTER);

      JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
      JButton addButton = new JButton("Add Row");
      JButton removeButton = new JButton("Remove Selected Row");
      JButton copyButton = new JButton("Copy From Process Manager");
      JButton sendButton = new JButton("Save + Send to Process Manager");
      addButton.addActionListener(e -> addRow());
      removeButton.addActionListener(e -> removeRow());
      copyButton.addActionListener(e -> copyFromManager());
      sendButton.addActionListener(e -> sendProcesses());
      buttons.add(addButton);
      buttons.add(removeButton);
      buttons.add(copyButton);
      buttons.add(sendButton);
      p.add(buttons, BorderLayout.SOUTH);

      JLabel help = new JLabel("  Edit the cells directly. arrival 0-1000, burst 1-100, priority 0-99 (lower = higher priority). Saved to data/scenarios/builder_processes.csv");
      p.add(help, BorderLayout.NORTH);
      return p;
   }

   private JPanel buildTextTab(JTextArea area, String buttonText, String kind){
      JPanel p = new JPanel(new BorderLayout());
      p.add(new JScrollPane(area), BorderLayout.CENTER);
      JButton sendButton = new JButton(buttonText);
      sendButton.addActionListener(e -> sendText(kind));
      JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
      buttons.add(sendButton);
      p.add(buttons, BorderLayout.SOUTH);
      return p;
   }

   private JPanel buildLaterTab(){
      JPanel p = new JPanel(new BorderLayout());
      JLabel label = new JLabel("<html><div style='padding:10px'>Planned for milestone 4:<ul>"
         + "<li>Users, roles and permissions (security.json)</li>"
         + "<li>Device requests (devices.json)</li>"
         + "<li>Nodes, links and packets (network.json)</li>"
         + "<li>Failure events (link down, device error) for the integrated scenario</li>"
         + "</ul></div></html>");
      label.setBorder(BorderFactory.createTitledBorder("Coming later"));
      p.add(label, BorderLayout.NORTH);
      return p;
   }

   private void addRow(){
      String[] row = {"P" + (processModel.getRowCount() + 1), "0", "1", "1"};
      processModel.addRow(row);
   }

   private void removeRow(){
      int selected = processTable.getSelectedRow();
      if(selected == -1){
         dash.error("Click a row first.");
         return;
      }
      processModel.removeRow(selected);
   }

   private void copyFromManager(){
      processModel.setRowCount(0);
      ArrayList<SimProcess> list = dash.getProcessManager().getProcesses();
      for(int i = 0; i < list.size(); i++){
         SimProcess sp = list.get(i);
         String[] row = {sp.getPid(), "" + sp.getArrival(), "" + sp.getBurst(), "" + sp.getPriority()};
         processModel.addRow(row);
      }
   }

   private void sendProcesses(){
      // if a cell is still being typed in, finish it first or the last edit gets lost
      if(processTable.isEditing())
         processTable.getCellEditor().stopCellEditing();

      String text = "pid,arrival,burst,priority\n";
      for(int r = 0; r < processModel.getRowCount(); r++){
         String line = "";
         for(int c = 0; c < 4; c++){
            Object value = processModel.getValueAt(r, c);
            String cell = "";
            if(value != null)
               cell = value.toString().trim();
            line += cell;
            if(c < 3)
               line += ",";
         }
         text += line + "\n";
      }
      saveAndLoad(text, "data/scenarios/builder_processes.csv", "Process");
   }

   private void sendText(String kind){
      if(kind.equals("trace"))
         saveAndLoad(traceArea.getText(), "data/scenarios/builder_trace.txt", "Memory");
      else
         saveAndLoad(scriptArea.getText(), "data/scenarios/builder_fs_script.txt", "File");
   }

   private void saveAndLoad(String text, String path, String managerName){
      new File("data/scenarios").mkdirs();
      try {
         PrintWriter out = new PrintWriter(path);
         out.print(text);
         out.close();
      } catch (FileNotFoundException e){
         dash.error("Could not save " + path);
         return;
      }

      if(dash.getController().getManager(managerName).load(path)){
         dash.getController().setScenarioName("builder");
         dash.info("Saved to " + path + " and loaded into the " + managerName + " Manager.");
      } else {
         ArrayList<String> problems = dash.getController().getManager(managerName).validate();
         String msg = "";
         for(int i = 0; i < problems.size(); i++)
            msg += problems.get(i) + "\n";
         dash.error("Saved, but the " + managerName + " Manager rejected it (nothing was changed):\n\n" + msg);
      }
      dash.refreshAll();
   }
}
