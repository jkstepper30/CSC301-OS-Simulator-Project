/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - Policy metric comparison chart
 */
package dashboard;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.util.ArrayList;
import java.util.HashMap;

public class MetricComparisonPanel extends JPanel {
   ArrayList<String[]> values = new ArrayList<String[]>();

   public MetricComparisonPanel(){
      setBackground(Color.WHITE);
      setPreferredSize(new Dimension(700, 250));
      getAccessibleContext().setAccessibleName("Policy comparison bars; numeric values appear in the metrics table");
   }

   public void setMetrics(HashMap<String, String> first, HashMap<String, String> second){
      values.clear();
      for(String key : first.keySet()){
         String lower = key.toLowerCase();
         if(lower.contains("average") || lower.contains("avg") || lower.contains("utilization") || lower.contains("throughput")){
            try {
               Double.parseDouble(first.get(key));
               Double.parseDouble(second.get(key));
               values.add(new String[]{key, first.get(key), second.get(key)});
            } catch(NumberFormatException exception){
               // Text metrics stay in the table.
            }
         }
      }
      setPreferredSize(new Dimension(700, Math.max(180, 50 + values.size() * 68)));
      revalidate();
      repaint();
   }

   public void paintComponent(Graphics graphics){
      super.paintComponent(graphics);
      WorkspaceTheme.smooth(graphics);
      graphics.setColor(WorkspaceTheme.secondary);
      graphics.drawString("A and B share a scale within each metric; different metrics have different units.", 12, 20);
      for(int i = 0; i < values.size(); i++){
         String[] row = values.get(i);
         int y = 44 + i * 68;
         double a = Math.max(0, Double.parseDouble(row[1]));
         double b = Math.max(0, Double.parseDouble(row[2]));
         double maximum = Math.max(1, Math.max(a, b));
         int available = Math.max(1, getWidth() - 150);
         graphics.setColor(WorkspaceTheme.text);
         graphics.drawString(row[0], 12, y);
         graphics.setColor(WorkspaceTheme.chart[0]);
         graphics.fillRoundRect(30, y + 4, (int) (a / maximum * available), 17, 4, 4);
         graphics.setColor(WorkspaceTheme.text);
         graphics.drawString("A " + row[1], 35, y + 17);
         graphics.setColor(WorkspaceTheme.chart[1]);
         graphics.fillRoundRect(30, y + 24, (int) (b / maximum * available), 17, 4, 4);
         graphics.setColor(WorkspaceTheme.text);
         graphics.drawString("B " + row[2], 35, y + 37);
      }
   }
}
