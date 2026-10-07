package dashboard;

import managers.ProcessManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.util.ArrayList;

// results + comparison layout
// left: policy A vs policy B on the same input, right: per process table, bottom: gantt
// only FCFS has numbers in milestone 1, the layout is here so the other policies just plug in later
public class ResultsPanel extends JPanel {

   // instance variables
   Dashboard dash;
   JComboBox<String> policyA;
   JComboBox<String> policyB;
   String[] compareColumns = {"Metric", "Policy A", "Policy B"};
   DefaultTableModel compareModel = new DefaultTableModel(compareColumns, 0);
   DefaultTableModel perProcessModel;

   public ResultsPanel(Dashboard dash){
      this.dash = dash;
      setLayout(new BorderLayout());
      ProcessManager pm = dash.getProcessManager();

      policyA = new JComboBox<String>(pm.getPolicies());
      policyB = new JComboBox<String>(pm.getPolicies());
      policyB.setSelectedIndex(3);
      JButton compareButton = new JButton("Compare");
      JButton exportButton = new JButton("Export Results CSV");
      compareButton.addActionListener(e -> refresh());
      exportButton.addActionListener(e -> exportResults());

      JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
      top.add(new JLabel("Process scheduling - Policy A:"));
      top.add(policyA);
      top.add(new JLabel("Policy B:"));
      top.add(policyB);
      top.add(compareButton);
      top.add(exportButton);
      add(top, BorderLayout.NORTH);

      perProcessModel = new DefaultTableModel(pm.getResultHeaders(), 0);
      JScrollPane compareScroll = new JScrollPane(new JTable(compareModel));
      compareScroll.setBorder(BorderFactory.createTitledBorder("Policy comparison (same input)"));
      JScrollPane perScroll = new JScrollPane(new JTable(perProcessModel));
      perScroll.setBorder(BorderFactory.createTitledBorder("Per-process results - FCFS (ms)"));

      JPanel tables = new JPanel(new GridLayout(1, 2, 8, 8));
      tables.add(compareScroll);
      tables.add(perScroll);

      GanttPanel gantt = new GanttPanel(pm);
      gantt.setBorder(BorderFactory.createTitledBorder("Gantt chart"));

      JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tables, gantt);
      split.setResizeWeight(0.55);
      add(split, BorderLayout.CENTER);
   }

   // methods
   // gives the metric for a policy, or a note if that policy isnt built yet
   private String value(String policy, String metric){
      ProcessManager pm = dash.getProcessManager();
      if(pm.getProcesses().size() == 0)
         return "-";
      if(!policy.equals("FCFS"))
         return "milestone 2";
      return String.format("%.2f", pm.average(metric));
   }

   public void refresh(){
      ProcessManager pm = dash.getProcessManager();
      if(pm.getProcesses().size() > 0)
         pm.fcfsPreview();

      String a = (String) policyA.getSelectedItem();
      String b = (String) policyB.getSelectedItem();
      String[] metrics = {"waiting", "turnaround", "response"};

      compareModel.setRowCount(0);
      for(int i = 0; i < metrics.length; i++){
         String[] row = {"Average " + metrics[i] + " (ms)", value(a, metrics[i]), value(b, metrics[i])};
         compareModel.addRow(row);
      }

      perProcessModel.setRowCount(0);
      ArrayList<String[]> rows = pm.getResultRows();
      for(int i = 0; i < rows.size(); i++)
         perProcessModel.addRow(rows.get(i));

      repaint();
   }

   private void exportResults(){
      ProcessManager pm = dash.getProcessManager();
      if(pm.getProcesses().size() == 0){
         dash.error("Load processes first.");
         return;
      }
      new File("exports").mkdirs();
      String path = "exports/process_results_fcfs.csv";
      try {
         PrintWriter out = new PrintWriter(path);
         out.println(String.join(",", pm.getResultHeaders()));
         ArrayList<String[]> rows = pm.getResultRows();
         for(int i = 0; i < rows.size(); i++)
            out.println(String.join(",", rows.get(i)));
         out.close();
         dash.info("Saved " + path);
      } catch (FileNotFoundException e){
         dash.error("Could not save " + path);
      }
   }
}
