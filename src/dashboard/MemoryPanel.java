/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Milestone 3 Memory Frames History and Comparisons
*/
package dashboard;

import managers.MemoryManager;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.HashMap;

public class MemoryPanel extends JPanel {
   private Dashboard dash;
   private MemoryManager manager;
   private DefaultTableModel frames;
   private DefaultTableModel pages;
   private DefaultTableModel history;
   private DefaultTableModel comparison = ResultsPanel.tableModel(new String[]{"Metric", "FIFO", "LRU", "Optimal"});
   private HistoryView timeline = new HistoryView();
   private ComparisonView chart = new ComparisonView();
   private MemoryManager[] compared;
   private JLabel comparisonStatus = new JLabel("Compare a loaded trace; process mode has no fixed future trace.");
   private String fingerprint = "";

   public MemoryPanel(Dashboard dash){
      this.dash = dash;
      manager = dash.getMemoryManager();
      setLayout(new BorderLayout());
      frames = ResultsPanel.tableModel(manager.getFrameHeaders());
      pages = ResultsPanel.tableModel(manager.getPageTableHeaders());
      history = ResultsPanel.tableModel(manager.getHistoryHeaders());
      JTabbedPane views = new JTabbedPane();
      views.addTab("Frames", table(frames));
      views.addTab("Frames over time", new JScrollPane(timeline));
      views.addTab("Page table", table(pages));
      views.addTab("Access history", table(history));
      views.addTab("Compare trace", comparisonPanel());
      add(views, BorderLayout.CENTER);
      JButton export = new JButton("Export memory results");
      export.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){
            if(!dash.prepareEdit()) return;
            try {
               RunExports.writeMemory(manager, "exports/memory");
               dash.info("Saved memory history, frames, page table, metrics, trace, settings and events in exports/memory.");
            } catch(Exception exception){ dash.error(exception.getMessage()); }
         }
      });
      add(export, BorderLayout.SOUTH);
   }

   private JScrollPane table(DefaultTableModel model){
      JTable table = new JTable(model);
      table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
      for(int i = 0; i < model.getColumnCount(); i++) table.getColumnModel().getColumn(i).setPreferredWidth(125);
      return new JScrollPane(table);
   }

   private JPanel comparisonPanel(){
      JPanel panel = new JPanel(new BorderLayout());
      JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
      JButton run = new JButton("Compare FIFO LRU Optimal");
      JButton export = new JButton("Export comparison");
      run.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){ compare(); }
      });
      export.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){ exportComparison(); }
      });
      buttons.add(run);
      buttons.add(export);
      buttons.add(comparisonStatus);
      JTabbedPane results = new JTabbedPane();
      results.addTab("Metrics", table(comparison));
      results.addTab("Fault chart", chart);
      panel.add(buttons, BorderLayout.NORTH);
      panel.add(results, BorderLayout.CENTER);
      return panel;
   }

   private String inputFingerprint(){
      String text = manager.getTableRows().size() + ":" + dash.getStopTime() + ":" + dash.getController().getSeed();
      String[] keys = manager.getConfigKeys();
      for(int i = 0; i < keys.length; i++) text += ":" + manager.getConfigValue(keys[i]);
      ArrayList<String[]> input = manager.getTableRows();
      for(int i = 0; i < input.size(); i++) text += String.join("|", input.get(i));
      return text;
   }

   private void compare(){
      if(!dash.prepareEdit() || !dash.applyRunSettings()) return;
      if(!manager.getConfigValue("mode").equals("trace") || manager.getReferences().isEmpty()){
         dash.error("Load a memory trace and set mode to trace before comparing policies.");
         return;
      }
      final int stop = dash.getStopTime();
      final long seed = dash.getController().getSeed();
      if(!dash.beginWork("Comparing memory policies on independent copies...")) return;
      SwingWorker<MemoryManager[], Void> worker = new SwingWorker<MemoryManager[], Void>(){
         protected MemoryManager[] doInBackground(){
            return new MemoryManager[]{manager.compare("FIFO", stop, seed), manager.compare("LRU", stop, seed), manager.compare("Optimal", stop, seed)};
         }
         protected void done(){
            try {
               compared = get();
               comparison.setRowCount(0);
               HashMap<String, String> first = compared[0].metrics();
               for(String key : first.keySet()){
                  comparison.addRow(new String[]{key, first.get(key), compared[1].metrics().get(key), compared[2].metrics().get(key)});
               }
               fingerprint = inputFingerprint();
               boolean complete = true;
               for(int i = 0; i < compared.length; i++){
                  if(compared[i].getHistoryRows().size() != manager.getReferences().size()) complete = false;
               }
               if(complete) comparisonStatus.setText("Complete trace; same settings/seed/horizon. Live run unchanged.");
               else comparisonStatus.setText("PARTIAL: increase stop time to finish every policy on the full trace.");
               chart.repaint();
            } catch(Exception exception){ dash.error("Memory comparison failed: " + exception.getMessage()); }
            dash.endWork();
         }
      };
      worker.execute();
   }

   private void exportComparison(){
      if(!dash.prepareEdit()) return;
      if(compared == null || !fingerprint.equals(inputFingerprint())){
         dash.error("Run the comparison again after changing input/settings.");
         return;
      }
      try {
         String[] policies = {"FIFO", "LRU", "Optimal"};
         for(int i = 0; i < policies.length; i++) RunExports.writeMemory(compared[i], "exports/memory_" + policies[i]);
         ArrayList<String[]> rows = new ArrayList<String[]>();
         for(int i = 0; i < comparison.getRowCount(); i++){
            rows.add(new String[]{"" + comparison.getValueAt(i, 0), "" + comparison.getValueAt(i, 1),
               "" + comparison.getValueAt(i, 2), "" + comparison.getValueAt(i, 3)});
         }
         RunExports.writeTable("exports/memory_comparison.csv", new String[]{"Metric", "FIFO", "LRU", "Optimal"}, rows);
         dash.info("Saved memory_comparison.csv and each policy's full run evidence under exports/.");
      } catch(Exception exception){ dash.error(exception.getMessage()); }
   }

   public void refresh(){
      ResultsPanel.fill(frames, manager.getFrameRows());
      ResultsPanel.fill(pages, manager.getPageTableRows());
      ResultsPanel.fill(history, manager.getHistoryRows());
      timeline.rows = manager.getHistoryRows();
      int count = timeline.rows.size();
      timeline.setPreferredSize(new Dimension(Math.max(700, 100 + count * 75), 140 + manager.getFrameRows().size() * 26));
      timeline.revalidate();
      timeline.repaint();
      if(compared != null && !fingerprint.equals(inputFingerprint())){
         compared = null;
         comparison.setRowCount(0);
         comparisonStatus.setText("Input/settings changed; compare again.");
         chart.repaint();
      }
   }

   private static class HistoryView extends JPanel {
      ArrayList<String[]> rows = new ArrayList<String[]>();

      HistoryView(){ setBackground(Color.WHITE); }

      public void paintComponent(Graphics graphics){
         super.paintComponent(graphics);
         WorkspaceTheme.smooth(graphics);
         graphics.setColor(WorkspaceTheme.text);
         graphics.drawString("Frames after each completed access; HIT / FAULT and evicted page are labelled.", 10, 20);
         graphics.drawString("Reference", 8, 48);
         graphics.drawString("Result", 8, 70);
         graphics.drawString("Evicted", 8, 92);
         graphics.drawString("Done ms", 8, 114);
         for(int i = 0; i < rows.size(); i++){
            int x = 90 + i * 75;
            if(x + 75 < graphics.getClipBounds().x || x > graphics.getClipBounds().getMaxX()) continue;
            String[] row = rows.get(i);
            graphics.setColor(WorkspaceTheme.text);
            graphics.drawString("#" + row[0] + " p" + row[3], x, 48);
            graphics.drawString(row[7], x, 70);
            graphics.drawString(row[9], x, 92);
            graphics.drawString(row[6], x, 114);
            String[] state = row[13].split("\\|");
            for(int j = 0; j < state.length; j++){
               int y = 125 + j * 26;
               // Each frame is a small Fluent card: light blue fill with a soft outline.
               graphics.setColor(WorkspaceTheme.hover);
               graphics.fillRoundRect(x, y, 68, 23, 6, 6);
               graphics.setColor(new Color(173, 214, 255));
               graphics.drawRoundRect(x, y, 68, 23, 6, 6);
               graphics.setColor(WorkspaceTheme.text);
               graphics.drawString("F" + j + ": " + state[j], x + 3, y + 16);
            }
         }
      }
   }

   private class ComparisonView extends JPanel {
      ComparisonView(){ setBackground(Color.WHITE); }

      public void paintComponent(Graphics graphics){
         super.paintComponent(graphics);
         WorkspaceTheme.smooth(graphics);
         graphics.setColor(WorkspaceTheme.text);
         graphics.drawString("Page faults on the same trace (lower is better). All values remain in the metrics table.", 12, 24);
         if(compared == null) return;
         int maximum = 1;
         for(int i = 0; i < compared.length; i++) maximum = Math.max(maximum, Integer.parseInt(compared[i].metrics().get("faults (count)")));
         for(int i = 0; i < compared.length; i++){
            int faults = Integer.parseInt(compared[i].metrics().get("faults (count)"));
            int y = 48 + i * 45;
            graphics.setColor(WorkspaceTheme.chart[0]);
            graphics.fillRoundRect(100, y, faults * Math.max(1, getWidth() - 160) / maximum, 25, 6, 6);
            graphics.setColor(WorkspaceTheme.text);
            graphics.drawString(compared[i].getConfigValue("policy"), 12, y + 18);
            graphics.drawString("" + faults, 105, y + 18);
         }
      }
   }
}
