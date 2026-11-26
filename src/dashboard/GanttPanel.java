/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - Executed CPU chart
 */
package dashboard;

import managers.ProcessManager;
import model.GanttSlice;
import engine.SimTime;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.util.ArrayList;

public class GanttPanel extends JPanel {
   static final Color[] COLORS = WorkspaceTheme.chart;
   ProcessManager manager;
   ArrayList<GanttSlice> savedSlices = new ArrayList<GanttSlice>();
   ArrayList<String> processIds = new ArrayList<String>();

   public GanttPanel(ProcessManager manager){
      this.manager = manager;
      refresh();
      setPreferredSize(new Dimension(700, 155));
      setBackground(Color.WHITE);
      getAccessibleContext().setAccessibleName("Executed CPU Gantt chart; the Gantt intervals table provides all labels and times");
   }

   public void setManager(ProcessManager manager){
      this.manager = manager;
      refresh();
   }

   public void refresh(){
      savedSlices.clear();
      ArrayList<GanttSlice> source = manager.getGantt();
      for(int i = 0; i < source.size(); i++){
         GanttSlice slice = source.get(i);
         savedSlices.add(new GanttSlice(slice.getLabel(), slice.getStart(), slice.getEnd()));
      }
      processIds.clear();
      for(int i = 0; i < manager.getProcesses().size(); i++) processIds.add(manager.getProcesses().get(i).getPid());
      repaint();
   }

   public void paintComponent(Graphics graphics){
      super.paintComponent(graphics);
      WorkspaceTheme.smooth(graphics);
      graphics.setColor(WorkspaceTheme.text);
      graphics.setFont(WorkspaceTheme.title(13f));
      graphics.drawString("Executed CPU intervals (ms)", 15, 28);
      ArrayList<GanttSlice> slices = savedSlices;
      if(slices.size() == 0){
         graphics.drawString("Run or Step to produce execution intervals.", 15, 58);
         return;
      }
      int end = slices.get(slices.size() - 1).getEnd();
      if(end <= 0) return;
      double scale = Math.max(1, getWidth() - 45) / (double) end;
      graphics.setFont(WorkspaceTheme.font(Font.PLAIN, 11.5f));
      int lastTickX = -100;
      for(int i = 0; i < slices.size(); i++){
         GanttSlice slice = slices.get(i);
         int x = 15 + (int) (slice.getStart() * scale);
         int width = Math.max(1, (int) (slice.getLength() * scale));
         // Rounded bars separated by a white hairline instead of black outlines.
         graphics.setColor(colorFor(slice.getLabel()));
         graphics.fillRoundRect(x, 43, Math.max(1, width - 1), 38, 6, 6);
         graphics.setColor(WorkspaceTheme.text);
         if(graphics.getFontMetrics().stringWidth(slice.getLabel()) + 6 < width)
            graphics.drawString(slice.getLabel(), x + 4, 67);
         graphics.setColor(WorkspaceTheme.secondary);
         if(x - lastTickX >= 42){
            graphics.drawString(SimTime.format(slice.getStart()), x, 98);
            lastTickX = x;
         }
      }
      graphics.setColor(WorkspaceTheme.secondary);
      graphics.drawString(SimTime.format(end), Math.max(15, getWidth() - 40), 114);
      graphics.drawString("PID = running process; IDLE = no running process; CS = context switch.", 15, 135);
   }

   private Color colorFor(String label){
      if(label.equals("IDLE")) return new Color(240, 240, 240);
      if(label.equals("CS")) return new Color(204, 204, 204);
      for(int i = 0; i < processIds.size(); i++){
         if(processIds.get(i).equals(label)) return COLORS[i % COLORS.length];
      }
      return Color.LIGHT_GRAY;
   }
}
