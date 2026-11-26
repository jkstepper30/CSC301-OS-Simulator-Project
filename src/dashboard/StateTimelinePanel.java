/*
 * Jonah Goodwine - Group 6
 * Dr. Walters Williams
 * CSC 301
 * Milestone 2 - Process state chart
 */
package dashboard;

import engine.SimTime;
import managers.ProcessManager;
import model.GanttSlice;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.util.ArrayList;

public class StateTimelinePanel extends JPanel {
   ProcessManager manager;
   ArrayList<String> processIds = new ArrayList<String>();
   ArrayList<String[]> transitions = new ArrayList<String[]>();
   int endTime;

   public StateTimelinePanel(ProcessManager manager){
      this.manager = manager;
      setBackground(Color.WHITE);
      getAccessibleContext().setAccessibleName("Process state timeline; State transitions tab provides exact times and labels");
      refresh();
   }

   public void refresh(){
      processIds.clear();
      for(int i = 0; i < manager.getProcesses().size(); i++) processIds.add(manager.getProcesses().get(i).getPid());
      transitions.clear();
      endTime = 0;
      ArrayList<String[]> rows = manager.getStateRows();
      for(int i = 0; i < rows.size(); i++){
         String[] row = rows.get(i);
         transitions.add(row.clone());
         endTime = Math.max(endTime, SimTime.parseMillis(row[0]));
      }
      ArrayList<GanttSlice> slices = manager.getGantt();
      if(slices.size() > 0) endTime = Math.max(endTime, slices.get(slices.size() - 1).getEnd());
      setPreferredSize(new Dimension(700, Math.max(140, 95 + processIds.size() * 32)));
      revalidate();
      repaint();
   }

   public void paintComponent(Graphics graphics){
      super.paintComponent(graphics);
      WorkspaceTheme.smooth(graphics);
      graphics.setColor(WorkspaceTheme.text);
      graphics.setFont(WorkspaceTheme.font(Font.PLAIN, 11.5f));
      graphics.drawString("State timeline (ms): NEW, READY, RUNNING, BLOCKED, TERMINATED", 12, 20);
      if(endTime == 0){
         graphics.drawString("Run or Step to produce state intervals. Exact changes are in State transitions.", 12, 45);
         return;
      }
      double scale = Math.max(1, getWidth() - 110) / (double) endTime;
      for(int i = 0; i < processIds.size(); i++){
         String pid = processIds.get(i);
         int y = 45 + i * 32;
         graphics.setColor(WorkspaceTheme.text);
         graphics.drawString(pid, 12, y + 16);
         int start = 0;
         String state = "NEW";
         for(int j = 0; j < transitions.size(); j++){
            String[] row = transitions.get(j);
            if(row[1].equals(pid)){
               int time = SimTime.parseMillis(row[0]);
               drawInterval(graphics, start, time, state, y, scale);
               start = time;
               state = row[3];
            }
         }
         drawInterval(graphics, start, endTime, state, y, scale);
      }
      graphics.setColor(WorkspaceTheme.secondary);
      graphics.drawString("0", 80, 39);
      graphics.drawString(SimTime.format(endTime), Math.max(80, getWidth() - 45), 39);
      graphics.drawString("Labels identify states; the transition table retains every time and reason.", 12, 75 + processIds.size() * 32);
   }

   private void drawInterval(Graphics graphics, int start, int end, String state, int y, double scale){
      if(end <= start) return;
      int x = 80 + (int) (start * scale);
      int width = Math.max(1, (int) ((end - start) * scale));
      Color color = new Color(240, 240, 240);
      if(state.equals("READY")) color = new Color(255, 224, 153);
      if(state.equals("RUNNING")) color = new Color(178, 222, 178);
      if(state.equals("BLOCKED")) color = new Color(173, 214, 255);
      if(state.equals("TERMINATED")) color = new Color(214, 214, 214);
      graphics.setColor(color);
      graphics.fillRoundRect(x, y, Math.max(1, width - 1), 23, 6, 6);
      graphics.setColor(WorkspaceTheme.text);
      if(graphics.getFontMetrics().stringWidth(state) + 4 < width) graphics.drawString(state, x + 2, y + 16);
   }
}
