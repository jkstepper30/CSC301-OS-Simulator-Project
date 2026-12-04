/*
Jonah Goodwine - Group 6
Dr. Walters Williams
CSC 301
Simulated Network Topology, Routes and Traffic
*/
package dashboard;

import managers.NetworkManager;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class TopologyPanel extends JPanel {
   private final NetworkManager manager;
   private final DefaultTableModel history;
   private final JComboBox<String> packet = new JComboBox<String>();
   private final Chart topology = new Chart(0), traffic = new Chart(1), timeline = new Chart(2);
   private ArrayList<String[]> trips = new ArrayList<String[]>(), links = new ArrayList<String[]>();

   public TopologyPanel(NetworkManager manager){
      super(new BorderLayout());
      this.manager = manager;
      history = ResultsPanel.tableModel(manager.getHistoryHeaders());
      JTabbedPane tabs = new JTabbedPane();
      JPanel route = new JPanel(new BorderLayout());
      JPanel choice = new JPanel(new FlowLayout(FlowLayout.LEFT));
      choice.add(new JLabel("Recorded packet route"));
      choice.add(packet);
      packet.addActionListener(new ActionListener(){
         public void actionPerformed(ActionEvent event){ topology.repaint(); }
      });
      route.add(choice,BorderLayout.NORTH);
      route.add(new JScrollPane(topology),BorderLayout.CENTER);
      route.add(new JLabel("Link labels show current state and utilization. The highlighted path shows where the selected packet traveled."),BorderLayout.SOUTH);
      tabs.addTab("Topology",route);
      tabs.addTab("Link use and drops",new JScrollPane(traffic));
      tabs.addTab("Packet timeline",new JScrollPane(timeline));
      JTable table = new JTable(history);
      table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
      tabs.addTab("Packets",new JScrollPane(table));
      add(tabs);
      refresh();
   }

   public void refresh(){
      trips = manager.getHistoryRows();
      links = manager.getTableRows();
      ResultsPanel.fill(history,trips);
      String selected = (String)packet.getSelectedItem();
      // Keep the selected route when stepping through a running fixture.
      boolean changed = packet.getItemCount() != trips.size();
      for(int i = 0; !changed && i < trips.size(); i++) changed = !trips.get(i)[0].equals(packet.getItemAt(i));
      if(changed){
         packet.removeAllItems();
         for(String[] t : trips) packet.addItem(t[0]);
         if(selected != null) packet.setSelectedItem(selected);
      }
      int nodes = manager.getNodes().length;
      topology.setPreferredSize(new Dimension(Math.max(420,nodes*45),Math.max(140,nodes*22)));
      traffic.setPreferredSize(new Dimension(450,Math.max(140,(links.size()+6)*20)));
      timeline.setPreferredSize(new Dimension(500,Math.max(140,trips.size()*22+40)));
      topology.revalidate();
      traffic.revalidate();
      timeline.revalidate();
      repaint();
   }

   private class Chart extends JPanel {
      private final int type;
      Chart(int type){ this.type = type; setBackground(Color.WHITE); }

      protected void paintComponent(Graphics g){
         super.paintComponent(g);
         WorkspaceTheme.smooth(g);
         if(type == 0) drawMap((Graphics2D)g);
         else if(type == 1) drawTraffic(g);
         else drawTimes(g);
      }

      private void drawMap(Graphics2D g){
         String[] nodes = manager.getNodes();
         String path = "";
         int selected = packet.getSelectedIndex();
         if(selected >= 0 && selected < trips.size()) path = trips.get(selected)[14];
         ArrayList<String> route = new ArrayList<String>(Arrays.asList(path.split(">")));
         HashMap<String,Point> point = new HashMap<String,Point>();
         int cx = getWidth()/2, cy = getHeight()/2;
         for(int i = 0; i < nodes.length; i++){
            double angle = Math.PI*2*i/nodes.length;
            point.put(nodes[i],new Point(cx+(int)((cx-54)*Math.cos(angle)),cy+(int)((cy-22)*Math.sin(angle))));
         }
         for(String[] l : links){
            Point a = point.get(l[1]), b = point.get(l[2]);
            boolean selectedLink = route.contains(l[0]);
            g.setColor(l[6].equals("DOWN") ? new Color(196,43,28) : WorkspaceTheme.strokeStrong);
            if(selectedLink) g.setColor(WorkspaceTheme.accent);
            g.setStroke(new BasicStroke(selectedLink ? 3 : 1));
            g.drawLine(a.x,a.y,b.x,b.y);
            String label = l[0]+" "+l[6]+" | 1 hop | "+l[9]+"%";
            int x = (a.x+b.x-g.getFontMetrics().stringWidth(label))/2;
            int y = (a.y+b.y)/2;
            g.setColor(Color.WHITE);
            g.fillRect(x-2,y-11,g.getFontMetrics().stringWidth(label)+4,14);
            g.setColor(WorkspaceTheme.secondary);
            g.drawString(label,x,y);
         }
         for(String node : nodes){
            Point p = point.get(node);
            g.setColor(new Color(0,120,212));
            g.fillOval(p.x-13,p.y-13,26,26);
            g.setColor(Color.WHITE);
            g.drawString(node,p.x-g.getFontMetrics().stringWidth(node)/2,p.y+4);
         }
      }

      private void drawTraffic(Graphics g){
         int width = Math.max(20,getWidth()-190), y = 20;
         g.setColor(WorkspaceTheme.secondary);
         g.drawString("Link utilization (% of elapsed time)",10,y);
         for(String[] l : links){
            y += 20;
            g.setColor(WorkspaceTheme.secondary);
            g.drawString(l[0],12,y);
            g.setColor(new Color(0,120,212));
            g.fillRect(112,y-11,(int)(Double.parseDouble(l[9])*width/100),12);
            g.setColor(WorkspaceTheme.secondary);
            g.drawString(l[9]+"%",118+width,y);
         }
         y += 26;
         g.drawString("Packet drops (count)",10,y);
         LinkedHashMap<String,Integer> drops = new LinkedHashMap<String,Integer>();
         int peak = 1;
         for(String[] t : trips){
            if(t[11].equals("DROPPED")){
               int count = drops.getOrDefault(t[13],0)+1;
               drops.put(t[13],count);
               peak = Math.max(peak,count);
            }
         }
         if(drops.isEmpty()) g.drawString("No drops",12,y+20);
         for(String cause : drops.keySet()){
            y += 20;
            g.setColor(WorkspaceTheme.secondary);
            g.drawString(cause,12,y);
            g.setColor(new Color(196,43,28));
            g.fillRect(112,y-11,drops.get(cause)*width/peak,12);
            g.setColor(WorkspaceTheme.secondary);
            g.drawString(""+drops.get(cause),118+width,y);
         }
      }

      private void drawTimes(Graphics g){
         if(trips.isEmpty()){ g.drawString("Run or step to see packet lifetimes.",12,24); return; }
         double max = 0.1;
         for(String[] t : trips) max = Math.max(max,Double.parseDouble(t[6])+Double.parseDouble(t[10]));
         int left = 65, width = Math.max(10,getWidth()-left-180), y = 42;
         g.drawString("Creation to latest event    0 to "+max+" ms",10,20);
         for(String[] t : trips){
            int x = left+(int)(Double.parseDouble(t[6])*width/max);
            g.setColor(WorkspaceTheme.secondary);
            g.drawString(t[0],10,y);
            g.setColor(t[11].equals("DROPPED") ? new Color(196,43,28) : new Color(0,120,212));
            g.fillRect(x,y-9,Math.max(2,(int)(Double.parseDouble(t[10])*width/max)),10);
            g.setColor(WorkspaceTheme.secondary);
            g.drawString(t[11]+" "+t[12],left+width+7,y);
            y += 22;
         }
      }
   }
}
