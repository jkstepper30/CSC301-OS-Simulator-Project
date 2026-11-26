/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Parallel Computing Workspace
*/
package dashboard;

import engine.SimTime;
import managers.ParallelManager;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;

public class ParallelPanel extends JPanel {
   private final Dashboard dash;
   private final ParallelManager manager;
   private final JButton compare = new JButton("Compare 1, 2 and 4 cores");
   private final JButton export = new JButton("Export parallel results");
   private final JLabel operation = new JLabel();
   private final JTabbedPane tabs = new JTabbedPane();
   private final DefaultTableModel timeline, comparison;
   private final Chart gantt, graph, load, speed;
   private ArrayList<String[]> comparisons = new ArrayList<String[]>();
   private String comparedInput = "", comparedSettings = "";

   public ParallelPanel(ParallelManager value){
      this(null, value);
   }

   public ParallelPanel(Dashboard dashboard, ParallelManager value){
      dash = dashboard;
      manager = value;
      setLayout(new BorderLayout());
      gantt = new Chart("Gantt");
      graph = new Chart("Dependencies");
      load = new Chart("Core load");
      speed = new Chart("Speedup");
      timeline = ResultsPanel.tableModel(manager.getHistoryHeaders());
      comparison = ResultsPanel.tableModel(manager.comparisonHeaders());
      tabs.addTab("Core Gantt", new JScrollPane(gantt));
      tabs.addTab("Task dependencies", new JScrollPane(graph));
      tabs.addTab("Core load and utilization", new JScrollPane(load));
      tabs.addTab("Synchronization timeline", table(timeline));
      JSplitPane results = new JSplitPane(JSplitPane.VERTICAL_SPLIT, table(comparison), new JScrollPane(speed));
      results.setResizeWeight(0.45);
      results.setDividerLocation(120);
      tabs.addTab("Compare", results);
      add(tabs, BorderLayout.CENTER);
      JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
      compare.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){
            if(ready()) startWork(null);
         }
      });
      controls.add(compare);
      export.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){ save(); }
      });
      controls.add(export);
      controls.add(operation);
      add(controls, BorderLayout.NORTH);
   }

   private boolean ready(){
      if(!compare.isEnabled()) return false;
      if(dash != null && !dash.prepareEdit()) return false;
      if(!manager.isLoaded()){
         operation.setText("Load a parallel task CSV before comparing or exporting.");
         return false;
      }
      return true;
   }

   private String settings(){
      StringBuilder text = new StringBuilder();
      for(String key : manager.getConfigKeys()) text.append(manager.getConfigValue(key)).append('|');
      return text.toString();
   }

   private JScrollPane table(DefaultTableModel model){
      JTable view = new JTable(model);
      view.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
      for(int i = 0; i < view.getColumnCount(); i++) view.getColumnModel().getColumn(i).setPreferredWidth(105);
      if(model == timeline) view.getColumnModel().getColumn(3).setPreferredWidth(450);
      return new JScrollPane(view);
   }

   private void save(){
      if(!ready()) return;
      JFileChooser chooser = new JFileChooser(new File("."));
      chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
      if(chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
      startWork(chooser.getSelectedFile());
   }

   private void startWork(final File destination){
      final String message = destination == null ? "Comparing parallel policies..." : "Exporting parallel results...";
      if(dash != null && !dash.beginWork(message)) return;
      compare.setEnabled(false);
      export.setEnabled(false);
      operation.setText(message);
      if(destination == null) tabs.setSelectedIndex(4);
      SwingWorker<ArrayList<String[]>,Void> worker = new SwingWorker<ArrayList<String[]>,Void>(){
         protected ArrayList<String[]> doInBackground() throws Exception {
            ArrayList<String[]> rows = manager.compare();
            if(destination != null) writeResults(destination.getPath(),rows);
            return rows;
         }
         protected void done(){
            String failure = "";
            try {
               comparisons = get();
               comparedInput = manager.getInputSource();
               comparedSettings = settings();
               ResultsPanel.fill(comparison, comparisons);
               speed.repaint();
               if(destination == null) operation.setText("Comparison complete.");
               else operation.setText("Saved in " + destination.getPath());
            } catch(Exception ex){
               Throwable cause = ex.getCause();
               if(cause == null) cause = ex;
               failure = "Parallel operation failed: " + cause;
               operation.setText(failure);
            } finally {
               finishWork();
            }
            if(!failure.isEmpty() && dash != null) dash.error(failure);
         }
      };
      try {
         worker.execute();
      } catch(RuntimeException ex){
         finishWork();
         operation.setText("Could not start worker: " + ex);
         if(dash != null) dash.error(operation.getText());
      }
   }

   private void finishWork(){
      compare.setEnabled(true);
      export.setEnabled(true);
      if(dash != null) dash.endWork();
   }

   private void writeResults(String dir, ArrayList<String[]> rows) throws java.io.IOException {
      RunExports.writeTable(dir + "/parallel_tasks.csv",manager.getTableHeaders(),manager.getTableRows());
      RunExports.writeTable(dir + "/parallel_events.csv",manager.getHistoryHeaders(),manager.getHistoryRows());
      ArrayList<String[]> intervals = new ArrayList<String[]>();
      for(String[] s : manager.getGanttRows()){
         intervals.add(new String[]{s[0],s[1],s[2],SimTime.format(Integer.parseInt(s[3])),SimTime.format(Integer.parseInt(s[4]))});
      }
      RunExports.writeTable(dir + "/parallel_gantt.csv",new String[]{"core","task","activity","start_ms","end_ms"},intervals);
      RunExports.writeTable(dir + "/parallel_comparison.csv",manager.comparisonHeaders(),rows);
   }

   public void refresh(){
      ResultsPanel.fill(timeline, manager.getHistoryRows());
      if(!comparedInput.equals(manager.getInputSource()) || !comparedSettings.equals(settings())){
         comparisons.clear();
         comparison.setRowCount(0);
      }
      graph.setPreferredSize(new Dimension(450,Math.max(150,34 * manager.getTableRows().size() + 28)));
      graph.revalidate();
      repaint();
   }

   private class Chart extends JPanel {
      String kind;
      // Windows 11 system blue, success green and a dark amber that keeps white labels readable.
      Color blue = new Color(0,120,212), green = new Color(16,124,16), gold = new Color(183,104,0);
      Chart(String type){
         kind = type;
         setBackground(Color.WHITE);
         setPreferredSize(new Dimension(450,175));
      }
      protected void paintComponent(Graphics graphics){
         super.paintComponent(graphics);
         Graphics2D g = WorkspaceTheme.smooth(graphics.create());
         g.setColor(WorkspaceTheme.secondary);
         if(kind.equals("Gantt")) drawGantt(g);
         else if(kind.equals("Core load")) drawLoad(g);
         else if(kind.equals("Dependencies")) drawGraph(g);
         else drawSpeed(g);
         g.dispose();
      }

      void drawGantt(Graphics2D g){
         int end = manager.getEndTicks(), left = 60, width = Math.max(120,getWidth() - left - 22);
         g.drawString("Shared clock (ms)     Blue = task CPU     Amber = overhead     White = idle", 10, 17);
         if(end == 0){ g.drawString("Run or step the task workload.", 10, 46); return; }
         for(int c = 0; c < manager.getCoreCount(); c++){
            int y = 32 + c * 27;
            g.drawString("Core " + c, 8, y + 13);
            g.setColor(WorkspaceTheme.stroke);
            g.drawRoundRect(left,y,width,19,6,6);
            g.setColor(WorkspaceTheme.secondary);
         }
         for(String[] s : manager.getGanttRows()){
            int y = 33 + Integer.parseInt(s[0]) * 27;
            int x = left + (int)((long)Integer.parseInt(s[3]) * width / end);
            int right = left + (int)((long)Integer.parseInt(s[4]) * width / end);
            g.setColor(s[2].equals("CPU") ? blue : gold);
            g.fillRect(x + 1,y,Math.max(1,right - x - 1),18);
            g.setColor(Color.WHITE);
            if(right - x > g.getFontMetrics().stringWidth(s[1]) + 5) g.drawString(s[1],x + 3,y + 14);
         }
         g.setColor(WorkspaceTheme.secondary);
         int y = 50 + 27 * manager.getCoreCount();
         g.drawString("0",left,y);
         String last = SimTime.format(end) + " ms";
         g.drawString(last,left + width - g.getFontMetrics().stringWidth(last),y);
      }

      void drawLoad(Graphics2D g){
         int end = manager.getElapsedTicks(), width = Math.max(80,getWidth() - 210);
         g.drawString("Useful core time (blue), scheduler/synchronization time (amber), and idle capacity",8,17);
         for(int c = 0; c < manager.getCoreCount(); c++){
            int y = 35 + c * 27, useful = manager.usefulTicks(c), other = manager.overheadTicks(c);
            g.setColor(WorkspaceTheme.secondary);
            g.drawString("Core " + c,8,y + 14);
            int a = end == 0 ? 0 : (int)((long)useful * width / end);
            int b = end == 0 ? 0 : (int)((long)other * width / end);
            g.setColor(WorkspaceTheme.stroke);
            g.drawRoundRect(62,y,width,18,6,6);
            g.setColor(blue); g.fillRect(63,y+1,a,16);
            g.setColor(gold); g.fillRect(63+a,y+1,b,16);
            g.setColor(WorkspaceTheme.secondary);
            String pct = String.format(Locale.ROOT,"%.1f%%",end == 0 ? 0.0 : 100.0 * useful / end);
            g.drawString(SimTime.format(useful) + " ms useful (" + pct + ")",width + 70,y + 14);
         }
      }

      void drawGraph(Graphics2D g){
         ArrayList<String[]> rows = manager.getTableRows();
         if(rows.isEmpty()){ g.drawString("Load a parallel task CSV.",10,25); return; }
         HashMap<String,Integer> level = new HashMap<String,Integer>();
         int max = 0;
         for(int pass = 0; pass < rows.size(); pass++){
            boolean changed = false;
            for(String[] r : rows){
               if(level.containsKey(r[0])) continue;
               int depth = 0;
               boolean known = true;
               if(!r[6].isEmpty()){
                  for(String id : r[6].split(" ")){
                     if(!level.containsKey(id)){ known = false; break; }
                     depth = Math.max(depth,level.get(id) + 1);
                  }
               }
               if(known){ level.put(r[0],depth); max = Math.max(max,depth); changed = true; }
            }
            if(!changed) break;
         }
         int gap = Math.max(140,(getWidth() - 130) / Math.max(1,max));
         int width = Math.max(450,100 + gap * max);
         if(getPreferredSize().width != width){ setPreferredSize(new Dimension(width,getPreferredSize().height)); revalidate(); }
         HashMap<String,Point> points = new HashMap<String,Point>();
         for(int i = 0; i < rows.size(); i++){
            String id = rows.get(i)[0];
            points.put(id,new Point(10 + gap * level.get(id),10 + i * 34));
         }
         for(String[] r : rows){
            Point p = points.get(r[0]);
            if(!r[6].isEmpty()) for(String dep : r[6].split(" ")){
               Point q = points.get(dep);
               g.setColor(WorkspaceTheme.strokeStrong);
               g.drawLine(q.x + 85,q.y + 11,p.x,p.y + 11);
               g.fillPolygon(new int[]{p.x,p.x-6,p.x-6},new int[]{p.y+11,p.y+7,p.y+15},3);
            }
         }
         for(String[] r : rows){
            Point p = points.get(r[0]);
            g.setColor(r[7].equals("DONE") ? green : blue);
            g.fillRoundRect(p.x,p.y,85,23,6,6);
            g.setColor(Color.WHITE);
            String id = r[0].length() > 11 ? r[0].substring(0,10) + "…" : r[0];
            g.drawString(id,p.x+5,p.y+16);
         }
      }

      void drawSpeed(Graphics2D g){
         g.drawString("Blue = speedup (×), green = efficiency (fraction of ideal)",8,17);
         if(comparisons.isEmpty()){ g.drawString("Select Compare to replay the same DAG at each core count.",8,42); return; }
         double peak = 1;
         for(String[] row : comparisons) if(!row[4].equals("-")) peak = Math.max(peak,Double.parseDouble(row[4]));
         int w = Math.max(50,getWidth() - 230);
         for(int i = 0; i < comparisons.size(); i++){
            String[] r = comparisons.get(i);
            if(r[4].equals("-")) continue;
            int y = 30 + 23 * i;
            g.setColor(WorkspaceTheme.secondary); g.drawString(r[0] + " / " + r[1],8,y + 12);
            g.setColor(blue); g.fillRect(140,y,(int)(w * Double.parseDouble(r[4]) / peak),7);
            g.setColor(green); g.fillRect(140,y+9,(int)(w * Double.parseDouble(r[5]) / peak),6);
            g.setColor(WorkspaceTheme.secondary); g.drawString(r[4] + " / " + r[5],148 + w,y + 12);
         }
      }
   }
}
