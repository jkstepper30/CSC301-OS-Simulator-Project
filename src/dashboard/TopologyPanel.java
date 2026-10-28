/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - Planned network topology
 */
package dashboard;

import managers.NetworkManager;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;

// draws the demo network: 3 nodes in a triangle with the link cost on each line
public class TopologyPanel extends JPanel {

   // instance variables
   NetworkManager nm;

   public TopologyPanel(NetworkManager nm){
      this.nm = nm;
      setBackground(Color.WHITE);
   }

   // methods
   // where to draw each node, based on the panel size
   private int nodeX(String node){
      if(node.equals("A")) return getWidth() / 4;
      if(node.equals("B")) return getWidth() / 2;
      return getWidth() * 3 / 4;
   }

   private int nodeY(String node){
      if(node.equals("B")) return 70;
      return getHeight() - 50;
   }

   public void paintComponent(Graphics g){
      super.paintComponent(g);
      String[][] links = nm.getLinks();

      g.setFont(new Font("SansSerif", Font.BOLD, 12));
      g.setColor(Color.BLACK);
      g.drawString("Network topology (DEMO data - real topology in milestone 4)", 10, 33);

      // links first so the nodes draw on top
      for(int i = 0; i < links.length; i++){
         int x1 = nodeX(links[i][0]);
         int y1 = nodeY(links[i][0]);
         int x2 = nodeX(links[i][1]);
         int y2 = nodeY(links[i][1]);

         g.setColor(Color.DARK_GRAY);
         g.drawLine(x1, y1, x2, y2);
         g.setColor(Color.BLACK);
         g.drawString("cost " + links[i][2] + ", " + links[i][3] + " Mbps, " + links[i][4], (x1 + x2) / 2 - 40, (y1 + y2) / 2 - 5);
      }

      String[] nodes = {"A", "B", "C"};
      for(int i = 0; i < nodes.length; i++){
         int x = nodeX(nodes[i]);
         int y = nodeY(nodes[i]);
         g.setColor(new Color(86, 132, 207));
         g.fillOval(x - 18, y - 18, 36, 36);
         g.setColor(Color.WHITE);
         g.drawString(nodes[i], x - 4, y + 5);
      }
   }
}
