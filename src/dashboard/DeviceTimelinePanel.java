/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Device Requests, Queues and Disk Movement
*/
package dashboard;

import managers.DeviceManager;
import java.awt.*;
import java.util.ArrayList;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class DeviceTimelinePanel extends JPanel {
   private final DeviceManager manager;
   private final DefaultTableModel history;
   private final DefaultTableModel queues;
   private final Plot timeline = new Plot(false);
   private final Plot head = new Plot(true);
   private ArrayList<String[]> rows = new ArrayList<String[]>();

   public DeviceTimelinePanel(DeviceManager manager){
      super(new BorderLayout());
      this.manager = manager;
      history = ResultsPanel.tableModel(manager.getHistoryHeaders());
      queues = ResultsPanel.tableModel(new String[]{"Device","Status","Active request","Waiting requests (arrival order)"});
      JTabbedPane tabs = new JTabbedPane();
      tabs.addTab("Request timeline", new JScrollPane(timeline));
      tabs.addTab("Disk movement", new JScrollPane(head));
      tabs.addTab("Device queues", new JScrollPane(new JTable(queues)));
      JTable table = new JTable(history);
      table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
      tabs.addTab("Requests",new JScrollPane(table));
      add(tabs);
      refresh();
   }

   public void refresh(){
      rows = manager.getHistoryRows();
      ResultsPanel.fill(history,rows);
      ArrayList<String[]> state = manager.getTableRows();
      queues.setRowCount(0);
      for(String[] d : state){
         ArrayList<String> waiting = new ArrayList<String>();
         for(String[] r : rows) if(r[2].equals(d[0]) && r[8].equals("QUEUED")) waiting.add(r[0]);
         queues.addRow(new String[]{d[0],d[2],d[3],String.join(", ",waiting)});
      }
      timeline.setPreferredSize(new Dimension(560,Math.max(130,rows.size()*22+50)));
      int diskRows = 0;
      for(String[] r : rows) if(r[8].equals("COMPLETED") && !r[10].equals("-")) diskRows++;
      head.setPreferredSize(new Dimension(560,Math.max(145,diskRows*20+65)));
      timeline.revalidate();
      head.revalidate();
      repaint();
   }

   private static double time(String text){ return text.equals("-") ? 0 : Double.parseDouble(text); }
   private class Plot extends JPanel {
      private final boolean disk;
      Plot(boolean disk){ this.disk = disk; setBackground(Color.WHITE); }

      protected void paintComponent(Graphics g){
         super.paintComponent(g);
         WorkspaceTheme.smooth(g);
         if(rows.isEmpty()){ g.drawString("Load device requests and run or step the clock.",12,24); return; }
         if(disk) drawDisk(g);
         else drawTimeline(g);
      }

      private void drawTimeline(Graphics g){
         double max = 0.1;
         for(String[] r : rows) max = Math.max(max,time(r[3])+time(r[6])+time(r[7]));
         int left = 125, width = Math.max(10,getWidth()-left-95);
         g.drawString("Waiting (gray) and service (blue)    0 to "+max+" ms",12,18);
         int y = 38;
         for(String[] r : rows){
            double arrival = time(r[3]);
            int x = left+(int)(arrival/max*width);
            int start = left+(int)((arrival+time(r[6]))/max*width);
            int end = left+(int)((arrival+time(r[6])+time(r[7]))/max*width);
            g.setColor(WorkspaceTheme.secondary);
            g.drawString(r[0]+" / "+r[2],8,y+5);
            g.setColor(new Color(204,204,204));
            g.fillRect(x,y-6,Math.max(1,start-x),12);
            g.setColor(new Color(0,120,212));
            if(!r[4].equals("-")) g.fillRect(start,y-6,Math.max(1,end-start),12);
            g.setColor(WorkspaceTheme.secondary);
            g.drawString(r[8],left+width+6,y+5);
            y += 22;
         }
      }

      // The horizontal axis is cylinder number. Each path occupies its own row.
      private void drawDisk(Graphics g){
         int left = 100, width = Math.max(10,getWidth()-left-45);
         g.setColor(WorkspaceTheme.secondary);
         g.drawString("Completed head paths in service order",10,18);
         g.drawString("0",left,36);
         g.drawString("199",left+width-8,36);
         ArrayList<String[]> served = new ArrayList<String[]>();
         for(String[] r : rows){
            if(r[8].equals("COMPLETED") && !r[10].equals("-")){
               int pos = served.size();
               while(pos > 0 && time(served.get(pos-1)[5]) > time(r[5])) pos--;
               served.add(pos,r);
            }
         }
         int y = 53;
         for(String[] r : served){
            int start = left+Integer.parseInt(r[10])*width/199;
            int end = left+Integer.parseInt(r[11])*width/199;
            int turn = Integer.parseInt(r[12]);
            g.setColor(WorkspaceTheme.secondary);
            g.drawString(r[2]+" "+r[0],7,y+3);
            g.setColor(new Color(0,120,212));
            if(turn >= 0){
               int via = left+turn*width/199;
               g.drawLine(start,y-4,via,y-4);
               g.drawLine(via,y-4,via,y+3);
               g.drawLine(via,y+3,end,y+3);
            } else g.drawLine(start,y+3,end,y+3);
            g.fillOval(end-3,y,7,7);
            y += 20;
         }
         if(served.isEmpty()) g.drawString("No completed disk requests yet.",10,60);
      }
   }
}
