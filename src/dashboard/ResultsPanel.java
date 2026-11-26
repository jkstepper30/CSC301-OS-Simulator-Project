/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - Live results and independent comparisons
 */
package dashboard;

import managers.ProcessManager;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.HashMap;

public class ResultsPanel extends JPanel {
   Dashboard dash;
   JComboBox<String> policyA;
   JComboBox<String> policyB;
   DefaultTableModel compareModel = tableModel(new String[]{"Metric", "Policy A", "Policy B"});
   MetricComparisonPanel comparisonChart = new MetricComparisonPanel();
   JLabel comparisonLabel = new JLabel("No comparison run yet.");
   JTabbedPane views = new JTabbedPane();
   ProcessResultsView currentView;
   JPanel comparisons = new JPanel(new GridLayout(1, 2, 8, 8));
   ProcessManager comparisonA;
   ProcessManager comparisonB;
   long comparedSeed;
   int comparedStop;
   String comparedScenario;

   public ResultsPanel(Dashboard dash){
      this.dash = dash;
      setLayout(new BorderLayout());
      ProcessManager manager = dash.getProcessManager();
      policyA = new JComboBox<String>(manager.getPolicies());
      policyB = new JComboBox<String>(manager.getPolicies());
      policyB.setSelectedIndex(3);
      JButton compareButton = new JButton("Run A/B Comparison");
      JButton exportButton = new JButton("Export Comparison");
      compareButton.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){ compare(); }
      });
      exportButton.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){ exportComparison(); }
      });
      JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
      top.add(new JLabel("Policy A:"));
      top.add(policyA);
      top.add(new JLabel("Policy B:"));
      top.add(policyB);
      top.add(compareButton);
      top.add(exportButton);
      add(top, BorderLayout.NORTH);
      currentView = new ProcessResultsView(manager);
      views.addTab("Current run", currentView);
      JPanel comparisonPanel = new JPanel(new BorderLayout());
      comparisonPanel.add(comparisonLabel, BorderLayout.NORTH);
      JTabbedPane summary = new JTabbedPane();
      summary.addTab("Metric values", new JScrollPane(new JTable(compareModel)));
      summary.addTab("Metric chart", new JScrollPane(comparisonChart));
      JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, summary, comparisons);
      split.setResizeWeight(0.3);
      summary.setMinimumSize(new Dimension(100, 100));
      comparisons.setMinimumSize(new Dimension(100, 250));
      // Leave room for both run charts and result tabs at startup.
      split.setDividerLocation(180);
      comparisonPanel.add(split, BorderLayout.CENTER);
      views.addTab("Independent A/B runs", comparisonPanel);
      add(views, BorderLayout.CENTER);
   }

   static DefaultTableModel tableModel(String[] headers){
      return new DefaultTableModel(headers, 0){
         public boolean isCellEditable(int row, int column){ return false; }
      };
   }

   static void fill(DefaultTableModel model, ArrayList<String[]> rows){
      model.setRowCount(0);
      for(int i = 0; i < rows.size(); i++) model.addRow(rows.get(i));
   }

   public void refresh(){
      currentView.refresh();
   }

   public void clearComparison(){
      comparisonA = null;
      comparisonB = null;
      compareModel.setRowCount(0);
      comparisonChart.setMetrics(new HashMap<String, String>(), new HashMap<String, String>());
      comparisons.removeAll();
      comparisons.revalidate();
      comparisons.repaint();
      comparisonLabel.setText("No comparison run yet. Runs use the same input, settings, seed and horizon.");
   }

   private void compare(){
      if(!dash.prepareEdit() || !dash.applyRunSettings()) return;
      if(dash.getProcessManager().getProcesses().size() == 0){
         dash.error("Load processes before comparing policies.");
         return;
      }
      final String a = (String) policyA.getSelectedItem();
      final String b = (String) policyB.getSelectedItem();
      final int stop = dash.getStopTime();
      final long seed = dash.getController().getSeed();
      final String scenario = dash.getController().getScenarioName();
      if(!dash.beginWork("Running independent A/B simulations...")) return;
      views.setSelectedIndex(1);
      comparisonLabel.setText("Running " + a + " and " + b + "...");
      SwingWorker<ProcessManager[], Void> worker = new SwingWorker<ProcessManager[], Void>(){
         protected ProcessManager[] doInBackground(){
            ProcessManager first = dash.getProcessManager().compare(a, stop, seed);
            ProcessManager second = dash.getProcessManager().compare(b, stop, seed);
            return new ProcessManager[]{first, second};
         }
         protected void done(){
            try {
               ProcessManager[] results = get();
               comparisonA = results[0];
               comparisonB = results[1];
               comparedSeed = seed;
               comparedStop = stop;
               comparedScenario = scenario;
               showComparison(a, b);
            } catch(Exception exception){
               comparisonLabel.setText("Comparison failed.");
               dash.error("Comparison failed: " + exception.getMessage());
            }
            dash.endWork();
         }
      };
      worker.execute();
   }

   private void showComparison(String a, String b){
      compareModel.setColumnIdentifiers(new String[]{"Metric", a, b});
      compareModel.setRowCount(0);
      HashMap<String, String> first = comparisonA.metrics();
      HashMap<String, String> second = comparisonB.metrics();
      comparisonChart.setMetrics(first, second);
      for(String key : first.keySet()) compareModel.addRow(new String[]{key, first.get(key), second.get(key)});
      comparisons.removeAll();
      ProcessResultsView left = new ProcessResultsView(comparisonA);
      ProcessResultsView right = new ProcessResultsView(comparisonB);
      left.setBorder(BorderFactory.createTitledBorder("A: " + a));
      right.setBorder(BorderFactory.createTitledBorder("B: " + b));
      comparisons.add(left);
      comparisons.add(right);
      comparisonLabel.setText("Same scenario: " + comparedScenario + "; seed " + comparedSeed + "; horizon "
         + engine.SimTime.format(comparedStop) + " ms. Current run is unchanged.");
      comparisons.revalidate();
      comparisons.repaint();
   }

   private void exportComparison(){
      if(!dash.prepareEdit()) return;
      if(comparisonA == null || comparisonB == null){
         dash.error("Run a comparison first.");
         return;
      }
      try {
         RunExports.writeProcess(comparisonA, comparedSeed, comparedStop, comparedScenario, "exports/comparison_A");
         RunExports.writeProcess(comparisonB, comparedSeed, comparedStop, comparedScenario, "exports/comparison_B");
         ArrayList<String[]> rows = new ArrayList<String[]>();
         for(int i = 0; i < compareModel.getRowCount(); i++){
            rows.add(new String[]{"" + compareModel.getValueAt(i, 0), "" + compareModel.getValueAt(i, 1), "" + compareModel.getValueAt(i, 2)});
         }
         RunExports.writeTable("exports/comparison.csv", new String[]{"metric", comparisonA.getConfigValue("policy"), comparisonB.getConfigValue("policy")}, rows);
         dash.info("Saved comparison.csv and both run folders under exports/.\nTo reload either processes.csv, copy it into data/scenarios first.");
      } catch(Exception exception){
         dash.error("Export failed: " + exception.getMessage());
      }
   }

   static class ProcessResultsView extends JPanel {
      ProcessManager manager;
      DefaultTableModel processes;
      DefaultTableModel intervals;
      DefaultTableModel states;
      DefaultTableModel metrics;
      GanttPanel gantt;
      StateTimelinePanel stateChart;

      ProcessResultsView(ProcessManager manager){
         this.manager = manager;
         setLayout(new BorderLayout());
         processes = tableModel(manager.getResultHeaders());
         intervals = tableModel(new String[]{"Label", "Start (ms)", "End (ms)", "Duration (ms)"});
         states = tableModel(manager.getStateHeaders());
         metrics = tableModel(new String[]{"Metric", "Value"});
         JTabbedPane tables = new JTabbedPane();
         tables.addTab("Per process", scroll(processes));
         tables.addTab("Gantt intervals", scroll(intervals));
         stateChart = new StateTimelinePanel(manager);
         tables.addTab("State chart", new JScrollPane(stateChart));
         tables.addTab("State transitions", scroll(states));
         tables.addTab("System metrics", scroll(metrics));
         gantt = new GanttPanel(manager);
         add(gantt, BorderLayout.NORTH);
         add(tables, BorderLayout.CENTER);
         refresh();
      }

      private JScrollPane scroll(DefaultTableModel model){
         JTable table = new JTable(model);
         table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
         for(int i = 0; i < model.getColumnCount(); i++) table.getColumnModel().getColumn(i).setPreferredWidth(125);
         return new JScrollPane(table);
      }

      void refresh(){
         setBorder(BorderFactory.createTitledBorder("Policy: " + manager.getConfigValue("policy") + " | " + manager.getStatus()));
         fill(processes, manager.getResultRows());
         fill(intervals, RunExports.ganttRows(manager));
         fill(states, manager.getStateRows());
         metrics.setRowCount(0);
         HashMap<String, String> values = manager.metrics();
         for(String key : values.keySet()) metrics.addRow(new String[]{key, values.get(key)});
         gantt.refresh();
         stateChart.refresh();
      }
   }
}
